package com.mailforge.credential;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public final class CredentialDtos {

    public record CredentialRequest(
            @NotBlank @Size(max = 120) String name,
            Set<Long> domainIds,
            @Min(0) int perMinuteLimit,
            @Min(0) int perHourLimit,
            @Min(0) int perDayLimit,
            @Size(max = 1000) String allowedIps) {}

    public record SuspendRequest(@Size(max = 500) String reason) {}

    /** Connection settings in the shape of PostForge's sender account form. */
    public record SmtpSettings(String host, int port, String security, int sslPort, String username) {}

    public record CredentialResponse(Long id, String name, String username, CredentialStatus status,
                                     String suspendedReason, int perMinuteLimit, int perHourLimit, int perDayLimit,
                                     String allowedIps, List<Long> domainIds, Instant lastUsedAt, Instant createdAt,
                                     SmtpSettings smtp) {}

    /** Returned only when a credential is created or its password is reset. */
    public record CredentialSecretResponse(CredentialResponse credential, String password) {}

    private CredentialDtos() {}
}
