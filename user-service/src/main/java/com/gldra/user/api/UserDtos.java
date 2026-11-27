package com.gldra.user.api;

import com.gldra.user.domain.FavoriteVehicle;
import com.gldra.user.domain.Role;
import com.gldra.user.domain.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class UserDtos {
    private UserDtos() { }

    public record UserResponse(
            Long id,
            String fullName,
            String email,
            String phone,
            Role role,
            Instant createdAt) {
        public static UserResponse from(User user) {
            return new UserResponse(user.getId(), user.getFullName(), user.getEmail(),
                    user.getPhone(), user.getRole(), user.getCreatedAt());
        }
    }

    public record UserSummary(Long id, String fullName, String email, Role role) {
        public static UserSummary from(User user) {
            return new UserSummary(user.getId(), user.getFullName(), user.getEmail(), user.getRole());
        }
    }

    public record FavoriteResponse(Long vehicleId, Instant createdAt) {
        public static FavoriteResponse from(FavoriteVehicle favorite) {
            return new FavoriteResponse(favorite.getVehicleId(), favorite.getCreatedAt());
        }
    }

    public record UpdateProfileRequest(
            @NotBlank(message = "Le nom complet est obligatoire")
            @Size(min = 2, max = 120, message = "Le nom doit contenir entre 2 et 120 caractères")
            String fullName,
            @Size(max = 40, message = "Le téléphone ne peut pas dépasser 40 caractères")
            String phone) { }

    public record ChangePasswordRequest(
            @NotBlank(message = "Le mot de passe actuel est obligatoire") String currentPassword,
            @NotBlank(message = "Le nouveau mot de passe est obligatoire")
            @Size(min = 6, max = 100, message = "Le mot de passe doit contenir entre 6 et 100 caractères")
            String newPassword) { }

    public record CreateUserRequest(
            @NotBlank(message = "Le nom complet est obligatoire")
            @Size(min = 2, max = 120, message = "Le nom doit contenir entre 2 et 120 caractères")
            String fullName,
            @NotBlank(message = "L'email est obligatoire")
            @Email(message = "L'adresse email est invalide")
            String email,
            @NotBlank(message = "Le mot de passe est obligatoire")
            @Size(min = 6, max = 100, message = "Le mot de passe doit contenir entre 6 et 100 caractères")
            String password,
            Role role) { }

    public record AuthenticateRequest(
            @NotBlank(message = "L'email est obligatoire")
            @Email(message = "L'adresse email est invalide")
            String email,
            @NotBlank(message = "Le mot de passe est obligatoire") String password) { }

    public record UpdateRoleRequest(@NotNull(message = "Le rôle est obligatoire") Role role) { }
}
