package com.gldra.notification.api;

import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/internal/notifications")
public class InternalNotificationController {
    private final NotificationService notificationService;
    private final byte[] internalKey;

    public InternalNotificationController(NotificationService notificationService,
                                          @Value("${app.internal.api-key}") String internalKey) {
        this.notificationService = notificationService;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @PostMapping
    public NotificationDtos.NotificationResponse create(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @Valid @RequestBody NotificationDtos.CreateNotificationRequest request) {
        verifyKey(key);
        return notificationService.create(request);
    }

    private void verifyKey(String providedKey) {
        if (providedKey == null || !MessageDigest.isEqual(internalKey,
                providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clé interne invalide");
        }
    }
}
