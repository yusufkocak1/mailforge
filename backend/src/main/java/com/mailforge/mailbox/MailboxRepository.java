package com.mailforge.mailbox;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MailboxRepository extends JpaRepository<Mailbox, Long> {

    List<Mailbox> findByTenantIdOrderByAddressAsc(Long tenantId);

    Optional<Mailbox> findByIdAndTenantId(Long id, Long tenantId);

    boolean existsByAddress(String address);

    long countByTenantId(Long tenantId);

    long countByDomainId(Long domainId);

    @Query("select coalesce(sum(m.quotaMb), 0) from Mailbox m where m.tenantId = :tenantId")
    long sumQuotaMbByTenantId(Long tenantId);
}
