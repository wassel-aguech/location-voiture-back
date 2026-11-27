package com.gldra.agency.api.dto;

import com.gldra.agency.domain.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateNotificationRequest(
        @NotBlank(message = "Le titre de la notification est obligatoire")
        @Size(max = 150, message = "Le titre ne peut pas dépasser 150 caractères")
        String title,

        @NotBlank(message = "Le message de la notification est obligatoire")
        @Size(max = 1000, message = "Le message ne peut pas dépasser 1000 caractères")
        String message,

        NotificationType type
) {
}
