package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.VehicleReviewDtos;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleRating;
import com.gldra.vehicle.domain.VehicleRepository;
import com.gldra.vehicle.domain.VehicleReview;
import com.gldra.vehicle.domain.VehicleReviewRepository;
import com.gldra.vehicle.security.JwtUser;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VehicleReviewService {
    private final VehicleReviewRepository reviewRepository;
    private final VehicleRepository vehicleRepository;

    public VehicleReviewService(VehicleReviewRepository reviewRepository,
                                VehicleRepository vehicleRepository) {
        this.reviewRepository = reviewRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @Transactional(readOnly = true)
    public List<VehicleReviewDtos.ReviewResponse> list(Long vehicleId) {
        requireVehicle(vehicleId);
        return reviewRepository.findByVehicleIdOrderByCreatedAtDesc(vehicleId).stream()
                .map(VehicleReviewDtos.ReviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public VehicleReviewDtos.ReviewSummary summary(Long vehicleId) {
        requireVehicle(vehicleId);
        Double average = reviewRepository.findAverageRating(vehicleId);
        long count = reviewRepository.countByVehicleId(vehicleId);
        return new VehicleReviewDtos.ReviewSummary(round(average), count);
    }

    @Transactional(readOnly = true)
    public List<VehicleReviewDtos.RatingResponse> ratings() {
        return reviewRepository.findAllRatings().stream()
                .map(VehicleReviewDtos.RatingResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleReviewDtos.AdminReviewResponse> adminList() {
        List<VehicleReview> reviews = reviewRepository.findAllByOrderByCreatedAtDesc();
        List<Long> vehicleIds = reviews.stream()
                .map(VehicleReview::getVehicleId)
                .distinct()
                .toList();
        Map<Long, String> labels = vehicleRepository.findAllById(vehicleIds).stream()
                .collect(Collectors.toMap(Vehicle::getId,
                        vehicle -> vehicle.getBrand() + " " + vehicle.getModel()));
        return reviews.stream()
                .map(review -> VehicleReviewDtos.AdminReviewResponse.from(
                        review,
                        labels.getOrDefault(review.getVehicleId(),
                                "Véhicule #" + review.getVehicleId())))
                .toList();
    }

    @Transactional
    public void adminDelete(Long reviewId) {
        VehicleReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Avis introuvable"));
        reviewRepository.delete(review);
    }

    @Transactional
    public VehicleReviewDtos.ReviewResponse create(JwtUser user, Long vehicleId,
                                                   VehicleReviewDtos.ReviewRequest request) {
        requireVehicle(vehicleId);
        if (reviewRepository.findByVehicleIdAndUserId(vehicleId, user.userId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous avez déjà publié un avis sur ce véhicule");
        }

        VehicleReview review = new VehicleReview();
        review.setVehicleId(vehicleId);
        review.setUserId(user.userId());
        review.setUserName(displayName(user));
        review.setRating(request.rating());
        review.setComment(trimToNull(request.comment()));
        return VehicleReviewDtos.ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional
    public VehicleReviewDtos.ReviewResponse update(JwtUser user, Long vehicleId,
                                                   VehicleReviewDtos.ReviewRequest request) {
        requireVehicle(vehicleId);
        VehicleReview review = reviewRepository.findByVehicleIdAndUserId(vehicleId, user.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Aucun avis à modifier pour ce véhicule"));
        review.setUserName(displayName(user));
        review.setRating(request.rating());
        review.setComment(trimToNull(request.comment()));
        return VehicleReviewDtos.ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional
    public void delete(JwtUser user, Long vehicleId) {
        requireVehicle(vehicleId);
        VehicleReview review = reviewRepository.findByVehicleIdAndUserId(vehicleId, user.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Aucun avis à supprimer pour ce véhicule"));
        reviewRepository.delete(review);
    }

    private void requireVehicle(Long vehicleId) {
        if (vehicleId == null || !vehicleRepository.existsById(vehicleId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable");
        }
    }

    private String displayName(JwtUser user) {
        String name = user.fullName();
        if (name == null || name.isBlank()) {
            name = user.email();
        }
        return name == null || name.isBlank() ? "Client Driveo" : name.trim();
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private Double round(Double value) {
        if (value == null) {
            return 0.0;
        }
        return Math.round(value * 10.0) / 10.0;
    }
}
