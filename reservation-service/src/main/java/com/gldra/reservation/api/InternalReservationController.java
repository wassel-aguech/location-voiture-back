package com.gldra.reservation.api;

import com.gldra.reservation.api.dto.BusyRangeResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/internal/reservations")
public class InternalReservationController {
    private final ReservationService reservationService;
    private final byte[] internalKey;

    public InternalReservationController(ReservationService reservationService,
                                         @Value("${app.internal.api-key}") String internalKey) {
        this.reservationService = reservationService;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/unavailable-vehicles")
    public List<Long> unavailableVehicles(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        verifyKey(key);
        return reservationService.unavailableVehicleIds(startDate, endDate);
    }

    @GetMapping("/vehicle/{vehicleId}/busy-ranges")
    public List<BusyRangeResponse> busyRanges(
            @RequestHeader(value = "X-Internal-Key", required = false) String key,
            @PathVariable Long vehicleId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        verifyKey(key);
        return reservationService.busyRanges(vehicleId, from, to);
    }

    private void verifyKey(String providedKey) {
        if (providedKey == null || !MessageDigest.isEqual(internalKey,
                providedKey.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Clé interne invalide");
        }
    }
}
