package com.gldra.vehicle.api.dto;

import com.gldra.vehicle.domain.VehicleBlock;
import java.time.Instant;
import java.time.LocalDate;

public record VehicleBlockResponse(
        Long id,
        Long vehicleId,
        LocalDate startDate,
        LocalDate endDate,
        String reason,
        Instant createdAt
) {
    public static VehicleBlockResponse from(VehicleBlock block) {
        return new VehicleBlockResponse(
                block.getId(),
                block.getVehicleId(),
                block.getStartDate(),
                block.getEndDate(),
                block.getReason(),
                block.getCreatedAt());
    }
}
