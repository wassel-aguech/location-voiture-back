package com.gldra.reservation.client;

import com.gldra.reservation.api.dto.AgencyRef;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class AgencyLookupClient {
    private final RestClient restClient;

    public AgencyLookupClient(@LoadBalanced RestClient.Builder builder,
                              @Value("${app.internal.api-key}") String internalKey) {
        this.restClient = builder
                .baseUrl("http://agency-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public AgencyRef findOwner(Long ownerUserId) {
        return restClient.get()
                .uri("/api/internal/agencies/owner/{ownerUserId}", ownerUserId)
                .retrieve()
                .body(AgencyRef.class);
    }

    public void notifyAgency(Long agencyId, String title, String message, String type) {
        restClient.post()
                .uri("/api/internal/agencies/{agencyId}/notifications", agencyId)
                .body(new NotificationPayload(title, message, type))
                .retrieve()
                .toBodilessEntity();
    }

    private record NotificationPayload(String title, String message, String type) {
    }
}
