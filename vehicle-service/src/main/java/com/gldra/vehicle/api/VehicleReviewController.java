package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.VehicleReviewDtos;
import com.gldra.vehicle.security.JwtUser;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleReviewController {
    private final VehicleReviewService reviewService;

    public VehicleReviewController(VehicleReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/ratings")
    public List<VehicleReviewDtos.RatingResponse> ratings() {
        return reviewService.ratings();
    }

    @GetMapping("/admin/reviews")
    @PreAuthorize("hasRole('ADMIN')")
    public List<VehicleReviewDtos.AdminReviewResponse> adminReviews() {
        return reviewService.adminList();
    }

    @DeleteMapping("/admin/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void adminDelete(@PathVariable Long reviewId) {
        reviewService.adminDelete(reviewId);
    }

    @GetMapping("/{vehicleId}/reviews")
    public List<VehicleReviewDtos.ReviewResponse> list(@PathVariable Long vehicleId) {
        return reviewService.list(vehicleId);
    }

    @GetMapping("/{vehicleId}/reviews/summary")
    public VehicleReviewDtos.ReviewSummary summary(@PathVariable Long vehicleId) {
        return reviewService.summary(vehicleId);
    }

    @PostMapping("/{vehicleId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public VehicleReviewDtos.ReviewResponse create(
            @AuthenticationPrincipal JwtUser user,
            @PathVariable Long vehicleId,
            @Valid @RequestBody VehicleReviewDtos.ReviewRequest request) {
        return reviewService.create(user, vehicleId, request);
    }

    @PutMapping("/{vehicleId}/reviews/me")
    @PreAuthorize("hasRole('CLIENT')")
    public VehicleReviewDtos.ReviewResponse update(
            @AuthenticationPrincipal JwtUser user,
            @PathVariable Long vehicleId,
            @Valid @RequestBody VehicleReviewDtos.ReviewRequest request) {
        return reviewService.update(user, vehicleId, request);
    }

    @DeleteMapping("/{vehicleId}/reviews/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENT')")
    public void delete(@AuthenticationPrincipal JwtUser user, @PathVariable Long vehicleId) {
        reviewService.delete(user, vehicleId);
    }
}
