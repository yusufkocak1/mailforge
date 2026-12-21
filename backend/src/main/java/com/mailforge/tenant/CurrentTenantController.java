package com.mailforge.tenant;

import com.mailforge.security.TenantContext;
import com.mailforge.tenant.TenantDtos.TenantResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CurrentTenantController {

    private final TenantContext context;

    public CurrentTenantController(TenantContext context) {
        this.context = context;
    }

    @GetMapping("/api/tenant")
    public TenantResponse current() {
        return TenantResponse.of(context.tenant());
    }
}
