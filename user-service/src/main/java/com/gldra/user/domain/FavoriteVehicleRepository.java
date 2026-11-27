package com.gldra.user.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FavoriteVehicleRepository extends JpaRepository<FavoriteVehicle, Long> {
    List<FavoriteVehicle> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<FavoriteVehicle> findByUserIdAndVehicleId(Long userId, Long vehicleId);

    boolean existsByUserIdAndVehicleId(Long userId, Long vehicleId);

    void deleteByUserIdAndVehicleId(Long userId, Long vehicleId);
}
