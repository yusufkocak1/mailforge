package com.mailforge.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class UserDtos {

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password, String totpCode) {}

    public record LoginResponse(String token, UserResponse user) {}

    public record UserResponse(Long id, String email, String fullName, UserRole role, Long tenantId,
                               boolean totpEnabled, boolean active, Instant lastLoginAt) {
        public static UserResponse of(AppUser user) {
            return new UserResponse(user.getId(), user.getEmail(), user.getFullName(), user.getRole(),
                    user.getTenantId(), user.isTotpEnabled(), user.isActive(), user.getLastLoginAt());
        }
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 10, max = 128) String newPassword) {}

    public record TotpSetupResponse(String secret, String otpAuthUri) {}

    public record TotpCodeRequest(@NotBlank String code) {}

    public record MemberCreateRequest(@NotBlank @Email String email, @NotBlank @Size(max = 200) String fullName,
                                      @NotNull UserRole role, @NotBlank @Size(min = 10, max = 128) String password) {}

    public record MemberUpdateRequest(@NotNull UserRole role, boolean active) {}

    private UserDtos() {}
}
