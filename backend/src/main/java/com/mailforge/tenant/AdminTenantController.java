package com.mailforge.tenant;

import com.mailforge.tenant.TenantDtos.SuspendRequest;
import com.mailforge.tenant.TenantDtos.TenantCreateRequest;
import com.mailforge.tenant.TenantDtos.TenantRequest;
import com.mailforge.tenant.TenantDtos.TenantResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/tenants")
public class AdminTenantController {

    private final TenantRepository tenants;
    private final TenantService service;

    public AdminTenantController(TenantRepository tenants, TenantService service) {
        this.tenants = tenants;
        this.service = service;
    }

    @GetMapping
    public List<TenantResponse> list() {
        return tenants.findAllByOrderByNameAsc().stream().map(TenantResponse::of).toList();
    }

    @GetMapping("/{id}")
    public TenantResponse get(@PathVariable Long id) {
        return TenantResponse.of(service.get(id));
    }

    @PostMapping
    @Transactional
    public TenantResponse create(@Valid @RequestBody TenantCreateRequest request) {
        Tenant tenant = service.create(request.tenant());
        if (request.adminEmail() != null && !request.adminEmail().isBlank()) {
            if (request.adminPassword() == null || request.adminPassword().length() < 10) {
                throw com.mailforge.common.ApiException.badRequest("Admin password must be at least 10 characters");
            }
            service.createAdmin(tenant, request.adminEmail(), request.adminName(), request.adminPassword());
        }
        return TenantResponse.of(tenant);
    }

    @PutMapping("/{id}")
    public TenantResponse update(@PathVariable Long id, @Valid @RequestBody TenantRequest request) {
        return TenantResponse.of(service.update(id, request));
    }

    @PutMapping("/{id}/suspend")
    public TenantResponse suspend(@PathVariable Long id, @Valid @RequestBody(required = false) SuspendRequest request) {
        return TenantResponse.of(service.suspend(id, request == null ? null : request.reason()));
    }

    @PutMapping("/{id}/activate")
    public TenantResponse activate(@PathVariable Long id) {
        return TenantResponse.of(service.activate(id));
    }
}
