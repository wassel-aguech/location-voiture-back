package com.gldra.vehicle.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleReviewRepository extends JpaRepository<VehicleReview, Long> {
    List<VehicleReview> findByVehicleIdOrderByCreatedAtDesc(Long vehicleId);

    List<VehicleReview> findAllByOrderByCreatedAtDesc();

    Optional<VehicleReview> findByVehicleIdAndUserId(Long vehicleId, Long userId);

    long countByVehicleId(Long vehicleId);

    void deleteByVehicleId(Long vehicleId);

    @Query("select avg(r.rating) from VehicleReview r where r.vehicleId = :vehicleId")
    Double findAverageRating(@Param("vehicleId") Long vehicleId);

    @Query("""
            select r.vehicleId as vehicleId, avg(r.rating) as averageRating, count(r) as reviewCount
            from VehicleReview r
            group by r.vehicleId
            """)
    List<VehicleRating> findAllRatings();
}
