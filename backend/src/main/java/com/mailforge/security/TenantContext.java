package com.mailforge.security;

import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.tenant.Tenant;
import com.mailforge.tenant.TenantRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Resolves which tenant a request acts on. Tenant users always act on their own
 * tenant; a super admin picks one with the X-Tenant-Id header.
 */
@Component
public class TenantContext {

    private final TenantRepository tenants;

    public TenantContext(TenantRepository tenants) {
        this.tenants = tenants;
    }

    public CurrentUser user() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CurrentUser user)) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Authentication required");
        }
        return user;
    }

    public Long tenantId() {
        CurrentUser user = user();
        if (!user.superAdmin()) {
            return user.tenantId();
        }
        String header = currentRequest() == null ? null : currentRequest().getHeader("X-Tenant-Id");
        if (header == null || header.isBlank()) {
            throw ApiException.badRequest("Select an organization first (X-Tenant-Id)");
        }
        try {
            return Long.valueOf(header.trim());
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid X-Tenant-Id");
        }
    }

    public Tenant tenant() {
        return tenants.findById(tenantId()).orElseThrow(() -> ApiException.notFound("Organization"));
    }

    public void requireAdmin() {
        if (!user().tenantAdmin()) {
            throw ApiException.forbidden("Only organization admins can do this");
        }
    }

    public static HttpServletRequest currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest()
                : null;
    }
}
