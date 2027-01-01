package com.gldra.vehicle.api.dto;

import com.gldra.vehicle.domain.FuelType;
import com.gldra.vehicle.domain.Transmission;
import com.gldra.vehicle.domain.VehicleCategory;
import com.gldra.vehicle.domain.VehicleStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record VehicleRequest(
        @NotBlank(message = "La marque est obligatoire")
        @Size(max = 80, message = "La marque ne peut pas dépasser 80 caractères")
        String brand,

        @NotBlank(message = "Le modèle est obligatoire")
        @Size(max = 80, message = "Le modèle ne peut pas dépasser 80 caractères")
        String model,

        @NotNull(message = "L'année est obligatoire")
        @Min(value = 1980, message = "L'année doit être supérieure à 1980")
        @Max(value = 2100, message = "L'année est invalide")
        Integer productionYear,

        @NotNull(message = "La catégorie est obligatoire")
        VehicleCategory category,

        @NotNull(message = "La transmission est obligatoire")
        Transmission transmission,

        @NotNull(message = "Le carburant est obligatoire")
        FuelType fuel,

        @NotNull(message = "Le nombre de places est obligatoire")
        @Min(value = 1, message = "Le véhicule doit avoir au moins 1 place")
        @Max(value = 9, message = "Le véhicule ne peut pas avoir plus de 9 places")
        Integer seats,

        @NotNull(message = "Le nombre de portes est obligatoire")
        @Min(value = 2, message = "Le véhicule doit avoir au moins 2 portes")
        @Max(value = 6, message = "Le véhicule ne peut pas avoir plus de 6 portes")
        Integer doors,

        @NotNull(message = "Le tarif journalier est obligatoire")
        @DecimalMin(value = "1.0", message = "Le tarif journalier doit être supérieur à 0")
        @Digits(integer = 8, fraction = 2, message = "Le tarif journalier est invalide")
        BigDecimal dailyPrice,

        @NotBlank(message = "La ville est obligatoire")
        @Size(max = 80, message = "La ville ne peut pas dépasser 80 caractères")
        String city,

        @Size(max = 1500, message = "La description ne peut pas dépasser 1500 caractères")
        String description,

        @Size(max = 500, message = "L'URL de l'image ne peut pas dépasser 500 caractères")
        String imageUrl,

        LocalDate nextOilChangeDate,
        LocalDate nextRevisionDate,
        LocalDate insuranceExpiryDate,
        LocalDate technicalInspectionDate,

        VehicleStatus status
) {
}
