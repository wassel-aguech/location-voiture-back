package com.gldra.vehicle.api.dto;

import java.util.List;

public record VehicleAvailabilityResponse(Long vehicleId, List<BusyRangeResponse> busyRanges) {
}
