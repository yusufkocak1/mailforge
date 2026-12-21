package com.mailforge.integration;

import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.config.MailForgeProperties;
import com.mailforge.credential.CredentialDtos.CredentialRequest;
import com.mailforge.credential.CredentialDtos.CredentialSecretResponse;
import com.mailforge.credential.CredentialService;
import com.mailforge.domain.Domain;
import com.mailforge.domain.DomainRepository;
import com.mailforge.domain.DomainService;
import com.mailforge.integration.IntegrationDtos.PostForgeSenderAccount;
import com.mailforge.integration.IntegrationDtos.ProvisionRequest;
import com.mailforge.integration.IntegrationDtos.ProvisionResponse;
import com.mailforge.tenant.Tenant;
import com.mailforge.tenant.TenantDtos.TenantRequest;
import com.mailforge.tenant.TenantRepository;
import com.mailforge.tenant.TenantService;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Send with MailForge" in PostForge: finds or creates the tenant of a PostForge
 * organization, adds the sending domain and issues an SMTP credential whose
 * settings PostForge stores as a sender account.
 */
@Service
public class PostForgeProvisioningService {

    public static final String SOURCE = "POSTFORGE";

    private final TenantRepository tenants;
    private final TenantService tenantService;
    private final DomainRepository domains;
    private final DomainService domainService;
    private final CredentialService credentialService;
    private final MailForgeProperties properties;

    public PostForgeProvisioningService(TenantRepository tenants, TenantService tenantService, DomainRepository domains,
                                        DomainService domainService, CredentialService credentialService,
                                        MailForgeProperties properties) {
        this.tenants = tenants;
        this.tenantService = tenantService;
        this.domains = domains;
        this.domainService = domainService;
        this.credentialService = credentialService;
        this.properties = properties;
    }

    @Transactional
    public ProvisionResponse provision(ProvisionRequest request) {
        if (!properties.smtpInstalled()) {
            throw new ApiException(ErrorCode.MODULE_NOT_INSTALLED, "The SMTP module is not installed on this server");
        }
        Tenant tenant = tenants.findByExternalSourceAndExternalOrgId(SOURCE, request.orgId())
                .orElseGet(() -> createTenant(request));
        if (!tenant.isActive()) {
            throw new ApiException(ErrorCode.TENANT_SUSPENDED, "This organization is suspended in MailForge");
        }
        if (!tenant.isSmtpEnabled()) {
            tenant.setSmtpEnabled(true);
        }

        String domainName = DomainService.normalize(request.domain());
        Domain domain = domains.findByName(domainName).orElse(null);
        if (domain == null) {
            domain = domainService.add(tenant, domainName);
        } else if (!Objects.equals(domain.getTenantId(), tenant.getId())) {
            throw new ApiException(ErrorCode.DOMAIN_TAKEN, "This domain belongs to another MailForge organization");
        }

        String credentialName = blank(request.credentialName()) ? "PostForge" : request.credentialName().trim();
        CredentialSecretResponse issued = credentialService.create(tenant, new CredentialRequest(
                credentialName, Set.of(domain.getId()), orZero(request.perMinuteLimit()), orZero(request.perHourLimit()),
                orZero(request.perDayLimit()), null));

        String localPart = blank(request.fromLocalPart()) ? "noreply" : request.fromLocalPart().trim().toLowerCase(Locale.ROOT);
        String fromName = blank(request.fromName()) ? request.orgName().trim() : request.fromName().trim();
        var smtp = issued.credential().smtp();
        PostForgeSenderAccount account = new PostForgeSenderAccount(
                "mailforge-" + domain.getName().replace('.', '-'), fromName, localPart + "@" + domain.getName(),
                smtp.host(), smtp.port(), smtp.username(), issued.password(), smtp.security(), false,
                nullIfZero(request.perMinuteLimit()), nullIfZero(request.perHourLimit()));
        return new ProvisionResponse(tenant.getId(), issued.credential().id(),
                domainService.toDetail(tenant, domain), account);
    }

    private Tenant createTenant(ProvisionRequest request) {
        Tenant tenant = tenantService.create(new TenantRequest(request.orgName(), null, "STANDARD", true, false,
                0, 0, 0, 0, request.ownerEmail()));
        tenant.setExternalSource(SOURCE);
        tenant.setExternalOrgId(request.orgId());
        return tenants.save(tenant);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static int orZero(Integer value) {
        return value == null ? 0 : value;
    }

    private static Integer nullIfZero(Integer value) {
        return value == null || value == 0 ? null : value;
    }
}
