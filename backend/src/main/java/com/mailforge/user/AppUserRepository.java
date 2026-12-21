package com.mailforge.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(UserRole role);

    List<AppUser> findByTenantIdOrderByEmailAsc(Long tenantId);

    Optional<AppUser> findByIdAndTenantId(Long id, Long tenantId);

    long countByTenantIdAndRoleAndActiveTrue(Long tenantId, UserRole role);
}
