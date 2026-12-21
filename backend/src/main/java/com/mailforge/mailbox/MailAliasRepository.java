package com.mailforge.mailbox;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MailAliasRepository extends JpaRepository<MailAlias, Long> {

    List<MailAlias> findByTenantIdOrderBySourceAsc(Long tenantId);

    Optional<MailAlias> findByIdAndTenantId(Long id, Long tenantId);

    boolean existsBySource(String source);
}
