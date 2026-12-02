package com.gldra.vehicle.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record VehicleBlockRequest(
        @NotNull(message = "La date de début est obligatoire")
        LocalDate startDate,

        @NotNull(message = "La date de fin est obligatoire")
        LocalDate endDate,

        @Size(max = 200, message = "Le motif ne peut pas dépasser 200 caractères")
        String reason
) {
}
