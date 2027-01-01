package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.VehicleResponse;
import com.gldra.vehicle.domain.VehicleStatus;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/internal/vehicles")
public class InternalVehicleController {
    private final VehicleService vehicleService;
    private final byte[] internalKey;

    public InternalVehicleController(VehicleService vehicleService,
                                     @Value("${app.internal.api-key}") String internalKey) {
        this.vehicleService = vehicleService;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @PatchMapping("/{id}/status")
    public VehicleResponse updateStatus(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @PathVariable Long id,
            @RequestParam VehicleStatus status) {
        verifyKey(key);
        return vehicleService.updateStatusInternal(id, status);
    }

    private void verifyKey(String providedKey) {
        if (providedKey == null || !MessageDigest.isEqual(internalKey,
                providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clé interne invalide");
        }
    }
}
