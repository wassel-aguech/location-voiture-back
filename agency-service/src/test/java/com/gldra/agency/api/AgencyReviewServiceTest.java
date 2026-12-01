package com.gldra.agency.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.agency.api.dto.AgencyReviewDtos;
import com.gldra.agency.domain.Agency;
import com.gldra.agency.domain.AgencyRepository;
import com.gldra.agency.domain.AgencyReview;
import com.gldra.agency.domain.AgencyReviewRepository;
import com.gldra.agency.security.JwtUser;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class AgencyReviewServiceTest {
    @Mock
    private AgencyReviewRepository reviewRepository;

    @Mock
    private AgencyRepository agencyRepository;

    private AgencyReviewService reviewService;

    private final JwtUser client = new JwtUser(2L, "client@driveo.tn", "Sami Ben Ali", "CLIENT");

    @BeforeEach
    void setUp() {
        reviewService = new AgencyReviewService(reviewRepository, agencyRepository);
    }

    @Test
    void listRejectsUnknownAgency() {
        when(agencyRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.list(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void createRejectsDuplicateReview() {
        when(agencyRepository.existsById(1L)).thenReturn(true);
        when(reviewRepository.findByAgencyIdAndUserId(1L, 2L))
                .thenReturn(Optional.of(review(1L, 2L)));

        assertThatThrownBy(() -> reviewService.create(client, 1L,
                new AgencyReviewDtos.ReviewRequest(5, "Excellent")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(reviewRepository, never()).save(any(AgencyReview.class));
    }

    @Test
    void createStoresClientNameAndComment() {
        when(agencyRepository.existsById(1L)).thenReturn(true);
        when(reviewRepository.findByAgencyIdAndUserId(1L, 2L)).thenReturn(Optional.empty());
        when(reviewRepository.save(any(AgencyReview.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        reviewService.create(client, 1L,
                new AgencyReviewDtos.ReviewRequest(4, "  Accueil très chaleureux  "));

        ArgumentCaptor<AgencyReview> captor = ArgumentCaptor.forClass(AgencyReview.class);
        verify(reviewRepository).save(captor.capture());
        assertThat(captor.getValue().getAgencyId()).isEqualTo(1L);
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getUserName()).isEqualTo("Sami Ben Ali");
        assertThat(captor.getValue().getRating()).isEqualTo(4);
        assertThat(captor.getValue().getComment()).isEqualTo("Accueil très chaleureux");
    }

    @Test
    void updateRejectsMissingReview() {
        when(agencyRepository.existsById(1L)).thenReturn(true);
        when(reviewRepository.findByAgencyIdAndUserId(1L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.update(client, 1L,
                new AgencyReviewDtos.ReviewRequest(3, null)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void summaryRoundsAverage() {
        when(agencyRepository.existsById(1L)).thenReturn(true);
        when(reviewRepository.findAverageRating(1L)).thenReturn(4.266);
        when(reviewRepository.countByAgencyId(1L)).thenReturn(3L);

        AgencyReviewDtos.ReviewSummary summary = reviewService.summary(1L);

        assertThat(summary.averageRating()).isEqualTo(4.3);
        assertThat(summary.reviewCount()).isEqualTo(3);
    }

    @Test
    void adminListEnrichesAgencyNames() {
        AgencyReview review = review(1L, 2L);
        Agency agency = new Agency();
        ReflectionTestUtils.setField(agency, "id", 1L);
        agency.setName("Horizon Cars");
        when(reviewRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(review));
        when(agencyRepository.findAllById(List.of(1L))).thenReturn(List.of(agency));

        List<AgencyReviewDtos.AdminReviewResponse> reviews = reviewService.adminList();

        assertThat(reviews).hasSize(1);
        assertThat(reviews.get(0).agencyName()).isEqualTo("Horizon Cars");
        assertThat(reviews.get(0).userName()).isEqualTo("Sami Ben Ali");
    }

    @Test
    void adminDeleteRejectsUnknownReview() {
        when(reviewRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.adminDelete(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void adminDeleteRemovesReview() {
        AgencyReview review = review(1L, 2L);
        when(reviewRepository.findById(8L)).thenReturn(Optional.of(review));

        reviewService.adminDelete(8L);

        verify(reviewRepository).delete(review);
    }

    private AgencyReview review(Long agencyId, Long userId) {
        AgencyReview review = new AgencyReview();
        review.setAgencyId(agencyId);
        review.setUserId(userId);
        review.setUserName("Sami Ben Ali");
        review.setRating(5);
        return review;
    }
}
