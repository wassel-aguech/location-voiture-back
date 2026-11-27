package com.gldra.reservation.api.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateReservationRequest(
        @NotNull(message = "Le véhicule est obligatoire")
        Long vehicleId,

        @NotNull(message = "La date de début est obligatoire")
        @FutureOrPresent(message = "La date de début ne peut pas être dans le passé")
        LocalDate startDate,

        @NotNull(message = "La date de fin est obligatoire")
        LocalDate endDate,

        @Size(max = 80, message = "La ville de prise en charge ne peut pas dépasser 80 caractères")
        String pickupCity,

        @Size(max = 1000, message = "Les remarques ne peuvent pas dépasser 1000 caractères")
        String notes
) {
}
