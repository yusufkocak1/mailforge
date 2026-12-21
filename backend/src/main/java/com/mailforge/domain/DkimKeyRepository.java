package com.mailforge.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DkimKeyRepository extends JpaRepository<DkimKey, Long> {

    Optional<DkimKey> findByDomainIdAndActiveTrue(Long domainId);

    List<DkimKey> findByActiveTrue();

    boolean existsByDomainIdAndSelector(Long domainId, String selector);
}
