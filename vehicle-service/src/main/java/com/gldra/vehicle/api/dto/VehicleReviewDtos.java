package com.gldra.vehicle.api.dto;

import com.gldra.vehicle.domain.VehicleRating;
import com.gldra.vehicle.domain.VehicleReview;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class VehicleReviewDtos {
    private VehicleReviewDtos() { }

    public record ReviewRequest(
            @NotNull(message = "La note est obligatoire")
            @Min(value = 1, message = "La note doit être comprise entre 1 et 5")
            @Max(value = 5, message = "La note doit être comprise entre 1 et 5")
            Integer rating,
            @Size(max = 1000, message = "Le commentaire ne peut pas dépasser 1000 caractères")
            String comment) { }

    public record ReviewResponse(
            Long id,
            Long vehicleId,
            Long userId,
            String userName,
            Integer rating,
            String comment,
            Instant createdAt,
            Instant updatedAt) {
        public static ReviewResponse from(VehicleReview review) {
            return new ReviewResponse(
                    review.getId(),
                    review.getVehicleId(),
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
            Long vehicleId,
            String vehicleLabel,
            Long userId,
            String userName,
            Integer rating,
            String comment,
            Instant createdAt,
            Instant updatedAt) {
        public static AdminReviewResponse from(VehicleReview review, String vehicleLabel) {
            return new AdminReviewResponse(
                    review.getId(),
                    review.getVehicleId(),
                    vehicleLabel,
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

    public record RatingResponse(Long vehicleId, Double averageRating, long reviewCount) {
        public static RatingResponse from(VehicleRating rating) {
            return new RatingResponse(
                    rating.getVehicleId(),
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
