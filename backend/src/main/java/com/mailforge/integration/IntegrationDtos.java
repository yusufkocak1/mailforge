package com.mailforge.integration;

import com.mailforge.domain.DomainDtos.DomainDetail;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class IntegrationDtos {

    public record ProvisionRequest(
            @NotBlank @Size(max = 64) String orgId,
            @NotBlank @Size(max = 200) String orgName,
            @Email String ownerEmail,
            @NotBlank @Size(max = 253) String domain,
            @Size(max = 120) String credentialName,
            @Size(max = 64) String fromLocalPart,
            @Size(max = 200) String fromName,
            @Min(0) Integer perMinuteLimit,
            @Min(0) Integer perHourLimit,
            @Min(0) Integer perDayLimit) {}

    /** Same fields as PostForge's SenderAccountRequest, ready to be posted to /api/senders. */
    public record PostForgeSenderAccount(String code, String fromName, String fromEmail, String smtpHost, int smtpPort,
                                         String username, String password, String security, boolean isDefault,
                                         Integer maxPerMinute, Integer maxPerHour) {}

    public record ProvisionResponse(Long tenantId, Long credentialId, DomainDetail domain,
                                    PostForgeSenderAccount senderAccount) {}

    /** Reference architecture section 8 shape, so the CRM reads MailForge like any other product. */
    public record OrgBillingDto(Long organizationId, String organizationName, String ownerEmail, String planCode,
                                String subscriptionStatus, String billingCycle, String source,
                                Instant currentPeriodEnd, Instant trialEndsAt, Instant lastSyncAt) {}

    private IntegrationDtos() {}
}
