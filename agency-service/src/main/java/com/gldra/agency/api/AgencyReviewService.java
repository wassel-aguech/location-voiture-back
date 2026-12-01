package com.gldra.agency.api;

import com.gldra.agency.api.dto.AgencyReviewDtos;
import com.gldra.agency.domain.Agency;
import com.gldra.agency.domain.AgencyRepository;
import com.gldra.agency.domain.AgencyReview;
import com.gldra.agency.domain.AgencyReviewRepository;
import com.gldra.agency.security.JwtUser;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgencyReviewService {
    private final AgencyReviewRepository reviewRepository;
    private final AgencyRepository agencyRepository;

    public AgencyReviewService(AgencyReviewRepository reviewRepository,
                               AgencyRepository agencyRepository) {
        this.reviewRepository = reviewRepository;
        this.agencyRepository = agencyRepository;
    }

    @Transactional(readOnly = true)
    public List<AgencyReviewDtos.ReviewResponse> list(Long agencyId) {
        requireAgency(agencyId);
        return reviewRepository.findByAgencyIdOrderByCreatedAtDesc(agencyId).stream()
                .map(AgencyReviewDtos.ReviewResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AgencyReviewDtos.ReviewSummary summary(Long agencyId) {
        requireAgency(agencyId);
        Double average = reviewRepository.findAverageRating(agencyId);
        long count = reviewRepository.countByAgencyId(agencyId);
        return new AgencyReviewDtos.ReviewSummary(round(average), count);
    }

    @Transactional(readOnly = true)
    public List<AgencyReviewDtos.RatingResponse> ratings() {
        return reviewRepository.findAllRatings().stream()
                .map(AgencyReviewDtos.RatingResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AgencyReviewDtos.AdminReviewResponse> adminList() {
        List<AgencyReview> reviews = reviewRepository.findAllByOrderByCreatedAtDesc();
        List<Long> agencyIds = reviews.stream()
                .map(AgencyReview::getAgencyId)
                .distinct()
                .toList();
        Map<Long, String> names = agencyRepository.findAllById(agencyIds).stream()
                .collect(Collectors.toMap(Agency::getId, Agency::getName));
        return reviews.stream()
                .map(review -> AgencyReviewDtos.AdminReviewResponse.from(
                        review,
                        names.getOrDefault(review.getAgencyId(),
                                "Agence #" + review.getAgencyId())))
                .toList();
    }

    @Transactional
    public void adminDelete(Long reviewId) {
        AgencyReview review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Avis introuvable"));
        reviewRepository.delete(review);
    }

    @Transactional
    public AgencyReviewDtos.ReviewResponse create(JwtUser user, Long agencyId,
                                                  AgencyReviewDtos.ReviewRequest request) {
        requireAgency(agencyId);
        if (reviewRepository.findByAgencyIdAndUserId(agencyId, user.userId()).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Vous avez déjà publié un avis sur cette agence");
        }

        AgencyReview review = new AgencyReview();
        review.setAgencyId(agencyId);
        review.setUserId(user.userId());
        review.setUserName(displayName(user));
        review.setRating(request.rating());
        review.setComment(trimToNull(request.comment()));
        return AgencyReviewDtos.ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional
    public AgencyReviewDtos.ReviewResponse update(JwtUser user, Long agencyId,
                                                  AgencyReviewDtos.ReviewRequest request) {
        requireAgency(agencyId);
        AgencyReview review = reviewRepository.findByAgencyIdAndUserId(agencyId, user.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Aucun avis à modifier pour cette agence"));
        review.setUserName(displayName(user));
        review.setRating(request.rating());
        review.setComment(trimToNull(request.comment()));
        return AgencyReviewDtos.ReviewResponse.from(reviewRepository.save(review));
    }

    @Transactional
    public void delete(JwtUser user, Long agencyId) {
        requireAgency(agencyId);
        AgencyReview review = reviewRepository.findByAgencyIdAndUserId(agencyId, user.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Aucun avis à supprimer pour cette agence"));
        reviewRepository.delete(review);
    }

    private void requireAgency(Long agencyId) {
        if (agencyId == null || !agencyRepository.existsById(agencyId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Agence introuvable");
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
