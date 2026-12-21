package com.mailforge.delivery;

import com.mailforge.audit.AuditService;
import com.mailforge.common.CryptoService;
import com.mailforge.common.SecretGenerator;
import com.mailforge.security.TenantContext;
import com.mailforge.tenant.ModuleGuard;
import com.mailforge.tenant.Tenant;
import com.mailforge.tenant.TenantRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/settings/webhook")
public class WebhookSettingsController {

    public record WebhookRequest(@Size(max = 500) String url) {}

    public record WebhookResponse(String url, String secret) {}

    public record WebhookTestResponse(int status, boolean ok) {}

    private final TenantContext context;
    private final TenantRepository tenants;
    private final ModuleGuard moduleGuard;
    private final WebhookUrlGuard urlGuard;
    private final WebhookSender sender;
    private final CryptoService crypto;
    private final AuditService audit;

    public WebhookSettingsController(TenantContext context, TenantRepository tenants, ModuleGuard moduleGuard,
                                     WebhookUrlGuard urlGuard, WebhookSender sender, CryptoService crypto,
                                     AuditService audit) {
        this.context = context;
        this.tenants = tenants;
        this.moduleGuard = moduleGuard;
        this.urlGuard = urlGuard;
        this.sender = sender;
        this.crypto = crypto;
        this.audit = audit;
    }

    @GetMapping
    public WebhookResponse get() {
        context.requireAdmin();
        return response(smtpTenant());
    }

    @PutMapping
    @Transactional
    public WebhookResponse update(@Valid @RequestBody WebhookRequest request) {
        context.requireAdmin();
        Tenant tenant = smtpTenant();
        if (request.url() == null || request.url().isBlank()) {
            tenant.setWebhookUrl(null);
        } else {
            tenant.setWebhookUrl(urlGuard.validate(request.url()).toString());
            if (tenant.getWebhookSecretEnc() == null) {
                tenant.setWebhookSecretEnc(crypto.encrypt("whsec_" + SecretGenerator.password(32)));
            }
        }
        tenants.save(tenant);
        audit.record(tenant.getId(), "webhook.updated", "tenant", tenant.getId(), tenant.getWebhookUrl());
        return response(tenant);
    }

    @PostMapping("/rotate-secret")
    @Transactional
    public WebhookResponse rotateSecret() {
        context.requireAdmin();
        Tenant tenant = smtpTenant();
        tenant.setWebhookSecretEnc(crypto.encrypt("whsec_" + SecretGenerator.password(32)));
        tenants.save(tenant);
        audit.record(tenant.getId(), "webhook.secret_rotated", "tenant", tenant.getId(), null);
        return response(tenant);
    }

    @PostMapping("/test")
    public WebhookTestResponse test() {
        context.requireAdmin();
        Tenant tenant = smtpTenant();
        if (tenant.getWebhookUrl() == null || tenant.getWebhookSecretEnc() == null) {
            throw com.mailforge.common.ApiException.badRequest("Set a webhook URL first");
        }
        String body = "{\"id\":\"evt_test\",\"type\":\"webhook.test\",\"occurredAt\":\"" + Instant.now() + "\"}";
        int status = sender.send(urlGuard.validate(tenant.getWebhookUrl()), crypto.decrypt(tenant.getWebhookSecretEnc()),
                "evt_test", body);
        return new WebhookTestResponse(status, status >= 200 && status < 300);
    }

    private WebhookResponse response(Tenant tenant) {
        String secret = tenant.getWebhookSecretEnc() == null ? null : crypto.decrypt(tenant.getWebhookSecretEnc());
        return new WebhookResponse(tenant.getWebhookUrl(), secret);
    }

    private Tenant smtpTenant() {
        Tenant tenant = context.tenant();
        moduleGuard.requireSmtp(tenant);
        return tenant;
    }
}
