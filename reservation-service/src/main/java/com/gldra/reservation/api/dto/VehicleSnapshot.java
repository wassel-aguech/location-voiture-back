package com.gldra.reservation.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record VehicleSnapshot(
        Long id,
        Long agencyId,
        String agencyName,
        String label,
        String imageUrl,
        BigDecimal dailyPrice,
        String city,
        String status
) {
}
