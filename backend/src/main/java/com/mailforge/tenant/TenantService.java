package com.mailforge.tenant;

import com.mailforge.audit.AuditService;
import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.common.SecretGenerator;
import com.mailforge.tenant.TenantDtos.TenantRequest;
import com.mailforge.user.AppUser;
import com.mailforge.user.AppUserRepository;
import com.mailforge.user.UserRole;
import java.text.Normalizer;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantService {

    private final TenantRepository tenants;
    private final AppUserRepository users;
    private final ModuleGuard moduleGuard;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;

    public TenantService(TenantRepository tenants, AppUserRepository users, ModuleGuard moduleGuard,
                         PasswordEncoder passwordEncoder, AuditService audit) {
        this.tenants = tenants;
        this.users = users;
        this.moduleGuard = moduleGuard;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
    }

    @Transactional
    public Tenant create(TenantRequest request) {
        moduleGuard.validateRequested(request.smtpEnabled(), request.inboxEnabled());
        Tenant tenant = new Tenant();
        tenant.setSlug(uniqueSlug(request.slug() == null || request.slug().isBlank() ? request.name() : request.slug()));
        apply(tenant, request);
        tenants.save(tenant);
        audit.record(tenant.getId(), "tenant.created", "tenant", tenant.getId(), tenant.getName());
        return tenant;
    }

    @Transactional
    public void createAdmin(Tenant tenant, String email, String name, String password) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(normalized)) {
            throw new ApiException(ErrorCode.CONFLICT, "A user with this email already exists");
        }
        AppUser admin = new AppUser();
        admin.setTenantId(tenant.getId());
        admin.setEmail(normalized);
        admin.setFullName(name == null || name.isBlank() ? normalized : name.trim());
        admin.setRole(UserRole.TENANT_ADMIN);
        admin.setPasswordHash(passwordEncoder.encode(password));
        users.save(admin);
        audit.record(tenant.getId(), "member.created", "user", admin.getId(), normalized + " TENANT_ADMIN");
    }

    @Transactional
    public Tenant update(Long id, TenantRequest request) {
        moduleGuard.validateRequested(request.smtpEnabled(), request.inboxEnabled());
        Tenant tenant = get(id);
        apply(tenant, request);
        audit.record(id, "tenant.updated", "tenant", id, null);
        return tenant;
    }

    @Transactional
    public Tenant suspend(Long id, String reason) {
        Tenant tenant = get(id);
        tenant.setStatus(TenantStatus.SUSPENDED);
        tenant.setSuspendedReason(reason);
        audit.record(id, "tenant.suspended", "tenant", id, reason);
        return tenant;
    }

    @Transactional
    public Tenant activate(Long id) {
        Tenant tenant = get(id);
        tenant.setStatus(TenantStatus.ACTIVE);
        tenant.setSuspendedReason(null);
        audit.record(id, "tenant.activated", "tenant", id, null);
        return tenant;
    }

    public Tenant get(Long id) {
        return tenants.findById(id).orElseThrow(() -> ApiException.notFound("Organization"));
    }

    private static void apply(Tenant tenant, TenantRequest request) {
        tenant.setName(request.name().trim());
        tenant.setPlanCode(request.planCode() == null || request.planCode().isBlank() ? "STANDARD" : request.planCode());
        tenant.setSmtpEnabled(request.smtpEnabled());
        tenant.setInboxEnabled(request.inboxEnabled());
        tenant.setDailySendLimit(request.dailySendLimit());
        tenant.setStorageQuotaMb(request.storageQuotaMb());
        tenant.setMaxDomains(request.maxDomains());
        tenant.setMaxMailboxes(request.maxMailboxes());
        tenant.setOwnerEmail(request.ownerEmail() == null ? null : request.ownerEmail().trim().toLowerCase(Locale.ROOT));
    }

    String uniqueSlug(String source) {
        String base = Normalizer.normalize(source.toLowerCase(Locale.ROOT)
                        .replace('ı', 'i').replace('ş', 's').replace('ğ', 'g')
                        .replace('ü', 'u').replace('ö', 'o').replace('ç', 'c'), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (base.length() < 2) {
            base = "org-" + SecretGenerator.lowerAlnum(6);
        }
        base = base.length() > 56 ? base.substring(0, 56) : base;
        String slug = base;
        while (tenants.existsBySlug(slug)) {
            slug = base + "-" + SecretGenerator.lowerAlnum(4);
        }
        return slug;
    }
}
