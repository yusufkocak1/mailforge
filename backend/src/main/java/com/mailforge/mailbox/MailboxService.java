package com.mailforge.mailbox;

import com.mailforge.audit.AuditService;
import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.domain.Domain;
import com.mailforge.domain.DomainService;
import com.mailforge.mailbox.MailboxDtos.AliasRequest;
import com.mailforge.mailbox.MailboxDtos.MailboxCreateRequest;
import com.mailforge.mailbox.MailboxDtos.MailboxUpdateRequest;
import com.mailforge.tenant.Tenant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MailboxService {

    private static final Pattern EMAIL = Pattern.compile("^[a-z0-9._%+-]{1,64}@[a-z0-9.-]+\\.[a-z]{2,63}$");

    private final MailboxRepository mailboxes;
    private final MailAliasRepository aliases;
    private final DomainService domainService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public MailboxService(MailboxRepository mailboxes, MailAliasRepository aliases, DomainService domainService,
                          PasswordEncoder passwordEncoder, AuditService audit) {
        this.mailboxes = mailboxes;
        this.aliases = aliases;
        this.domainService = domainService;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional
    public Mailbox create(Tenant tenant, MailboxCreateRequest request) {
        Domain domain = domainService.get(tenant.getId(), request.domainId());
        if (tenant.getMaxMailboxes() > 0 && mailboxes.countByTenantId(tenant.getId()) >= tenant.getMaxMailboxes()) {
            throw new ApiException(ErrorCode.PLAN_LIMIT, "Mailbox limit of your plan is reached");
        }
        checkStorage(tenant, request.quotaMb(), 0);
        String address = request.localPart().toLowerCase(Locale.ROOT) + "@" + domain.getName();
        requireFreeAddress(address);
        Mailbox mailbox = new Mailbox();
        mailbox.setTenantId(tenant.getId());
        mailbox.setDomainId(domain.getId());
        mailbox.setLocalPart(request.localPart().toLowerCase(Locale.ROOT));
        mailbox.setAddress(address);
        mailbox.setDisplayName(blankToNull(request.displayName()));
        mailbox.setQuotaMb(request.quotaMb());
        mailbox.setPasswordHash(passwordEncoder.encode(request.password()));
        mailboxes.save(mailbox);
        audit.record(tenant.getId(), "mailbox.created", "mailbox", mailbox.getId(), address);
        return mailbox;
    }

    @Transactional
    public Mailbox update(Tenant tenant, Long id, MailboxUpdateRequest request) {
        Mailbox mailbox = get(tenant.getId(), id);
        checkStorage(tenant, request.quotaMb(), mailbox.getQuotaMb());
        mailbox.setDisplayName(blankToNull(request.displayName()));
        mailbox.setQuotaMb(request.quotaMb());
        mailbox.setActive(request.active());
        audit.record(tenant.getId(), "mailbox.updated", "mailbox", id, mailbox.getAddress());
        return mailbox;
    }

    @Transactional
    public void changePassword(Tenant tenant, Long id, String password) {
        Mailbox mailbox = get(tenant.getId(), id);
        mailbox.setPasswordHash(passwordEncoder.encode(password));
        audit.record(tenant.getId(), "mailbox.password_changed", "mailbox", id, mailbox.getAddress());
    }

    @Transactional
    public void delete(Tenant tenant, Long id) {
        Mailbox mailbox = get(tenant.getId(), id);
        mailboxes.delete(mailbox);
        audit.record(tenant.getId(), "mailbox.deleted", "mailbox", id, mailbox.getAddress());
    }

    @Transactional
    public MailAlias createAlias(Tenant tenant, AliasRequest request) {
        Domain domain = domainService.get(tenant.getId(), request.domainId());
        String source = request.localPart().toLowerCase(Locale.ROOT) + "@" + domain.getName();
        requireFreeAddress(source);
        MailAlias alias = new MailAlias();
        alias.setTenantId(tenant.getId());
        alias.setDomainId(domain.getId());
        alias.setSource(source);
        alias.setDestinations(joinDestinations(request.destinations(), source));
        alias.setActive(request.active());
        aliases.save(alias);
        audit.record(tenant.getId(), "alias.created", "alias", alias.getId(), source + " -> " + alias.getDestinations());
        return alias;
    }

    @Transactional
    public MailAlias updateAlias(Tenant tenant, Long id, AliasRequest request) {
        MailAlias alias = aliases.findByIdAndTenantId(id, tenant.getId()).orElseThrow(() -> ApiException.notFound("Alias"));
        alias.setDestinations(joinDestinations(request.destinations(), alias.getSource()));
        alias.setActive(request.active());
        audit.record(tenant.getId(), "alias.updated", "alias", id, alias.getSource() + " -> " + alias.getDestinations());
        return alias;
    }

    @Transactional
    public void deleteAlias(Tenant tenant, Long id) {
        MailAlias alias = aliases.findByIdAndTenantId(id, tenant.getId()).orElseThrow(() -> ApiException.notFound("Alias"));
        aliases.delete(alias);
        audit.record(tenant.getId(), "alias.deleted", "alias", id, alias.getSource());
    }

    public Mailbox get(Long tenantId, Long id) {
        return mailboxes.findByIdAndTenantId(id, tenantId).orElseThrow(() -> ApiException.notFound("Mailbox"));
    }

    private void requireFreeAddress(String address) {
        if (mailboxes.existsByAddress(address) || aliases.existsBySource(address)) {
            throw new ApiException(ErrorCode.ADDRESS_TAKEN, "This address is already in use");
        }
    }

    private void checkStorage(Tenant tenant, int newQuota, int currentQuota) {
        if (tenant.getStorageQuotaMb() <= 0) {
            return;
        }
        if (newQuota == 0) {
            throw ApiException.badRequest("Unlimited mailbox quota is not allowed on your plan");
        }
        long allocated = mailboxes.sumQuotaMbByTenantId(tenant.getId()) - currentQuota + newQuota;
        if (allocated > tenant.getStorageQuotaMb()) {
            throw new ApiException(ErrorCode.PLAN_LIMIT, "Storage quota of your plan is exceeded");
        }
    }

    static String joinDestinations(List<String> destinations, String source) {
        Set<String> clean = new LinkedHashSet<>();
        for (String destination : destinations) {
            String value = destination.trim().toLowerCase(Locale.ROOT);
            if (!EMAIL.matcher(value).matches()) {
                throw ApiException.badRequest("Invalid destination address: " + destination);
            }
            if (value.equals(source)) {
                throw ApiException.badRequest("An alias cannot point to itself");
            }
            clean.add(value);
        }
        return String.join(",", clean);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
