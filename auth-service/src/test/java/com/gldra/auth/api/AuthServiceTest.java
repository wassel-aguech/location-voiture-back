package com.gldra.auth.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.auth.security.JwtService;
import com.gldra.auth.user.Role;
import com.gldra.auth.user.User;
import com.gldra.auth.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService);
    }

    @Test
    void registerCreatesClientByDefaultAndNormalizesEmail() {
        when(userRepository.existsByEmail("client@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("token");

        AuthDtos.AuthResponse response = authService.register(
                new AuthDtos.RegisterRequest("Client Test", " Client@Example.com ", "secret123", null));

        assertThat(response.token()).isEqualTo("token");
        assertThat(response.email()).isEqualTo("client@example.com");
        assertThat(response.fullName()).isEqualTo("Client Test");
        assertThat(response.role()).isEqualTo(Role.CLIENT);
    }

    @Test
    void registerCreatesAgencyWhenRequested() {
        when(userRepository.existsByEmail("agency@example.com")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("encoded");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("token");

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

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("client@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new AuthDtos.RegisterRequest("Client Test", "client@example.com", "secret123", Role.CLIENT)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void loginRejectsWrongPassword() {
        User user = user("client@example.com", Role.CLIENT);
        when(userRepository.findByEmail("client@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", "encoded")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(
                new AuthDtos.LoginRequest("client@example.com", "wrong-password")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void profileReturnsUserData() {
        when(userRepository.findByEmail("client@example.com"))
                .thenReturn(Optional.of(user("client@example.com", Role.CLIENT)));

        AuthDtos.UserProfile profile = authService.profile("client@example.com");

        assertThat(profile.email()).isEqualTo("client@example.com");
        assertThat(profile.fullName()).isEqualTo("Client Test");
        assertThat(profile.role()).isEqualTo(Role.CLIENT);
    }

    private User user(String email, Role role) {
        User user = new User();
        user.setFullName("Client Test");
        user.setEmail(email);
        user.setPassword("encoded");
        user.setRole(role);
        return user;
    }
}
