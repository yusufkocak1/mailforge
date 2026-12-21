package com.mailforge.mailbox;

import com.mailforge.mailbox.MailboxDtos.AliasRequest;
import com.mailforge.mailbox.MailboxDtos.AliasResponse;
import com.mailforge.mailbox.MailboxDtos.MailboxCreateRequest;
import com.mailforge.mailbox.MailboxDtos.MailboxResponse;
import com.mailforge.mailbox.MailboxDtos.MailboxUpdateRequest;
import com.mailforge.mailbox.MailboxDtos.PasswordRequest;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MailboxController {

    private final MailboxService service;
    private final MailboxRepository mailboxes;
    private final MailAliasRepository aliases;
    private final TenantContext context;
    private final ModuleGuard moduleGuard;

    public MailboxController(MailboxService service, MailboxRepository mailboxes, MailAliasRepository aliases,
                             TenantContext context, ModuleGuard moduleGuard) {
        this.service = service;
        this.mailboxes = mailboxes;
        this.aliases = aliases;
        this.context = context;
        this.moduleGuard = moduleGuard;
    }

    @GetMapping("/api/mailboxes")
    public List<MailboxResponse> list() {
        Tenant tenant = inboxTenant();
        return mailboxes.findByTenantIdOrderByAddressAsc(tenant.getId()).stream().map(MailboxResponse::of).toList();
    }

    @PostMapping("/api/mailboxes")
    @ResponseStatus(HttpStatus.CREATED)
    public MailboxResponse create(@Valid @RequestBody MailboxCreateRequest request) {
        context.requireAdmin();
        return MailboxResponse.of(service.create(inboxTenant(), request));
    }

    @PutMapping("/api/mailboxes/{id}")
    public MailboxResponse update(@PathVariable Long id, @Valid @RequestBody MailboxUpdateRequest request) {
        context.requireAdmin();
        return MailboxResponse.of(service.update(inboxTenant(), id, request));
    }

    @PutMapping("/api/mailboxes/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@PathVariable Long id, @Valid @RequestBody PasswordRequest request) {
        context.requireAdmin();
        service.changePassword(inboxTenant(), id, request.password());
    }

    @DeleteMapping("/api/mailboxes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        context.requireAdmin();
        service.delete(inboxTenant(), id);
    }

    @GetMapping("/api/aliases")
    public List<AliasResponse> listAliases() {
        Tenant tenant = inboxTenant();
        return aliases.findByTenantIdOrderBySourceAsc(tenant.getId()).stream().map(AliasResponse::of).toList();
    }

    @PostMapping("/api/aliases")
    @ResponseStatus(HttpStatus.CREATED)
    public AliasResponse createAlias(@Valid @RequestBody AliasRequest request) {
        context.requireAdmin();
        return AliasResponse.of(service.createAlias(inboxTenant(), request));
    }

    @PutMapping("/api/aliases/{id}")
    public AliasResponse updateAlias(@PathVariable Long id, @Valid @RequestBody AliasRequest request) {
        context.requireAdmin();
        return AliasResponse.of(service.updateAlias(inboxTenant(), id, request));
    }

    @DeleteMapping("/api/aliases/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAlias(@PathVariable Long id) {
        context.requireAdmin();
        service.deleteAlias(inboxTenant(), id);
    }

    private Tenant inboxTenant() {
        Tenant tenant = context.tenant();
        moduleGuard.requireInbox(tenant);
        return tenant;
    }
}
