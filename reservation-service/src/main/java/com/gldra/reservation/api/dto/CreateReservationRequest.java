package com.gldra.reservation.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record CreateReservationRequest(
        @NotNull(message = "Le véhicule est obligatoire")
        Long vehicleId,

        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 60, message = "Le prénom ne peut pas dépasser 60 caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 60, message = "Le nom ne peut pas dépasser 60 caractères")
        String lastName,

        @NotNull(message = "L'âge du conducteur est obligatoire")
        @Min(value = 18, message = "Le conducteur doit avoir au moins 18 ans")
        @Max(value = 100, message = "L'âge du conducteur ne peut pas dépasser 100 ans")
        Integer age,

        @NotBlank(message = "Le numéro de CIN est obligatoire")
        @Pattern(regexp = "\\d{8}", message = "Le numéro de CIN doit contenir exactement 8 chiffres")
        String cin,

        @NotBlank(message = "Le numéro de téléphone est obligatoire")
        @Size(max = 30, message = "Le numéro de téléphone ne peut pas dépasser 30 caractères")
        String phone,

        @NotBlank(message = "L'email du conducteur est obligatoire")
        @Email(message = "L'email du conducteur est invalide")
        @Size(max = 160, message = "L'email ne peut pas dépasser 160 caractères")
        String driverEmail,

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
