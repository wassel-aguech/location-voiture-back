package com.gldra.agency.api.dto;

import com.gldra.agency.domain.Agency;
import com.gldra.agency.domain.AgencyStatus;
import java.time.Instant;

public record AgencyResponse(
        Long id,
        Long ownerUserId,
        String name,
        String description,
        String address,
        String city,
        String phone,
        String email,
        String logoUrl,
        AgencyStatus status,
        Instant createdAt,
        Instant updatedAt
) {
    public static AgencyResponse from(Agency agency) {
        return new AgencyResponse(
                agency.getId(),
                agency.getOwnerUserId(),
                agency.getName(),
                agency.getDescription(),
                agency.getAddress(),
                agency.getCity(),
                agency.getPhone(),
                agency.getEmail(),
                agency.getLogoUrl(),
                agency.getStatus(),
                agency.getCreatedAt(),
                agency.getUpdatedAt()
        );
    }
}
