package com.gldra.user.api;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/internal/users")
public class InternalUserController {
    private final UserService userService;
    private final byte[] internalKey;

    public InternalUserController(UserService userService,
                                  @Value("${app.internal.api-key}") String internalKey) {
        this.userService = userService;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping
    public UserDtos.UserSummary create(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @Valid @RequestBody UserDtos.CreateUserRequest request) {
        verifyKey(key);
        return userService.register(request);
    }

    @PostMapping("/authenticate")
    public UserDtos.UserSummary authenticate(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @Valid @RequestBody UserDtos.AuthenticateRequest request) {
        verifyKey(key);
        return userService.authenticate(request);
    }

    @GetMapping("/{id}")
    public UserDtos.UserSummary findById(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @PathVariable Long id) {
        verifyKey(key);
        return userService.summaryById(id);
    }

    @GetMapping("/by-email")
    public UserDtos.UserSummary findByEmail(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestParam String email) {
        verifyKey(key);
        return userService.summaryByEmail(email);
    }

    private void verifyKey(String providedKey) {
        if (providedKey == null || !MessageDigest.isEqual(internalKey,
                providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clé interne invalide");
        }
    }
}
