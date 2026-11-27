package com.gldra.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.auth.client.UserClient;
import com.gldra.auth.domain.Role;
import com.gldra.auth.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UserClient userClient;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userClient, jwtService);
    }

    @Test
    void registerCreatesClientByDefaultAndNormalizesEmail() {
        when(userClient.create(any(UserClient.CreateUserPayload.class)))
                .thenReturn(new UserClient.UserSummary(1L, "Client Test", "client@example.com", Role.CLIENT));
        when(jwtService.generateToken(1L, "client@example.com", "Client Test", Role.CLIENT))
                .thenReturn("token");

        AuthDtos.AuthResponse response = authService.register(
                new AuthDtos.RegisterRequest("Client Test", " Client@Example.com ", "secret123", null));

        ArgumentCaptor<UserClient.CreateUserPayload> captor =
                ArgumentCaptor.forClass(UserClient.CreateUserPayload.class);
        verify(userClient).create(captor.capture());
        assertThat(captor.getValue().email()).isEqualTo("client@example.com");
        assertThat(captor.getValue().role()).isEqualTo(Role.CLIENT);
        assertThat(response.token()).isEqualTo("token");
        assertThat(response.role()).isEqualTo(Role.CLIENT);
    }

    @Test
    void registerCreatesAgencyWhenRequested() {
        when(userClient.create(any(UserClient.CreateUserPayload.class)))
                .thenReturn(new UserClient.UserSummary(2L, "Agence Test", "agency@example.com", Role.AGENCY));
        when(jwtService.generateToken(2L, "agency@example.com", "Agence Test", Role.AGENCY))
                .thenReturn("token");

        AuthDtos.AuthResponse response = authService.register(
                new AuthDtos.RegisterRequest("Agence Test", "agency@example.com", "secret123", Role.AGENCY));

        assertThat(response.role()).isEqualTo(Role.AGENCY);
    }

    @Test
    void registerRejectsAdminRole() {
        assertThatThrownBy(() -> authService.register(
                new AuthDtos.RegisterRequest("Admin Test", "admin@example.com", "secret123", Role.ADMIN)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(userClient, never()).create(any(UserClient.CreateUserPayload.class));
    }

    @Test
    void registerMapsDuplicateEmailToConflict() {
        when(userClient.create(any(UserClient.CreateUserPayload.class)))
                .thenThrow(HttpClientErrorException.create(HttpStatus.CONFLICT, "Conflict", null, null, null));

        assertThatThrownBy(() -> authService.register(
                new AuthDtos.RegisterRequest("Client Test", "client@example.com", "secret123", Role.CLIENT)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void loginMapsInvalidCredentialsToUnauthorized() {
        when(userClient.authenticate(any(UserClient.AuthenticatePayload.class)))
                .thenThrow(HttpClientErrorException.create(HttpStatus.UNAUTHORIZED, "Unauthorized", null, null, null));

        assertThatThrownBy(() -> authService.login(
                new AuthDtos.LoginRequest("client@example.com", "wrong-password")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void profileReturnsUserData() {
        when(userClient.findByEmail("client@example.com"))
                .thenReturn(new UserClient.UserSummary(1L, "Client Test", "client@example.com", Role.CLIENT));

        AuthDtos.UserProfile profile = authService.profile("client@example.com");

        assertThat(profile.userId()).isEqualTo(1L);
        assertThat(profile.email()).isEqualTo("client@example.com");
        assertThat(profile.fullName()).isEqualTo("Client Test");
        assertThat(profile.role()).isEqualTo(Role.CLIENT);
    }
}
