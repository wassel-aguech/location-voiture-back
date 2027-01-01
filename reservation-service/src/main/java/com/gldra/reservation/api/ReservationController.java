package com.gldra.reservation.api;

import com.gldra.reservation.api.dto.AgencyCancellationRequest;
import com.gldra.reservation.api.dto.CreateReservationRequest;
import com.gldra.reservation.api.dto.ReservationResponse;
import com.gldra.reservation.domain.ReservationStatus;
import com.gldra.reservation.security.JwtUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {
    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public ReservationResponse create(@AuthenticationPrincipal JwtUser user,
                                      @Valid @RequestBody CreateReservationRequest request) {
        return reservationService.create(user, request);
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<ReservationResponse> mine(@AuthenticationPrincipal JwtUser user) {
        return reservationService.listMine(user.userId());
    }

    @GetMapping("/agency")
    @PreAuthorize("hasRole('AGENCY')")
    public List<ReservationResponse> agency(@AuthenticationPrincipal JwtUser user) {
        return reservationService.listAgency(user.userId());
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ReservationResponse> adminList() {
        return reservationService.listAll();
    }

    @GetMapping("/{id}")
    public ReservationResponse get(@AuthenticationPrincipal JwtUser user, @PathVariable Long id) {
        return reservationService.get(user, id);
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('AGENCY')")
    public ReservationResponse updateStatus(@AuthenticationPrincipal JwtUser user,
                                            @PathVariable Long id,
                                            @RequestParam ReservationStatus status) {
        return reservationService.updateStatus(user, id, status);
    }

    @PatchMapping("/{id}/agency-cancel")
    @PreAuthorize("hasRole('AGENCY')")
    public ReservationResponse cancelByAgency(@AuthenticationPrincipal JwtUser user,
                                              @PathVariable Long id,
                                              @Valid @RequestBody AgencyCancellationRequest request) {
        return reservationService.cancelByAgency(user, id, request.reason());
    }

    @PatchMapping("/{id}/cancel")
    @PreAuthorize("hasRole('CLIENT')")
    public ReservationResponse cancel(@AuthenticationPrincipal JwtUser user, @PathVariable Long id) {
        return reservationService.cancel(user, id);
    }
}
