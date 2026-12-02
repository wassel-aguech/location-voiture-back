package com.gldra.reservation.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.reservation.api.dto.BusyRangeResponse;
import com.gldra.reservation.client.AgencyLookupClient;
import com.gldra.reservation.client.NotificationClient;
import com.gldra.reservation.client.VehicleLookupClient;
import com.gldra.reservation.domain.Reservation;
import com.gldra.reservation.domain.ReservationRepository;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {
    @Mock
    private ReservationRepository reservationRepository;

    @Mock
    private VehicleLookupClient vehicleLookupClient;

    @Mock
    private AgencyLookupClient agencyLookupClient;

    @Mock
    private NotificationClient notificationClient;

    private ReservationService reservationService;

    private final LocalDate startDate = LocalDate.of(2026, 12, 10);
    private final LocalDate endDate = LocalDate.of(2026, 12, 14);

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(reservationRepository, vehicleLookupClient,
                agencyLookupClient, notificationClient);
    }

    @Test
    void unavailableVehicleIdsRejectsMissingDates() {
        assertThatThrownBy(() -> reservationService.unavailableVehicleIds(null, endDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void unavailableVehicleIdsRejectsInvalidRange() {
        assertThatThrownBy(() -> reservationService.unavailableVehicleIds(endDate, startDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void unavailableVehicleIdsReturnsBlockingReservations() {
        when(reservationRepository.findUnavailableVehicleIds(
                eq(startDate), eq(endDate), anyCollection()))
                .thenReturn(List.of(3L, 7L));

        List<Long> result = reservationService.unavailableVehicleIds(startDate, endDate);

        assertThat(result).containsExactly(3L, 7L);
        verify(reservationRepository).findUnavailableVehicleIds(
                eq(startDate), eq(endDate), anyCollection());
    }

    @Test
    void busyRangesRejectsMissingDates() {
        assertThatThrownBy(() -> reservationService.busyRanges(3L, null, endDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void busyRangesRejectsWindowLongerThanOneYear() {
        assertThatThrownBy(() -> reservationService.busyRanges(3L,
                LocalDate.of(2026, 1, 1), LocalDate.of(2027, 1, 3)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void busyRangesClampsReservationsToTheRequestedWindow() {
        Reservation reservation = new Reservation();
        reservation.setStartDate(LocalDate.of(2026, 12, 5));
        reservation.setEndDate(LocalDate.of(2026, 12, 20));

        when(reservationRepository.findOverlappingForVehicle(
                eq(3L), eq(startDate), eq(endDate), anyCollection()))
                .thenReturn(List.of(reservation));

        List<BusyRangeResponse> result = reservationService.busyRanges(3L, startDate, endDate);

        assertThat(result).containsExactly(new BusyRangeResponse(startDate, endDate));
    }
}
