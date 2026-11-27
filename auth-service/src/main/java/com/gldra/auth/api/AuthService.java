package com.gldra.auth.api;

import com.gldra.auth.client.UserClient;
import com.gldra.auth.domain.Role;
import com.gldra.auth.security.JwtService;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    private final UserClient userClient;
    private final JwtService jwtService;

    public AuthService(UserClient userClient, JwtService jwtService) {
        this.userClient = userClient;
        this.jwtService = jwtService;
    }

    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        Role role = resolveRole(request.role());
        UserClient.UserSummary user;
        try {
            user = userClient.create(new UserClient.CreateUserPayload(
                    request.fullName().trim(),
                    normalizeEmail(request.email()),
                    request.password(),
                    role));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 409) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Cette adresse email est déjà utilisée");
            }
            throw unavailable();
        } catch (ResourceAccessException exception) {
            throw unavailable();
        }
        return response(user);
    }

    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        UserClient.UserSummary user;
        try {
            user = userClient.authenticate(new UserClient.AuthenticatePayload(
                    normalizeEmail(request.email()),
                    request.password()));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Email ou mot de passe incorrect");
            }
            throw unavailable();
        } catch (ResourceAccessException exception) {
            throw unavailable();
        }
        return response(user);
    }

    public AuthDtos.UserProfile profile(String email) {
        try {
            UserClient.UserSummary user = userClient.findByEmail(email);
            return new AuthDtos.UserProfile(user.id(), user.fullName(), user.email(), user.role());
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Utilisateur introuvable");
            }
            throw unavailable();
        } catch (ResourceAccessException exception) {
            throw unavailable();
        }
    }

    private Role resolveRole(Role requestedRole) {
        if (requestedRole == null) {
            return Role.CLIENT;
        }
        if (requestedRole == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le rôle administrateur ne peut pas être créé publiquement");
        }
        return requestedRole;
    }

    private AuthDtos.AuthResponse response(UserClient.UserSummary user) {
        String token = jwtService.generateToken(user.id(), user.email(), user.fullName(), user.role());
        return new AuthDtos.AuthResponse(token, user.id(), user.fullName(), user.email(), user.role());
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Le service utilisateurs est momentanément indisponible");
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
