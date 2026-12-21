package com.mailforge.domain;

import com.mailforge.domain.DomainDtos.DomainDetail;
import com.mailforge.domain.DomainDtos.DomainRequest;
import com.mailforge.domain.DomainDtos.DomainResponse;
import com.mailforge.security.TenantContext;
import com.mailforge.tenant.Tenant;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/domains")
public class DomainController {

    private final DomainService service;
    private final DomainRepository domains;
    private final TenantContext context;

    public DomainController(DomainService service, DomainRepository domains, TenantContext context) {
        this.service = service;
        this.domains = domains;
        this.context = context;
    }

    @GetMapping
    public List<DomainResponse> list() {
        return domains.findByTenantIdOrderByNameAsc(context.tenantId()).stream().map(service::toResponse).toList();
    }

    @GetMapping("/{id}")
    public DomainDetail get(@PathVariable Long id) {
        Tenant tenant = context.tenant();
        return service.toDetail(tenant, service.get(tenant.getId(), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DomainDetail create(@Valid @RequestBody DomainRequest request) {
        context.requireAdmin();
        Tenant tenant = context.tenant();
        return service.toDetail(tenant, service.add(tenant, request.name()));
    }

    @PostMapping("/{id}/check")
    public DomainDetail check(@PathVariable Long id) {
        Tenant tenant = context.tenant();
        return service.toDetail(tenant, service.check(tenant, id));
    }

    @PostMapping("/{id}/dkim/rotate")
    public DomainDetail rotateDkim(@PathVariable Long id) {
        context.requireAdmin();
        Tenant tenant = context.tenant();
        service.rotateDkim(tenant, id);
        return service.toDetail(tenant, service.get(tenant.getId(), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        context.requireAdmin();
        service.delete(context.tenant(), id);
    }
}
