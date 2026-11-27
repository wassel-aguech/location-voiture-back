package com.gldra.agency.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AgencyNotificationRepository extends JpaRepository<AgencyNotification, Long> {
    List<AgencyNotification> findByAgencyIdOrderByCreatedAtDesc(Long agencyId);

    long countByAgencyIdAndReadFalse(Long agencyId);
}
