package com.gldra.agency.api;

import com.gldra.agency.api.dto.AgencyNotificationResponse;
import com.gldra.agency.api.dto.AgencySummary;
import com.gldra.agency.api.dto.CreateNotificationRequest;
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
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/internal/agencies")
public class InternalAgencyController {
    private final AgencyService agencyService;
    private final byte[] internalKey;

    public InternalAgencyController(AgencyService agencyService,
                                    @Value("${app.internal.api-key}") String internalKey) {
        this.agencyService = agencyService;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/owner/{ownerUserId}")
    public AgencySummary findByOwner(@RequestHeader(value = "X-Internal-Key", required = false) String key,
                                     @PathVariable Long ownerUserId) {
        verifyKey(key);
        return agencyService.findOwnerSummary(ownerUserId);
    }

    @PostMapping("/{agencyId}/notifications")
    public AgencyNotificationResponse createNotification(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @PathVariable Long agencyId,
            @Valid @RequestBody CreateNotificationRequest request) {
        verifyKey(key);
        return agencyService.createNotification(agencyId, request);
    }

    private void verifyKey(String providedKey) {
        if (providedKey == null || !MessageDigest.isEqual(internalKey,
                providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clé interne invalide");
        }
    }
}
