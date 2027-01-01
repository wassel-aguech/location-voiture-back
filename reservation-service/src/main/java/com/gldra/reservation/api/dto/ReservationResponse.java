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
        String clientFirstName,
        String clientLastName,
        Integer clientAge,
        String clientCin,
        String clientPhone,
        String driverEmail,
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
        String cancellationReason,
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
                reservation.getClientFirstName(),
                reservation.getClientLastName(),
                reservation.getClientAge(),
                reservation.getClientCin(),
                reservation.getClientPhone(),
                reservation.getDriverEmail(),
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
                reservation.getCancellationReason(),
                reservation.getNotes(),
                reservation.getCreatedAt(),
                reservation.getUpdatedAt()
        );
    }
}
