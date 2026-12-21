package com.mailforge.domain;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DomainRepository extends JpaRepository<Domain, Long> {

    List<Domain> findByTenantIdOrderByNameAsc(Long tenantId);

    Optional<Domain> findByIdAndTenantId(Long id, Long tenantId);

    Optional<Domain> findByName(String name);

    boolean existsByName(String name);

    long countByTenantId(Long tenantId);

    List<Domain> findByTenantIdAndIdIn(Long tenantId, Collection<Long> ids);

    List<Domain> findByActiveTrue();
}
