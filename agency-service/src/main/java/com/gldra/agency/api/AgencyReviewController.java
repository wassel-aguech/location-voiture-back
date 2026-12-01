package com.gldra.agency.api;

import com.gldra.agency.api.dto.AgencyReviewDtos;
import com.gldra.agency.security.JwtUser;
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
@RequestMapping("/api/agencies")
public class AgencyReviewController {
    private final AgencyReviewService reviewService;

    public AgencyReviewController(AgencyReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/ratings")
    public List<AgencyReviewDtos.RatingResponse> ratings() {
        return reviewService.ratings();
    }

    @GetMapping("/admin/reviews")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AgencyReviewDtos.AdminReviewResponse> adminReviews() {
        return reviewService.adminList();
    }

    @DeleteMapping("/admin/reviews/{reviewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void adminDelete(@PathVariable Long reviewId) {
        reviewService.adminDelete(reviewId);
    }

    @GetMapping("/{agencyId}/reviews")
    public List<AgencyReviewDtos.ReviewResponse> list(@PathVariable Long agencyId) {
        return reviewService.list(agencyId);
    }

    @GetMapping("/{agencyId}/reviews/summary")
    public AgencyReviewDtos.ReviewSummary summary(@PathVariable Long agencyId) {
        return reviewService.summary(agencyId);
    }

    @PostMapping("/{agencyId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CLIENT')")
    public AgencyReviewDtos.ReviewResponse create(
            @AuthenticationPrincipal JwtUser user,
            @PathVariable Long agencyId,
            @Valid @RequestBody AgencyReviewDtos.ReviewRequest request) {
        return reviewService.create(user, agencyId, request);
    }

    @PutMapping("/{agencyId}/reviews/me")
    @PreAuthorize("hasRole('CLIENT')")
    public AgencyReviewDtos.ReviewResponse update(
            @AuthenticationPrincipal JwtUser user,
            @PathVariable Long agencyId,
            @Valid @RequestBody AgencyReviewDtos.ReviewRequest request) {
        return reviewService.update(user, agencyId, request);
    }

    @DeleteMapping("/{agencyId}/reviews/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('CLIENT')")
    public void delete(@AuthenticationPrincipal JwtUser user, @PathVariable Long agencyId) {
        reviewService.delete(user, agencyId);
    }
}
