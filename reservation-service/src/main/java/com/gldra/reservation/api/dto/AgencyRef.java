package com.gldra.reservation.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record AgencyRef(
        Long id,
        Long ownerUserId,
        String name,
        String city,
        String status
) {
}
