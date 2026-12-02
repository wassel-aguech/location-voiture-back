package com.gldra.vehicle.domain;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleBlockRepository extends JpaRepository<VehicleBlock, Long> {
    List<VehicleBlock> findByVehicleIdOrderByStartDateAsc(Long vehicleId);

    void deleteByVehicleId(Long vehicleId);

    List<VehicleBlock> findByVehicleIdAndStartDateLessThanAndEndDateGreaterThanOrderByStartDateAsc(
            Long vehicleId, LocalDate to, LocalDate from);

    boolean existsByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
            Long vehicleId, LocalDate to, LocalDate from);

    @Query("""
            select distinct block.vehicleId
            from VehicleBlock block
            where block.startDate < :to
              and block.endDate > :from
            """)
    List<Long> findBlockedVehicleIds(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
