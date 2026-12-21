package com.mailforge.tenant;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class TenantDtos {

    public record TenantRequest(
            @NotBlank @Size(max = 200) String name,
            @Pattern(regexp = "^[a-z0-9][a-z0-9-]{1,62}$", message = "lowercase letters, digits and dashes") String slug,
            @Size(max = 32) String planCode,
            boolean smtpEnabled,
            boolean inboxEnabled,
            @Min(0) int dailySendLimit,
            @Min(0) int storageQuotaMb,
            @Min(0) int maxDomains,
            @Min(0) int maxMailboxes,
            @Email String ownerEmail) {}

    public record TenantCreateRequest(
            @jakarta.validation.Valid TenantRequest tenant,
            @Email String adminEmail,
            @Size(max = 200) String adminName,
            @Size(min = 10, max = 128) String adminPassword) {}

    public record SuspendRequest(@Size(max = 500) String reason) {}

    public record TenantResponse(Long id, String name, String slug, TenantStatus status, String planCode,
                                 boolean smtpEnabled, boolean inboxEnabled, int dailySendLimit,
                                 int storageQuotaMb, int maxDomains, int maxMailboxes, String ownerEmail,
                                 String externalSource, String externalOrgId, String suspendedReason,
                                 Instant createdAt) {
        public static TenantResponse of(Tenant t) {
            return new TenantResponse(t.getId(), t.getName(), t.getSlug(), t.getStatus(), t.getPlanCode(),
                    t.isSmtpEnabled(), t.isInboxEnabled(), t.getDailySendLimit(), t.getStorageQuotaMb(),
                    t.getMaxDomains(), t.getMaxMailboxes(), t.getOwnerEmail(), t.getExternalSource(),
                    t.getExternalOrgId(), t.getSuspendedReason(), t.getCreatedAt());
        }
    }

    private TenantDtos() {}
}
