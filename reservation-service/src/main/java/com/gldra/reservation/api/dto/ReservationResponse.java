package com.gldra.reservation.api.dto;

import com.gldra.reservation.domain.Reservation;
import com.gldra.reservation.domain.ReservationStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ReservationResponse(
        Long id,
        String reference,
        Long clientUserId,
        String clientName,
        String clientEmail,
        Long agencyId,
        String agencyName,
        Long vehicleId,
        String vehicleLabel,
        String vehicleImage,
        String pickupCity,
        LocalDate startDate,
        LocalDate endDate,
        Integer days,
        BigDecimal dailyPrice,
        BigDecimal totalPrice,
        ReservationStatus status,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
    public static ReservationResponse from(Reservation reservation) {
        return new ReservationResponse(
                reservation.getId(),
                reservation.getReference(),
                reservation.getClientUserId(),
                reservation.getClientName(),
                reservation.getClientEmail(),
                reservation.getAgencyId(),
                reservation.getAgencyName(),
                reservation.getVehicleId(),
                reservation.getVehicleLabel(),
                reservation.getVehicleImage(),
                reservation.getPickupCity(),
                reservation.getStartDate(),
                reservation.getEndDate(),
                reservation.getDays(),
                reservation.getDailyPrice(),
                reservation.getTotalPrice(),
                reservation.getStatus(),
                reservation.getNotes(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt()
        );
    }
}
