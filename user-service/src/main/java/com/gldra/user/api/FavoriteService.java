package com.gldra.user.api;

import com.gldra.user.domain.FavoriteVehicle;
import com.gldra.user.domain.FavoriteVehicleRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FavoriteService {
    private final FavoriteVehicleRepository favoriteVehicleRepository;

    public FavoriteService(FavoriteVehicleRepository favoriteVehicleRepository) {
        this.favoriteVehicleRepository = favoriteVehicleRepository;
    }

    @Transactional(readOnly = true)
    public List<UserDtos.FavoriteResponse> list(Long userId) {
        return favoriteVehicleRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(UserDtos.FavoriteResponse::from)
                .toList();
    }

    @Transactional
    public UserDtos.FavoriteResponse add(Long userId, Long vehicleId) {
        validateVehicleId(vehicleId);
        return favoriteVehicleRepository.findByUserIdAndVehicleId(userId, vehicleId)
                .map(UserDtos.FavoriteResponse::from)
                .orElseGet(() -> {
                    FavoriteVehicle favorite = new FavoriteVehicle();
                    favorite.setUserId(userId);
                    favorite.setVehicleId(vehicleId);
                    return UserDtos.FavoriteResponse.from(favoriteVehicleRepository.save(favorite));
                });
    }

    @Transactional
    public void remove(Long userId, Long vehicleId) {
        validateVehicleId(vehicleId);
        favoriteVehicleRepository.deleteByUserIdAndVehicleId(userId, vehicleId);
    }

    private void validateVehicleId(Long vehicleId) {
        if (vehicleId == null || vehicleId <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Véhicule invalide");
        }
    }
}
