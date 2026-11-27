package com.gldra.auth.client;

import com.gldra.auth.domain.Role;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class UserClient {
    private final RestClient restClient;

    public UserClient(@LoadBalanced RestClient.Builder builder,
                      @Value("${app.internal.api-key}") String internalKey) {
        this.restClient = builder
                .baseUrl("http://user-service")
                .defaultHeader("X-Internal-Key", internalKey)
                .build();
    }

    public UserSummary create(CreateUserPayload payload) {
        return restClient.post()
                .uri("/api/internal/users")
                .body(payload)
                .retrieve()
                .body(UserSummary.class);
    }

    public UserSummary authenticate(AuthenticatePayload payload) {
        return restClient.post()
                .uri("/api/internal/users/authenticate")
                .body(payload)
                .retrieve()
                .body(UserSummary.class);
    }

    public UserSummary findByEmail(String email) {
        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/internal/users/by-email")
                        .queryParam("email", email)
                        .build())
                .retrieve()
                .body(UserSummary.class);
    }

    public record UserSummary(Long id, String fullName, String email, Role role) { }

    public record CreateUserPayload(String fullName, String email, String password, Role role) { }

    public record AuthenticatePayload(String email, String password) { }
}
