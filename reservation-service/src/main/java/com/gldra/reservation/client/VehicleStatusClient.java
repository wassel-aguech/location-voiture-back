package com.gldra.reservation.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class VehicleStatusClient {
    private final RestClient restClient;

    public VehicleStatusClient(@LoadBalanced RestClient.Builder builder,
                               @Value("${app.internal.api-key}") String internalKey) {
        this.restClient = builder
                .baseUrl("http://vehicle-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public void updateStatus(Long vehicleId, String status) {
        restClient.patch()
                .uri("/api/internal/vehicles/{vehicleId}/status?status={status}", vehicleId, status)
                .retrieve()
                .toBodilessEntity();
    }
}
