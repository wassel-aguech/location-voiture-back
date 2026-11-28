package com.gldra.vehicle.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.vehicle.api.dto.VehicleReviewDtos;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleRepository;
import com.gldra.vehicle.domain.VehicleReview;
import com.gldra.vehicle.domain.VehicleReviewRepository;
import com.gldra.vehicle.security.JwtUser;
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
class VehicleReviewServiceTest {
    @Mock
    private VehicleReviewRepository reviewRepository;

    @Mock
    private VehicleRepository vehicleRepository;

    private VehicleReviewService reviewService;

    private final JwtUser client = new JwtUser(2L, "client@driveo.tn", "Sami Ben Ali", "CLIENT");

    @BeforeEach
    void setUp() {
        reviewService = new VehicleReviewService(reviewRepository, vehicleRepository);
    }

    @Test
    void listRejectsUnknownVehicle() {
        when(vehicleRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> reviewService.list(99L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void createRejectsDuplicateReview() {
        when(vehicleRepository.existsById(5L)).thenReturn(true);
        when(reviewRepository.findByVehicleIdAndUserId(5L, 2L))
                .thenReturn(Optional.of(review(5L, 2L)));

        assertThatThrownBy(() -> reviewService.create(client, 5L,
                new VehicleReviewDtos.ReviewRequest(5, "Excellent")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(reviewRepository, never()).save(any(VehicleReview.class));
    }

    @Test
    void createStoresClientNameAndComment() {
        when(vehicleRepository.existsById(5L)).thenReturn(true);
        when(reviewRepository.findByVehicleIdAndUserId(5L, 2L)).thenReturn(Optional.empty());
        when(reviewRepository.save(any(VehicleReview.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        reviewService.create(client, 5L,
                new VehicleReviewDtos.ReviewRequest(4, "  Très bon véhicule  "));

        ArgumentCaptor<VehicleReview> captor = ArgumentCaptor.forClass(VehicleReview.class);
        verify(reviewRepository).save(captor.capture());
        assertThat(captor.getValue().getVehicleId()).isEqualTo(5L);
        assertThat(captor.getValue().getUserId()).isEqualTo(2L);
        assertThat(captor.getValue().getUserName()).isEqualTo("Sami Ben Ali");
        assertThat(captor.getValue().getRating()).isEqualTo(4);
        assertThat(captor.getValue().getComment()).isEqualTo("Très bon véhicule");
    }

    @Test
    void updateRejectsMissingReview() {
        when(vehicleRepository.existsById(5L)).thenReturn(true);
        when(reviewRepository.findByVehicleIdAndUserId(5L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.update(client, 5L,
                new VehicleReviewDtos.ReviewRequest(3, null)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void summaryRoundsAverage() {
        when(vehicleRepository.existsById(5L)).thenReturn(true);
        when(reviewRepository.findAverageRating(5L)).thenReturn(4.266);
        when(reviewRepository.countByVehicleId(5L)).thenReturn(3L);

        VehicleReviewDtos.ReviewSummary summary = reviewService.summary(5L);

        assertThat(summary.averageRating()).isEqualTo(4.3);
        assertThat(summary.reviewCount()).isEqualTo(3);
    }

    @Test
    void adminListEnrichesVehicleLabels() {
        VehicleReview review = review(5L, 2L);
        Vehicle vehicle = new Vehicle();
        ReflectionTestUtils.setField(vehicle, "id", 5L);
        vehicle.setBrand("Tesla");
        vehicle.setModel("Model 3");
        when(reviewRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(review));
        when(vehicleRepository.findAllById(List.of(5L))).thenReturn(List.of(vehicle));

        List<VehicleReviewDtos.AdminReviewResponse> reviews = reviewService.adminList();

        assertThat(reviews).hasSize(1);
        assertThat(reviews.get(0).vehicleLabel()).isEqualTo("Tesla Model 3");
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
        VehicleReview review = review(5L, 2L);
        when(reviewRepository.findById(8L)).thenReturn(Optional.of(review));

        reviewService.adminDelete(8L);

        verify(reviewRepository).delete(review);
    }

    private VehicleReview review(Long vehicleId, Long userId) {
        VehicleReview review = new VehicleReview();
        review.setVehicleId(vehicleId);
        review.setUserId(userId);
        review.setUserName("Sami Ben Ali");
        review.setRating(5);
        return review;
    }
}
