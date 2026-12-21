package com.mailforge.user;

import com.mailforge.common.ApiException;
import com.mailforge.security.TenantContext;
import com.mailforge.user.UserDtos.ChangePasswordRequest;
import com.mailforge.user.UserDtos.LoginRequest;
import com.mailforge.user.UserDtos.LoginResponse;
import com.mailforge.user.UserDtos.TotpCodeRequest;
import com.mailforge.user.UserDtos.TotpSetupResponse;
import com.mailforge.user.UserDtos.UserResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AuthService authService;
    private final AppUserRepository users;
    private final TenantContext context;

    public AuthController(AuthService authService, AppUserRepository users, TenantContext context) {
        this.authService = authService;
        this.users = users;
        this.context = context;
    }

    @PostMapping("/api/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        String ip = http.getHeader("X-Real-IP") != null ? http.getHeader("X-Real-IP") : http.getRemoteAddr();
        return authService.login(request, ip);
    }

    @GetMapping("/api/me")
    public UserResponse me() {
        Long id = context.user().id();
        if (id == null) {
            throw ApiException.forbidden("Service tokens have no user profile");
        }
        return UserResponse.of(users.findById(id).orElseThrow(() -> ApiException.notFound("User")));
    }

    @PostMapping("/api/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(context.user().id(), request.currentPassword(), request.newPassword());
    }

    @PostMapping("/api/me/totp/setup")
    public TotpSetupResponse setupTotp() {
        return authService.startTotp(context.user().id());
    }

    @PostMapping("/api/me/totp/enable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enableTotp(@Valid @RequestBody TotpCodeRequest request) {
        authService.enableTotp(context.user().id(), request.code());
    }

    @PostMapping("/api/me/totp/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disableTotp(@Valid @RequestBody TotpCodeRequest request) {
        authService.disableTotp(context.user().id(), request.code());
    }
}
