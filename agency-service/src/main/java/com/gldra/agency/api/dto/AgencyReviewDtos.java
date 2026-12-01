package com.gldra.agency.api.dto;

import com.gldra.agency.domain.AgencyRating;
import com.gldra.agency.domain.AgencyReview;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class AgencyReviewDtos {
    private AgencyReviewDtos() { }

    public record ReviewRequest(
            @NotNull(message = "La note est obligatoire")
            @Min(value = 1, message = "La note doit être comprise entre 1 et 5")
            @Max(value = 5, message = "La note doit être comprise entre 1 et 5")
            Integer rating,
            @Size(max = 1000, message = "Le commentaire ne peut pas dépasser 1000 caractères")
            String comment) { }

    public record ReviewResponse(
            Long id,
            Long agencyId,
            Long userId,
            String userName,
            Integer rating,
            String comment,
            Instant createdAt,
            Instant updatedAt) {
        public static ReviewResponse from(AgencyReview review) {
            return new ReviewResponse(
                    review.getId(),
                    review.getAgencyId(),
                    review.getUserId(),
                    review.getUserName(),
                    review.getRating(),
                    review.getComment(),
                    review.getCreatedAt(),
                    review.getUpdatedAt());
        }
    }

    public record AdminReviewResponse(
            Long id,
            Long agencyId,
            String agencyName,
            Long userId,
            String userName,
            Integer rating,
            String comment,
            Instant createdAt,
            Instant updatedAt) {
        public static AdminReviewResponse from(AgencyReview review, String agencyName) {
            return new AdminReviewResponse(
                    review.getId(),
                    review.getAgencyId(),
                    agencyName,
                    review.getUserId(),
                    review.getUserName(),
                    review.getRating(),
                    review.getComment(),
                    review.getCreatedAt(),
                    review.getUpdatedAt());
        }
    }

    public record ReviewSummary(Double averageRating, long reviewCount) {
    }

    public record RatingResponse(Long agencyId, Double averageRating, long reviewCount) {
        public static RatingResponse from(AgencyRating rating) {
            return new RatingResponse(
                    rating.getAgencyId(),
                    round(rating.getAverageRating()),
                    rating.getReviewCount() == null ? 0 : rating.getReviewCount());
        }

        private static Double round(Double value) {
            if (value == null) {
                return null;
            }
            return Math.round(value * 10.0) / 10.0;
        }
    }
}
