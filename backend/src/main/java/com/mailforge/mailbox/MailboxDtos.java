package com.mailforge.mailbox;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class MailboxDtos {

    public static final String LOCAL_PART = "^[a-zA-Z0-9][a-zA-Z0-9._+-]{0,63}$";

    public record MailboxCreateRequest(
            @NotBlank @Pattern(regexp = LOCAL_PART, message = "invalid local part") String localPart,
            @NotNull Long domainId,
            @Size(max = 200) String displayName,
            @NotBlank @Size(min = 10, max = 128) String password,
            @Min(0) @Max(1_048_576) int quotaMb) {}

    public record MailboxUpdateRequest(@Size(max = 200) String displayName, @Min(0) @Max(1_048_576) int quotaMb,
                                       boolean active) {}

    public record PasswordRequest(@NotBlank @Size(min = 10, max = 128) String password) {}

    public record MailboxResponse(Long id, String address, Long domainId, String displayName, int quotaMb,
                                  boolean active, Instant createdAt) {
        static MailboxResponse of(Mailbox m) {
            return new MailboxResponse(m.getId(), m.getAddress(), m.getDomainId(), m.getDisplayName(), m.getQuotaMb(),
                    m.isActive(), m.getCreatedAt());
        }
    }

    public record AliasRequest(
            @NotBlank @Pattern(regexp = LOCAL_PART, message = "invalid local part") String localPart,
            @NotNull Long domainId,
            @NotEmpty @Size(max = 50) List<@NotBlank String> destinations,
            boolean active) {}

    public record AliasResponse(Long id, String source, Long domainId, List<String> destinations, boolean active,
                                Instant createdAt) {
        static AliasResponse of(MailAlias a) {
            return new AliasResponse(a.getId(), a.getSource(), a.getDomainId(),
                    List.of(a.getDestinations().split(",")), a.isActive(), a.getCreatedAt());
        }
    }

    private MailboxDtos() {}
}
