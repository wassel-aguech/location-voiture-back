package com.gldra.agency.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgencyRepository extends JpaRepository<Agency, Long> {
    Optional<Agency> findByOwnerUserId(Long ownerUserId);

    boolean existsByOwnerUserId(Long ownerUserId);

    List<Agency> findByStatusOrderByNameAsc(AgencyStatus status);

    List<Agency> findAllByOrderByNameAsc();
}
