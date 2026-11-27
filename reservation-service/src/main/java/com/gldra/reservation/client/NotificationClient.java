package com.gldra.reservation.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class NotificationClient {
    private final RestClient restClient;

    public NotificationClient(@LoadBalanced RestClient.Builder builder,
                              @Value("${app.internal.api-key}") String internalKey) {
        this.restClient = builder
                .baseUrl("http://notification-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public void notifyUser(Long recipientId, String recipientRole, String type,
                           String title, String message, String link) {
        restClient.post()
                .uri("/api/internal/notifications")
                .body(new NotificationPayload(recipientId, recipientRole, type, title, message, link))
                .retrieve()
                .toBodilessEntity();
    }

    private record NotificationPayload(Long recipientId, String recipientRole, String type,
                                       String title, String message, String link) {
    }
}
