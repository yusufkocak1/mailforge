package com.mailforge.audit;

import com.mailforge.security.CurrentUser;
import com.mailforge.security.TenantContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditService {

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRED)
    public void record(Long tenantId, String action, String targetType, Object targetId, String detail) {
        AuditLog entry = new AuditLog();
        entry.setTenantId(tenantId);
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof CurrentUser user) {
            entry.setActorId(user.id());
            entry.setActorLabel(user.email());
        } else {
            entry.setActorLabel("system");
        }
        entry.setAction(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId == null ? null : String.valueOf(targetId));
        entry.setDetail(detail);
        var request = TenantContext.currentRequest();
        if (request != null) {
            String forwarded = request.getHeader("X-Real-IP");
            entry.setIpAddress(forwarded != null ? forwarded : request.getRemoteAddr());
        }
        repository.save(entry);
    }
}
