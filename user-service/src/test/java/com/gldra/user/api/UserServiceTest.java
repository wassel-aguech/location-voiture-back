package com.gldra.user.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.user.domain.Role;
import com.gldra.user.domain.User;
import com.gldra.user.domain.UserRepository;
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
class UserServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void rejectsSelfDemotion() {
        assertThatThrownBy(() -> userService.updateRole(1L, 1L, Role.CLIENT))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void allowsKeepingOwnAdminRole() {
        User admin = user(1L, Role.ADMIN);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(userRepository.save(admin)).thenReturn(admin);

        UserDtos.UserResponse response = userService.updateRole(1L, 1L, Role.ADMIN);

        assertThat(response.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void updatesAnotherUserRole() {
        User client = user(2L, Role.CLIENT);
        when(userRepository.findById(2L)).thenReturn(Optional.of(client));
        when(userRepository.save(client)).thenReturn(client);

        UserDtos.UserResponse response = userService.updateRole(1L, 2L, Role.AGENCY);

        assertThat(response.role()).isEqualTo(Role.AGENCY);
    }

    private User user(Long id, Role role) {
        User user = new User();
        user.setFullName("Utilisateur Test");
        user.setEmail("test" + id + "@driveo.tn");
        user.setPassword("hash");
        user.setRole(role);
        org.springframework.test.util.ReflectionTestUtils.setField(user, "id", id);
        return user;
    }
}
