package com.mailforge.user;

import com.mailforge.audit.AuditService;
import com.mailforge.common.ApiException;
import com.mailforge.common.CryptoService;
import com.mailforge.common.ErrorCode;
import com.mailforge.security.JwtService;
import com.mailforge.security.LoginThrottle;
import com.mailforge.tenant.TenantRepository;
import com.mailforge.user.UserDtos.LoginRequest;
import com.mailforge.user.UserDtos.LoginResponse;
import com.mailforge.user.UserDtos.TotpSetupResponse;
import com.mailforge.user.UserDtos.UserResponse;
import java.time.Instant;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final TenantRepository tenants;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TotpService totpService;
    private final CryptoService crypto;
    private final LoginThrottle throttle;
    private final AuditService audit;

    public AuthService(AppUserRepository users, TenantRepository tenants, PasswordEncoder passwordEncoder,
                       JwtService jwtService, TotpService totpService, CryptoService crypto,
                       LoginThrottle throttle, AuditService audit) {
        this.users = users;
        this.tenants = tenants;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.totpService = totpService;
        this.crypto = crypto;
        this.throttle = throttle;
        this.audit = audit;
    }

    @Transactional
    public LoginResponse login(LoginRequest request, String clientIp) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String ipKey = "ip:" + clientIp;
        String userKey = "user:" + email;
        throttle.check(ipKey, userKey);

        AppUser user = users.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !user.isActive() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throttle.recordFailure(ipKey, userKey);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Invalid email or password");
        }
        if (user.isTotpEnabled()) {
            if (request.totpCode() == null || request.totpCode().isBlank()) {
                throw new ApiException(ErrorCode.TOTP_REQUIRED, "Enter the code from your authenticator app");
            }
            if (!totpService.verify(crypto.decrypt(user.getTotpSecretEnc()), request.totpCode())) {
                throttle.recordFailure(ipKey, userKey);
                throw new ApiException(ErrorCode.TOTP_INVALID, "Invalid authentication code");
            }
        }
        if (user.getTenantId() != null) {
            tenants.findById(user.getTenantId()).filter(t -> t.isActive())
                    .orElseThrow(() -> new ApiException(ErrorCode.TENANT_SUSPENDED, "This organization is suspended"));
        }
        throttle.reset(userKey);
        user.setLastLoginAt(Instant.now());
        return new LoginResponse(jwtService.issue(user), UserResponse.of(user));
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        AppUser user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS, "Current password is wrong");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        audit.record(user.getTenantId(), "user.password_changed", "user", user.getId(), null);
    }

    @Transactional
    public TotpSetupResponse startTotp(Long userId) {
        AppUser user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (user.isTotpEnabled()) {
            throw new ApiException(ErrorCode.CONFLICT, "Two-factor authentication is already on");
        }
        String secret = totpService.newSecret();
        user.setTotpSecretEnc(crypto.encrypt(secret));
        return new TotpSetupResponse(secret, totpService.otpAuthUri(secret, user.getEmail()));
    }

    @Transactional
    public void enableTotp(Long userId, String code) {
        AppUser user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (user.getTotpSecretEnc() == null || !totpService.verify(crypto.decrypt(user.getTotpSecretEnc()), code)) {
            throw new ApiException(ErrorCode.TOTP_INVALID, "Invalid authentication code");
        }
        user.setTotpEnabled(true);
        audit.record(user.getTenantId(), "user.totp_enabled", "user", user.getId(), null);
    }

    @Transactional
    public void disableTotp(Long userId, String code) {
        AppUser user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
        if (!user.isTotpEnabled() || !totpService.verify(crypto.decrypt(user.getTotpSecretEnc()), code)) {
            throw new ApiException(ErrorCode.TOTP_INVALID, "Invalid authentication code");
        }
        user.setTotpEnabled(false);
        user.setTotpSecretEnc(null);
        audit.record(user.getTenantId(), "user.totp_disabled", "user", user.getId(), null);
    }
}
