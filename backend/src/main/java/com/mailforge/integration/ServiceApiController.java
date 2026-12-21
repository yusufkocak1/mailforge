package com.mailforge.integration;

import com.mailforge.domain.DomainRepository;
import com.mailforge.domain.DomainService;
import com.mailforge.integration.IntegrationDtos.OrgBillingDto;
import com.mailforge.integration.IntegrationDtos.ProvisionRequest;
import com.mailforge.integration.IntegrationDtos.ProvisionResponse;
import com.mailforge.tenant.Tenant;
import com.mailforge.tenant.TenantDtos.SuspendRequest;
import com.mailforge.tenant.TenantDtos.TenantResponse;
import com.mailforge.tenant.TenantRepository;
import com.mailforge.tenant.TenantService;
import jakarta.validation.Valid;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Surface for PostForge and the CRM: super admin JWT or X-Service-Token. */
@RestController
public class ServiceApiController {

    private final PostForgeProvisioningService provisioning;
    private final TenantRepository tenants;
    private final TenantService tenantService;
    private final DomainRepository domains;
    private final DomainService domainService;

    public ServiceApiController(PostForgeProvisioningService provisioning, TenantRepository tenants,
                                TenantService tenantService, DomainRepository domains, DomainService domainService) {
        this.provisioning = provisioning;
        this.tenants = tenants;
        this.tenantService = tenantService;
        this.domains = domains;
        this.domainService = domainService;
    }

    @PostMapping("/api/admin/integrations/postforge/provision")
    public ProvisionResponse provision(@Valid @RequestBody ProvisionRequest request) {
        return provisioning.provision(request);
    }

    @GetMapping("/api/admin/integrations/postforge/organizations/{orgId}")
    public Map<String, Object> organization(@PathVariable String orgId) {
        Tenant tenant = tenants.findByExternalSourceAndExternalOrgId(PostForgeProvisioningService.SOURCE, orgId)
                .orElseThrow(() -> com.mailforge.common.ApiException.notFound("Organization"));
        return Map.of(
                "tenant", TenantResponse.of(tenant),
                "domains", domains.findByTenantIdOrderByNameAsc(tenant.getId()).stream()
                        .map(d -> domainService.toDetail(tenant, d)).toList());
    }

    @GetMapping("/api/admin/billing/organizations")
    public List<OrgBillingDto> billingOrganizations() {
        Instant now = Instant.now();
        return tenants.findAllByOrderByNameAsc().stream()
                .map(t -> new OrgBillingDto(t.getId(), t.getName(), t.getOwnerEmail(), t.getPlanCode(),
                        t.isActive() ? "ACTIVE" : "SUSPENDED", null, "MANUAL", null, null, now))
                .toList();
    }

    @PutMapping("/api/admin/billing/organizations/{orgId}/suspend")
    public TenantResponse suspend(@PathVariable Long orgId, @RequestBody(required = false) SuspendRequest request) {
        return TenantResponse.of(tenantService.suspend(orgId, request == null ? "Suspended from CRM" : request.reason()));
    }
}
