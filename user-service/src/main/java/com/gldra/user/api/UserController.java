package com.gldra.user.api;

import com.gldra.user.security.JwtUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public UserDtos.UserResponse me(@AuthenticationPrincipal JwtUser user) {
        return userService.profile(user.userId());
    }

    @PutMapping("/me")
    public UserDtos.UserResponse updateMe(@AuthenticationPrincipal JwtUser user,
                                          @Valid @RequestBody UserDtos.UpdateProfileRequest request) {
        return userService.updateProfile(user.userId(), request);
    }

    @PatchMapping("/me/password")
    public void changePassword(@AuthenticationPrincipal JwtUser user,
                               @Valid @RequestBody UserDtos.ChangePasswordRequest request) {
        userService.changePassword(user.userId(), request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserDtos.UserResponse> list() {
        return userService.listAll();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDtos.UserResponse get(@PathVariable Long id) {
        return userService.get(id);
    }

    @PatchMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDtos.UserResponse updateRole(@AuthenticationPrincipal JwtUser admin,
                                            @PathVariable Long id,
                                            @Valid @RequestBody UserDtos.UpdateRoleRequest request) {
        return userService.updateRole(admin.userId(), id, request.role());
    }
}
