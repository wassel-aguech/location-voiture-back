package com.gldra.agency.api.dto;

import com.gldra.agency.domain.Agency;
import com.gldra.agency.domain.AgencyStatus;

public record AgencySummary(
        Long id,
        Long ownerUserId,
        String name,
        String city,
        AgencyStatus status
) {
    public static AgencySummary from(Agency agency) {
        return new AgencySummary(
                agency.getId(),
                agency.getOwnerUserId(),
                agency.getName(),
                agency.getCity(),
                agency.getStatus()
        );
    }
}
