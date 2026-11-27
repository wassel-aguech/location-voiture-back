package com.gldra.reservation.client;

import com.gldra.reservation.api.dto.VehicleSnapshot;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class VehicleLookupClient {
    private final RestClient restClient;

    public VehicleLookupClient(@LoadBalanced RestClient.Builder builder) {
        this.restClient = builder.baseUrl("http://vehicle-service").build();
    }

    public VehicleSnapshot find(Long vehicleId) {
        return restClient.get()
                .uri("/api/vehicles/{vehicleId}", vehicleId)
                .retrieve()
                .body(VehicleSnapshot.class);
    }
}
