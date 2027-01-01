package com.gldra.vehicle.api.dto;

import com.gldra.vehicle.domain.FuelType;
import com.gldra.vehicle.domain.Transmission;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleCategory;
import com.gldra.vehicle.domain.VehicleStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record VehicleResponse(
        Long id,
        Long agencyId,
        String agencyName,
        String agencyCity,
        String brand,
        String model,
        String label,
        Integer productionYear,
        VehicleCategory category,
        Transmission transmission,
        FuelType fuel,
        Integer seats,
        Integer doors,
        BigDecimal dailyPrice,
        String city,
        String description,
        String imageUrl,
        VehicleStatus status,
        LocalDate nextOilChangeDate,
        LocalDate nextRevisionDate,
        LocalDate insuranceExpiryDate,
        LocalDate technicalInspectionDate,
        Instant createdAt,
        Instant updatedAt
) {
    public static VehicleResponse from(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getAgencyId(),
                vehicle.getAgencyName(),
                vehicle.getAgencyCity(),
                vehicle.getBrand(),
                vehicle.getModel(),
                vehicle.getBrand() + " " + vehicle.getModel(),
                vehicle.getProductionYear(),
                vehicle.getCategory(),
                vehicle.getTransmission(),
                vehicle.getFuel(),
                vehicle.getSeats(),
                vehicle.getDoors(),
                vehicle.getDailyPrice(),
                vehicle.getCity(),
                vehicle.getDescription(),
                vehicle.getImageUrl(),
                vehicle.getStatus(),
                vehicle.getNextOilChangeDate(),
                vehicle.getNextRevisionDate(),
                vehicle.getInsuranceExpiryDate(),
                vehicle.getTechnicalInspectionDate(),
                vehicle.getCreatedAt(),
                vehicle.getUpdatedAt()
        );
    }
}
