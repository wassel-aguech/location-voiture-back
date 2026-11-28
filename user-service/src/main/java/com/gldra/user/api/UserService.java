package com.gldra.user.api;

import com.gldra.user.domain.Role;
import com.gldra.user.domain.User;
import com.gldra.user.domain.UserRepository;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserDtos.UserSummary register(UserDtos.CreateUserRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette adresse email est déjà utilisée");
        }

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(request.role() == null ? Role.CLIENT : request.role());
        return UserDtos.UserSummary.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public UserDtos.UserSummary authenticate(UserDtos.AuthenticateRequest request) {
        User user = userRepository.findByEmail(normalizeEmail(request.email()))
                .orElseThrow(UserService::invalidCredentials);
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            throw invalidCredentials();
        }
        return UserDtos.UserSummary.from(user);
    }

    @Transactional(readOnly = true)
    public UserDtos.UserSummary summaryById(Long id) {
        return UserDtos.UserSummary.from(findUser(id));
    }

    @Transactional(readOnly = true)
    public UserDtos.UserSummary summaryByEmail(String email) {
        return UserDtos.UserSummary.from(userRepository.findByEmail(normalizeEmail(email))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable")));
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse profile(Long userId) {
        return UserDtos.UserResponse.from(findUser(userId));
    }

    @Transactional
    public UserDtos.UserResponse updateProfile(Long userId, UserDtos.UpdateProfileRequest request) {
        User user = findUser(userId);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        return UserDtos.UserResponse.from(userRepository.save(user));
    }

    @Transactional
    public void changePassword(Long userId, UserDtos.ChangePasswordRequest request) {
        User user = findUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le mot de passe actuel est incorrect");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public List<UserDtos.UserResponse> listAll() {
        return userRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(UserDtos.UserResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserDtos.UserResponse get(Long id) {
        return UserDtos.UserResponse.from(findUser(id));
    }

    @Transactional
    public UserDtos.UserResponse updateRole(Long adminUserId, Long id, Role role) {
        if (id.equals(adminUserId) && role != Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Vous ne pouvez pas retirer votre propre rôle administrateur");
        }
        User user = findUser(id);
        user.setRole(role);
        return UserDtos.UserResponse.from(userRepository.save(user));
    }

    private User findUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Utilisateur introuvable"));
    }

    private static ResponseStatusException invalidCredentials() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                "Email ou mot de passe incorrect");
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
