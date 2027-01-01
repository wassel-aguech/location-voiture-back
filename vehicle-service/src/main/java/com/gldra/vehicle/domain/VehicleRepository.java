package com.gldra.vehicle.domain;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findByAgencyIdOrderByCreatedAtDesc(Long agencyId);

    List<Vehicle> findByStatusOrderByCreatedAtDesc(VehicleStatus status);

    List<Vehicle> findByStatusInOrderByCreatedAtDesc(Collection<VehicleStatus> statuses);

    List<Vehicle> findAllByOrderByCreatedAtDesc();

    long countByAgencyId(Long agencyId);
}
