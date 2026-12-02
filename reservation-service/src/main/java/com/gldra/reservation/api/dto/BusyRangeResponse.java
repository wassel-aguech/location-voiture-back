package com.gldra.reservation.api.dto;

import java.time.LocalDate;

public record BusyRangeResponse(LocalDate startDate, LocalDate endDate) {
}
