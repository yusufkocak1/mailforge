package com.mailforge.domain;

import com.mailforge.audit.AuditService;
import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.common.SecretGenerator;
import com.mailforge.config.MailForgeProperties;
import com.mailforge.domain.DomainDtos.DomainDetail;
import com.mailforge.domain.DomainDtos.DomainResponse;
import com.mailforge.mailbox.MailboxRepository;
import com.mailforge.tenant.Tenant;
import java.net.IDN;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DomainService {

    private static final Pattern DOMAIN = Pattern.compile(
            "^(?=.{4,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{0,61}[a-z0-9]$");

    private final DomainRepository domains;
    private final DkimKeyRepository dkimKeys;
    private final DkimService dkimService;
    private final MailboxRepository mailboxes;
    private final DnsResolver dns;
    private final MailForgeProperties properties;
    private final AuditService audit;

    public DomainService(DomainRepository domains, DkimKeyRepository dkimKeys, DkimService dkimService,
                         MailboxRepository mailboxes, DnsResolver dns, MailForgeProperties properties,
                         AuditService audit) {
        this.domains = domains;
        this.dkimKeys = dkimKeys;
        this.dkimService = dkimService;
        this.mailboxes = mailboxes;
        this.dns = dns;
        this.properties = properties;
        this.audit = audit;
    }

    public static String normalize(String raw) {
        String value = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (value.endsWith(".")) {
            value = value.substring(0, value.length() - 1);
        }
        try {
            value = IDN.toASCII(value, IDN.ALLOW_UNASSIGNED).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid domain name");
        }
        if (!DOMAIN.matcher(value).matches()) {
            throw ApiException.badRequest("Invalid domain name");
        }
        return value;
    }

    @Transactional
    public Domain add(Tenant tenant, String rawName) {
        String name = normalize(rawName);
        if (tenant.getMaxDomains() > 0 && domains.countByTenantId(tenant.getId()) >= tenant.getMaxDomains()) {
            throw new ApiException(ErrorCode.PLAN_LIMIT, "Domain limit of your plan is reached");
        }
        if (domains.existsByName(name)) {
            throw new ApiException(ErrorCode.DOMAIN_TAKEN, "This domain is already registered");
        }
        Domain domain = new Domain();
        domain.setTenantId(tenant.getId());
        domain.setName(name);
        domain.setVerificationToken(SecretGenerator.lowerAlnum(24));
        domains.saveAndFlush(domain);
        dkimService.createKey(domain);
        audit.record(tenant.getId(), "domain.created", "domain", domain.getId(), name);
        return domain;
    }

    @Transactional
    public Domain check(Tenant tenant, Long id) {
        Domain domain = get(tenant.getId(), id);
        String name = domain.getName();
        String host = properties.mailHostname().toLowerCase(Locale.ROOT);

        boolean ownership = dns.txt(DnsRecordBuilder.VERIFY_HOST + "." + name).stream()
                .anyMatch(v -> v.trim().equals(DnsRecordBuilder.verificationValue(domain)));
        if (ownership && !domain.isVerified()) {
            domain.setVerified(true);
            domain.setVerifiedAt(Instant.now());
            audit.record(tenant.getId(), "domain.verified", "domain", id, name);
        }
        domain.setMxOk(dns.mx(name).contains(host));
        List<String> rootTxt = dns.txt(name);
        domain.setSpfOk(rootTxt.stream().anyMatch(v -> v.startsWith("v=spf1") && v.contains(host)));
        dkimKeys.findByDomainIdAndActiveTrue(id).ifPresent(key -> domain.setDkimOk(
                dns.txt(key.getSelector() + "._domainkey." + name).stream()
                        .anyMatch(v -> v.replace(" ", "").contains("p=" + key.getPublicKey()))));
        domain.setDmarcOk(dns.txt("_dmarc." + name).stream().anyMatch(v -> v.startsWith("v=DMARC1")));
        domain.setLastCheckedAt(Instant.now());
        return domain;
    }

    @Transactional
    public void rotateDkim(Tenant tenant, Long id) {
        Domain domain = get(tenant.getId(), id);
        dkimService.createKey(domain);
        domain.setDkimOk(false);
        audit.record(tenant.getId(), "domain.dkim_rotated", "domain", id, domain.getName());
    }

    @Transactional
    public void delete(Tenant tenant, Long id) {
        Domain domain = get(tenant.getId(), id);
        if (mailboxes.countByDomainId(id) > 0) {
            throw new ApiException(ErrorCode.CONFLICT, "Delete the mailboxes of this domain first");
        }
        domains.delete(domain);
        dkimService.unpublish(domain.getName());
        audit.record(tenant.getId(), "domain.deleted", "domain", id, domain.getName());
    }

    @Transactional
    public Domain forceVerify(Long id) {
        Domain domain = domains.findById(id).orElseThrow(() -> ApiException.notFound("Domain"));
        domain.setVerified(true);
        domain.setVerifiedAt(Instant.now());
        audit.record(domain.getTenantId(), "domain.force_verified", "domain", id, domain.getName());
        return domain;
    }

    public Domain get(Long tenantId, Long id) {
        return domains.findByIdAndTenantId(id, tenantId).orElseThrow(() -> ApiException.notFound("Domain"));
    }

    public Domain requireVerified(Long tenantId, Long id) {
        Domain domain = get(tenantId, id);
        if (!domain.isVerified()) {
            throw new ApiException(ErrorCode.DOMAIN_NOT_VERIFIED, "Verify the domain ownership first");
        }
        return domain;
    }

    public DomainResponse toResponse(Domain d) {
        String selector = dkimKeys.findByDomainIdAndActiveTrue(d.getId()).map(DkimKey::getSelector).orElse(null);
        return new DomainResponse(d.getId(), d.getName(), d.isVerified(), d.isActive(), d.isMxOk(), d.isSpfOk(),
                d.isDkimOk(), d.isDmarcOk(), d.getLastCheckedAt(), d.getCreatedAt(), selector,
                mailboxes.countByDomainId(d.getId()));
    }

    public DomainDetail toDetail(Tenant tenant, Domain d) {
        DkimKey key = dkimKeys.findByDomainIdAndActiveTrue(d.getId()).orElse(null);
        boolean inbox = tenant.isInboxEnabled() && properties.inboxInstalled();
        return new DomainDetail(toResponse(d), DnsRecordBuilder.build(d, key, properties.mailHostname(), inbox));
    }
}
