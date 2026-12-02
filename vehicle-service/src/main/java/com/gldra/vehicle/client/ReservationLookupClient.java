package com.gldra.vehicle.client;

import com.gldra.vehicle.api.dto.BusyRangeResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ReservationLookupClient {
    private final RestClient restClient;

    public ReservationLookupClient(@LoadBalanced RestClient.Builder builder,
                                   @Value("${app.internal.api-key}") String internalKey) {
        this.restClient = builder
                .baseUrl("http://reservation-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public List<Long> unavailableVehicleIds(LocalDate startDate, LocalDate endDate) {
        Long[] ids = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/internal/reservations/unavailable-vehicles")
                        .queryParam("startDate", startDate)
                        .queryParam("endDate", endDate)
                        .build())
                .retrieve()
                .body(Long[].class);
        return ids == null ? List.of() : List.of(ids);
    }

    public List<BusyRangeResponse> busyRanges(Long vehicleId, LocalDate from, LocalDate to) {
        BusyRangeResponse[] ranges = restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/internal/reservations/vehicle/{vehicleId}/busy-ranges")
                        .queryParam("from", from)
                        .queryParam("to", to)
                        .build(vehicleId))
                .retrieve()
                .body(BusyRangeResponse[].class);
        return ranges == null ? List.of() : List.of(ranges);
    }
}
