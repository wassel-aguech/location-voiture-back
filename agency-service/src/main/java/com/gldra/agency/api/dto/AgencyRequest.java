package com.gldra.agency.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgencyRequest(
        @NotBlank(message = "Le nom de l'agence est obligatoire")
        @Size(min = 2, max = 120, message = "Le nom doit contenir entre 2 et 120 caractères")
        String name,

        @Size(max = 1500, message = "La description ne peut pas dépasser 1500 caractères")
        String description,

        @Size(max = 255, message = "L'adresse ne peut pas dépasser 255 caractères")
        String address,

        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 80, message = "La ville ne peut pas dépasser 80 caractères")
        String city,

        @Size(max = 40, message = "Le téléphone ne peut pas dépasser 40 caractères")
        String phone,

        @Email(message = "L'adresse email est invalide")
        @Size(max = 120, message = "L'email ne peut pas dépasser 120 caractères")
        String email,

        @Size(max = 500, message = "L'URL du logo ne peut pas dépasser 500 caractères")
        String logoUrl
) {
}
