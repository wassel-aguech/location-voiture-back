package com.gldra.reservation.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgencyCancellationRequest(
        @NotBlank(message = "Le motif d'annulation est obligatoire")
        @Size(min = 5, max = 1000, message = "Le motif doit contenir entre 5 et 1000 caractères")
        String reason
) {
}
