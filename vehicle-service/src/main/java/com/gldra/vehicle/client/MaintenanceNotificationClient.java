package com.gldra.vehicle.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class MaintenanceNotificationClient {
    private final RestClient restClient;

    public MaintenanceNotificationClient(@LoadBalanced RestClient.Builder builder,
                                         @Value("${app.internal.api-key}") String internalKey) {
        this.restClient = builder
                .baseUrl("http://notification-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public void sendReminder(Long agencyOwnerUserId, Long vehicleId, String title, String message) {
        restClient.post()
                .uri("/api/internal/notifications")
                .body(new NotificationPayload(agencyOwnerUserId, "AGENCY", "MAINTENANCE_REMINDER",
                        title, message, "/agence?maintenanceVehicle=" + vehicleId))
                .retrieve()
                .toBodilessEntity();
    }

    private record NotificationPayload(Long recipientId, String recipientRole, String type,
                                       String title, String message, String link) {
    }
}
