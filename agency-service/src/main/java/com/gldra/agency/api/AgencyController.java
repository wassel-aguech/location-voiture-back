package com.gldra.agency.api;

import com.gldra.agency.api.dto.AgencyNotificationResponse;
import com.gldra.agency.api.dto.AgencyRequest;
import com.gldra.agency.api.dto.AgencyResponse;
import com.gldra.agency.domain.AgencyStatus;
import com.gldra.agency.security.JwtUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/agencies")
public class AgencyController {
    private final AgencyService agencyService;

    public AgencyController(AgencyService agencyService) {
        this.agencyService = agencyService;
    }

    @GetMapping
    public List<AgencyResponse> list(@RequestParam(required = false) String query,
                                     @RequestParam(required = false) String city) {
        return agencyService.list(query, city);
    }

    @GetMapping("/me")
    public AgencyResponse me(@AuthenticationPrincipal JwtUser user) {
        return agencyService.getMine(user.userId());
    }

    @PutMapping("/me")
    @PreAuthorize("hasRole('AGENCY')")
    public AgencyResponse updateMine(@AuthenticationPrincipal JwtUser user,
                                     @Valid @RequestBody AgencyRequest request) {
        return agencyService.updateMine(user.userId(), request);
    }

    @GetMapping("/me/notifications")
    @PreAuthorize("hasRole('AGENCY')")
    public List<AgencyNotificationResponse> notifications(@AuthenticationPrincipal JwtUser user) {
        return agencyService.listNotifications(user.userId());
    }

    @GetMapping("/me/notifications/unread-count")
    @PreAuthorize("hasRole('AGENCY')")
    public UnreadCount unreadCount(@AuthenticationPrincipal JwtUser user) {
        return new UnreadCount(agencyService.countUnreadNotifications(user.userId()));
    }

    @PatchMapping("/me/notifications/{notificationId}/read")
    @PreAuthorize("hasRole('AGENCY')")
    public AgencyNotificationResponse markNotificationRead(@AuthenticationPrincipal JwtUser user,
                                                           @PathVariable Long notificationId) {
        return agencyService.markNotificationRead(user.userId(), notificationId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('AGENCY')")
    public AgencyResponse create(@AuthenticationPrincipal JwtUser user,
                                 @Valid @RequestBody AgencyRequest request) {
        return agencyService.create(user.userId(), request);
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AgencyResponse> adminList() {
        return agencyService.adminList();
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public AgencyResponse updateStatus(@PathVariable Long id, @RequestParam AgencyStatus status) {
        return agencyService.updateStatus(id, status);
    }

    @GetMapping("/{id}")
    public AgencyResponse get(@PathVariable Long id) {
        return agencyService.get(id);
    }

    public record UnreadCount(long count) {
    }
}
