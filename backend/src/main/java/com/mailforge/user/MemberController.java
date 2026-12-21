package com.mailforge.user;

import com.mailforge.audit.AuditService;
import com.mailforge.common.ApiException;
import com.mailforge.common.ErrorCode;
import com.mailforge.security.TenantContext;
import com.mailforge.user.UserDtos.MemberCreateRequest;
import com.mailforge.user.UserDtos.MemberUpdateRequest;
import com.mailforge.user.UserDtos.UserResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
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
@RequestMapping("/api/members")
public class MemberController {

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TenantContext context;
    private final AuditService audit;

    public MemberController(AppUserRepository users, PasswordEncoder passwordEncoder, TenantContext context, AuditService audit) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.context = context;
        this.audit = audit;
    }

    @GetMapping
    public List<UserResponse> list() {
        return users.findByTenantIdOrderByEmailAsc(context.tenantId()).stream().map(UserResponse::of).toList();
    }

    @PostMapping
    @Transactional
    public UserResponse create(@Valid @RequestBody MemberCreateRequest request) {
        context.requireAdmin();
        Long tenantId = context.tenantId();
        requireTenantRole(request.role());
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmailIgnoreCase(email)) {
            throw new ApiException(ErrorCode.CONFLICT, "A user with this email already exists");
        }
        AppUser user = new AppUser();
        user.setTenantId(tenantId);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setRole(request.role());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        users.save(user);
        audit.record(tenantId, "member.created", "user", user.getId(), email + " " + request.role());
        return UserResponse.of(user);
    }

    @PutMapping("/{id}")
    @Transactional
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody MemberUpdateRequest request) {
        context.requireAdmin();
        Long tenantId = context.tenantId();
        requireTenantRole(request.role());
        AppUser user = users.findByIdAndTenantId(id, tenantId).orElseThrow(() -> ApiException.notFound("Member"));
        boolean losesAdmin = user.getRole() == UserRole.TENANT_ADMIN
                && (request.role() != UserRole.TENANT_ADMIN || !request.active());
        if (losesAdmin && users.countByTenantIdAndRoleAndActiveTrue(tenantId, UserRole.TENANT_ADMIN) <= 1) {
            throw new ApiException(ErrorCode.CONFLICT, "An organization needs at least one active admin");
        }
        user.setRole(request.role());
        user.setActive(request.active());
        audit.record(tenantId, "member.updated", "user", id, request.role() + (request.active() ? "" : " inactive"));
        return UserResponse.of(user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable Long id) {
        context.requireAdmin();
        Long tenantId = context.tenantId();
        AppUser user = users.findByIdAndTenantId(id, tenantId).orElseThrow(() -> ApiException.notFound("Member"));
        if (id.equals(context.user().id())) {
            throw new ApiException(ErrorCode.CONFLICT, "You cannot remove yourself");
        }
        if (user.getRole() == UserRole.TENANT_ADMIN && users.countByTenantIdAndRoleAndActiveTrue(tenantId, UserRole.TENANT_ADMIN) <= 1) {
            throw new ApiException(ErrorCode.CONFLICT, "An organization needs at least one active admin");
        }
        users.delete(user);
        audit.record(tenantId, "member.deleted", "user", id, user.getEmail());
    }

    private static void requireTenantRole(UserRole role) {
        if (role == UserRole.SUPER_ADMIN) {
            throw ApiException.badRequest("Members can only be organization admins or users");
        }
    }
}
