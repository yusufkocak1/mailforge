package com.mailforge.credential;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SmtpCredentialRepository extends JpaRepository<SmtpCredential, Long> {

    List<SmtpCredential> findByTenantIdAndStatusNotOrderByNameAsc(Long tenantId, CredentialStatus status);

    Optional<SmtpCredential> findByIdAndTenantId(Long id, Long tenantId);

    boolean existsByUsername(String username);

    List<SmtpCredential> findByStatus(CredentialStatus status);
}
