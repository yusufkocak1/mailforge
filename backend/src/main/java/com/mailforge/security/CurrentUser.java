package com.mailforge.security;

import com.mailforge.user.UserRole;

public record CurrentUser(Long id, String email, UserRole role, Long tenantId) {

    public static final CurrentUser SERVICE = new CurrentUser(null, "service-token", UserRole.SUPER_ADMIN, null);

    public boolean superAdmin() {
        return role == UserRole.SUPER_ADMIN;
    }

    public boolean tenantAdmin() {
        return role == UserRole.TENANT_ADMIN || superAdmin();
    }
}
