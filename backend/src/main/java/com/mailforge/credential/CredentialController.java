package com.mailforge.credential;

import com.mailforge.credential.CredentialDtos.CredentialRequest;
import com.mailforge.credential.CredentialDtos.CredentialResponse;
import com.mailforge.credential.CredentialDtos.CredentialSecretResponse;
import com.mailforge.credential.CredentialDtos.SuspendRequest;
import com.mailforge.security.TenantContext;
import com.mailforge.tenant.ModuleGuard;
import com.mailforge.tenant.Tenant;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/smtp-credentials")
public class CredentialController {

    private final CredentialService service;
    private final TenantContext context;
    private final ModuleGuard moduleGuard;

    public CredentialController(CredentialService service, TenantContext context, ModuleGuard moduleGuard) {
        this.service = service;
        this.context = context;
        this.moduleGuard = moduleGuard;
    }

    @GetMapping
    public List<CredentialResponse> list() {
        return service.list(smtpTenant().getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CredentialSecretResponse create(@Valid @RequestBody CredentialRequest request) {
        context.requireAdmin();
        return service.create(smtpTenant(), request);
    }

    @PutMapping("/{id}")
    public CredentialResponse update(@PathVariable Long id, @Valid @RequestBody CredentialRequest request) {
        context.requireAdmin();
        return service.update(smtpTenant(), id, request);
    }

    @PostMapping("/{id}/reset-password")
    public CredentialSecretResponse resetPassword(@PathVariable Long id) {
        context.requireAdmin();
        return service.resetPassword(smtpTenant(), id);
    }

    @PostMapping("/{id}/suspend")
    public CredentialResponse suspend(@PathVariable Long id, @Valid @RequestBody(required = false) SuspendRequest request) {
        context.requireAdmin();
        return service.suspend(smtpTenant(), id, request == null ? null : request.reason());
    }

    @PostMapping("/{id}/reactivate")
    public CredentialResponse reactivate(@PathVariable Long id) {
        context.requireAdmin();
        return service.reactivate(smtpTenant(), id, context.user());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke(@PathVariable Long id) {
        context.requireAdmin();
        service.revoke(smtpTenant(), id);
    }

    private Tenant smtpTenant() {
        Tenant tenant = context.tenant();
        moduleGuard.requireSmtp(tenant);
        return tenant;
    }
}
