package com.gldra.vehicle.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.vehicle.api.dto.BusyRangeResponse;
import com.gldra.vehicle.api.dto.VehicleAvailabilityResponse;
import com.gldra.vehicle.api.dto.VehicleResponse;
import com.gldra.vehicle.client.AgencyLookupClient;
import com.gldra.vehicle.client.ReservationLookupClient;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleRepository;
import com.gldra.vehicle.domain.VehicleReviewRepository;
import com.gldra.vehicle.domain.VehicleStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {
    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private VehicleReviewRepository reviewRepository;

    @Mock
    private AgencyLookupClient agencyLookupClient;

    @Mock
    private ReservationLookupClient reservationLookupClient;

    private VehicleService vehicleService;

    private final LocalDate startDate = LocalDate.of(2026, 12, 10);
    private final LocalDate endDate = LocalDate.of(2026, 12, 14);

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleService(vehicleRepository, reviewRepository,
                agencyLookupClient, reservationLookupClient);
    }

    @Test
    void searchRejectsPartialDateRange() {
        assertThatThrownBy(() -> vehicleService.search(null, null, null, null, null,
                null, null, startDate, null))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(vehicleRepository, never()).findByStatusOrderByCreatedAtDesc(any());
    }

    @Test
    void searchRejectsInvalidDateRange() {
        assertThatThrownBy(() -> vehicleService.search(null, null, null, null, null,
                null, null, endDate, startDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void searchExcludesVehiclesReservedOnThePeriod() {
        when(vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE))
                .thenReturn(List.of(vehicle(1L), vehicle(2L)));
        when(reservationLookupClient.unavailableVehicleIds(startDate, endDate))
                .thenReturn(List.of(1L));

        List<VehicleResponse> result = vehicleService.search(null, null, null, null, null,
                null, null, startDate, endDate);

        assertThat(result).extracting(VehicleResponse::id).containsExactly(2L);
    }

    @Test
    void searchKeepsAllVehiclesWhenAvailabilityLookupFails() {
        when(vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE))
                .thenReturn(List.of(vehicle(1L), vehicle(2L)));
        when(reservationLookupClient.unavailableVehicleIds(startDate, endDate))
                .thenThrow(new IllegalStateException("reservation-service indisponible"));

        List<VehicleResponse> result = vehicleService.search(null, null, null, null, null,
                null, null, startDate, endDate);

        assertThat(result).extracting(VehicleResponse::id).containsExactly(1L, 2L);
    }

    @Test
    void searchWithoutDatesSkipsAvailabilityLookup() {
        when(vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE))
                .thenReturn(List.of(vehicle(1L)));

        List<VehicleResponse> result = vehicleService.search(null, null, null, null, null,
                null, null, null, null);

        assertThat(result).extracting(VehicleResponse::id).containsExactly(1L);
        verify(reservationLookupClient, never()).unavailableVehicleIds(any(), any());
    }

    @Test
    void availabilityReturnsBusyRangesForTheVehicle() {
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle(1L)));
        when(reservationLookupClient.busyRanges(1L, startDate, endDate))
                .thenReturn(List.of(new BusyRangeResponse(startDate, endDate)));

        VehicleAvailabilityResponse result = vehicleService.availability(1L, startDate, endDate);

        assertThat(result.vehicleId()).isEqualTo(1L);
        assertThat(result.busyRanges()).containsExactly(new BusyRangeResponse(startDate, endDate));
    }

    @Test
    void availabilityRejectsInvalidRange() {
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle(1L)));

        assertThatThrownBy(() -> vehicleService.availability(1L, endDate, startDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(reservationLookupClient, never()).busyRanges(any(), any(), any());
    }

    @Test
    void availabilityFailsWhenReservationLookupFails() {
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle(1L)));
        when(reservationLookupClient.busyRanges(1L, startDate, endDate))
                .thenThrow(new IllegalStateException("reservation-service indisponible"));

        assertThatThrownBy(() -> vehicleService.availability(1L, startDate, endDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void availabilityRejectsUnknownVehicle() {
        when(vehicleRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> vehicleService.availability(99L, startDate, endDate))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));
    }

    private Vehicle vehicle(Long id) {
        Vehicle vehicle = new Vehicle();
        ReflectionTestUtils.setField(vehicle, "id", id);
        vehicle.setAgencyId(1L);
        vehicle.setAgencyName("Driveo Test");
        vehicle.setAgencyCity("Tunis");
        vehicle.setBrand("Renault");
        vehicle.setModel("Clio");
        vehicle.setProductionYear(2024);
        vehicle.setCity("Tunis");
        vehicle.setStatus(VehicleStatus.AVAILABLE);
        return vehicle;
    }
}
