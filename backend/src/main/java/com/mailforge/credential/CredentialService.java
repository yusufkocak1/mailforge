package com.mailforge.credential;

import com.mailforge.audit.AuditService;
import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.common.SecretGenerator;
import com.mailforge.config.MailForgeProperties;
import com.mailforge.credential.CredentialDtos.CredentialRequest;
import com.mailforge.credential.CredentialDtos.CredentialResponse;
import com.mailforge.credential.CredentialDtos.CredentialSecretResponse;
import com.mailforge.credential.CredentialDtos.SmtpSettings;
import com.mailforge.domain.Domain;
import com.mailforge.domain.DomainRepository;
import com.mailforge.security.CurrentUser;
import com.mailforge.tenant.Tenant;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CredentialService {

    public static final String AUTO_SUSPEND_PREFIX = "auto: ";
    private static final Pattern IP_RULE = Pattern.compile("^[0-9a-fA-F:.]+(/\\d{1,3})?$");

    private final SmtpCredentialRepository credentials;
    private final DomainRepository domains;
    private final PasswordEncoder passwordEncoder;
    private final MailForgeProperties properties;
    private final AuditService audit;

    public CredentialService(SmtpCredentialRepository credentials, DomainRepository domains,
                             PasswordEncoder passwordEncoder, MailForgeProperties properties, AuditService audit) {
        this.credentials = credentials;
        this.domains = domains;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
        this.audit = audit;
    }

    @Transactional
    public CredentialSecretResponse create(Tenant tenant, CredentialRequest request) {
        SmtpCredential credential = new SmtpCredential();
        credential.setTenantId(tenant.getId());
        credential.setUsername(newUsername());
        apply(tenant, credential, request);
        String password = SecretGenerator.password(24);
        credential.setPasswordHash(passwordEncoder.encode(password));
        credentials.save(credential);
        audit.record(tenant.getId(), "credential.created", "credential", credential.getId(),
                credential.getName() + " (" + credential.getUsername() + ")");
        return new CredentialSecretResponse(toResponse(credential), password);
    }

    @Transactional
    public CredentialResponse update(Tenant tenant, Long id, CredentialRequest request) {
        SmtpCredential credential = get(tenant.getId(), id);
        apply(tenant, credential, request);
        audit.record(tenant.getId(), "credential.updated", "credential", id, credential.getName());
        return toResponse(credential);
    }

    @Transactional
    public CredentialSecretResponse resetPassword(Tenant tenant, Long id) {
        SmtpCredential credential = get(tenant.getId(), id);
        String password = SecretGenerator.password(24);
        credential.setPasswordHash(passwordEncoder.encode(password));
        audit.record(tenant.getId(), "credential.password_reset", "credential", id, credential.getName());
        return new CredentialSecretResponse(toResponse(credential), password);
    }

    @Transactional
    public CredentialResponse suspend(Tenant tenant, Long id, String reason) {
        SmtpCredential credential = get(tenant.getId(), id);
        credential.setStatus(CredentialStatus.SUSPENDED);
        credential.setSuspendedReason(reason == null || reason.isBlank() ? "Suspended by an admin" : reason.trim());
        audit.record(tenant.getId(), "credential.suspended", "credential", id, credential.getSuspendedReason());
        return toResponse(credential);
    }

    @Transactional
    public CredentialResponse reactivate(Tenant tenant, Long id, CurrentUser actor) {
        SmtpCredential credential = get(tenant.getId(), id);
        String reason = credential.getSuspendedReason();
        if (reason != null && reason.startsWith(AUTO_SUSPEND_PREFIX) && !actor.superAdmin()) {
            throw ApiException.forbidden("This credential was suspended for abuse; contact support to reactivate it");
        }
        credential.setStatus(CredentialStatus.ACTIVE);
        credential.setSuspendedReason(null);
        audit.record(tenant.getId(), "credential.reactivated", "credential", id, credential.getName());
        return toResponse(credential);
    }

    @Transactional
    public void revoke(Tenant tenant, Long id) {
        SmtpCredential credential = get(tenant.getId(), id);
        credential.setStatus(CredentialStatus.REVOKED);
        audit.record(tenant.getId(), "credential.revoked", "credential", id, credential.getName());
    }

    public SmtpCredential get(Long tenantId, Long id) {
        return credentials.findByIdAndTenantId(id, tenantId)
                .filter(c -> c.getStatus() != CredentialStatus.REVOKED)
                .orElseThrow(() -> ApiException.notFound("SMTP credential"));
    }

    public List<CredentialResponse> list(Long tenantId) {
        return credentials.findByTenantIdAndStatusNotOrderByNameAsc(tenantId, CredentialStatus.REVOKED).stream()
                .map(this::toResponse).toList();
    }

    public CredentialResponse toResponse(SmtpCredential c) {
        return new CredentialResponse(c.getId(), c.getName(), c.getUsername(), c.getStatus(), c.getSuspendedReason(),
                c.getPerMinuteLimit(), c.getPerHourLimit(), c.getPerDayLimit(), c.getAllowedIps(),
                c.getDomainIds().stream().sorted().toList(), c.getLastUsedAt(), c.getCreatedAt(),
                smtpSettings(c.getUsername()));
    }

    public SmtpSettings smtpSettings(String username) {
        return new SmtpSettings(properties.mailHostname(), 587, "STARTTLS", 465, username);
    }

    private void apply(Tenant tenant, SmtpCredential credential, CredentialRequest request) {
        credential.setName(request.name().trim());
        credential.setPerMinuteLimit(request.perMinuteLimit());
        credential.setPerHourLimit(request.perHourLimit());
        credential.setPerDayLimit(request.perDayLimit());
        credential.setAllowedIps(normalizeIps(request.allowedIps()));
        Set<Long> requested = request.domainIds() == null ? Set.of() : request.domainIds();
        List<Domain> owned = domains.findByTenantIdAndIdIn(tenant.getId(), requested);
        if (owned.size() != requested.size()) {
            throw ApiException.badRequest("Unknown domain in the allowed domain list");
        }
        credential.setDomainIds(new HashSet<>(requested));
    }

    static String normalizeIps(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        List<String> rules = Arrays.stream(raw.split("[,\\s]+")).filter(s -> !s.isBlank()).toList();
        for (String rule : rules) {
            if (!IP_RULE.matcher(rule).matches()) {
                throw ApiException.badRequest("Invalid IP address or CIDR block: " + rule);
            }
        }
        return String.join(",", rules);
    }

    private String newUsername() {
        for (int i = 0; i < 10; i++) {
            String candidate = "mf-" + SecretGenerator.lowerAlnum(10);
            if (!credentials.existsByUsername(candidate)) {
                return candidate;
            }
        }
        throw new ApiException(ErrorCode.INTERNAL_ERROR, "Could not generate a unique username");
    }
}
