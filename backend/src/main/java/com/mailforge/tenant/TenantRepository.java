package com.mailforge.tenant;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TenantRepository extends JpaRepository<Tenant, Long> {

    boolean existsBySlug(String slug);

    Optional<Tenant> findByExternalSourceAndExternalOrgId(String externalSource, String externalOrgId);

    List<Tenant> findAllByOrderByNameAsc();
}
