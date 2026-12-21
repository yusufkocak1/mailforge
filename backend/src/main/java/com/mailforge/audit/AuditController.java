package com.mailforge.audit;

import com.mailforge.security.TenantContext;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuditController {

    public record AuditEntry(Long id, Long tenantId, String actor, String action, String targetType, String targetId,
                             String detail, String ipAddress, Instant createdAt) {
        static AuditEntry of(AuditLog a) {
            return new AuditEntry(a.getId(), a.getTenantId(), a.getActorLabel(), a.getAction(), a.getTargetType(),
                    a.getTargetId(), a.getDetail(), a.getIpAddress(), a.getCreatedAt());
        }
    }

    public record AuditPage(List<AuditEntry> items, int page, long total) {}

    private final AuditLogRepository repository;
    private final TenantContext context;

    public AuditController(AuditLogRepository repository, TenantContext context) {
        this.repository = repository;
        this.context = context;
    }

    @GetMapping("/api/audit-log")
    public AuditPage tenantLog(@RequestParam(defaultValue = "0") int page) {
        context.requireAdmin();
        return toPage(repository.findByTenantIdOrderByCreatedAtDesc(context.tenantId(), PageRequest.of(Math.max(page, 0), 50)));
    }

    @GetMapping("/api/admin/audit-log")
    public AuditPage platformLog(@RequestParam(defaultValue = "0") int page) {
        return toPage(repository.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), 50)));
    }

    private static AuditPage toPage(Page<AuditLog> page) {
        return new AuditPage(page.map(AuditEntry::of).getContent(), page.getNumber(), page.getTotalElements());
    }
}
