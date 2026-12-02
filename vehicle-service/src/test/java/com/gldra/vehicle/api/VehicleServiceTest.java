package com.gldra.vehicle.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.vehicle.api.dto.AgencyRef;
import com.gldra.vehicle.api.dto.BusyRangeResponse;
import com.gldra.vehicle.api.dto.VehicleAvailabilityResponse;
import com.gldra.vehicle.api.dto.VehicleBlockRequest;
import com.gldra.vehicle.api.dto.VehicleBlockResponse;
import com.gldra.vehicle.api.dto.VehicleResponse;
import com.gldra.vehicle.client.AgencyLookupClient;
import com.gldra.vehicle.client.ReservationLookupClient;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleBlock;
import com.gldra.vehicle.domain.VehicleBlockRepository;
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
    private VehicleBlockRepository blockRepository;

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
                blockRepository, agencyLookupClient, reservationLookupClient);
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
    void searchExcludesVehiclesBlockedOnThePeriod() {
        when(vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE))
                .thenReturn(List.of(vehicle(1L), vehicle(2L)));
        when(reservationLookupClient.unavailableVehicleIds(startDate, endDate))
                .thenReturn(List.of());
        when(blockRepository.findBlockedVehicleIds(startDate, endDate))
                .thenReturn(List.of(2L));

        List<VehicleResponse> result = vehicleService.search(null, null, null, null, null,
                null, null, startDate, endDate);

        assertThat(result).extracting(VehicleResponse::id).containsExactly(1L);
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
    void availabilityMergesBlocksWithReservations() {
        LocalDate reservationStart = LocalDate.of(2026, 12, 10);
        LocalDate reservationEnd = LocalDate.of(2026, 12, 12);
        LocalDate blockStart = LocalDate.of(2026, 12, 12);
        LocalDate blockEnd = LocalDate.of(2026, 12, 15);

        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle(1L)));
        when(reservationLookupClient.busyRanges(1L, startDate, endDate))
                .thenReturn(List.of(new BusyRangeResponse(reservationStart, reservationEnd)));
        when(blockRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThanOrderByStartDateAsc(
                1L, endDate, startDate))
                .thenReturn(List.of(block(1L, blockStart, blockEnd)));

        VehicleAvailabilityResponse result = vehicleService.availability(1L, startDate, endDate);

        assertThat(result.busyRanges())
                .containsExactly(new BusyRangeResponse(reservationStart, endDate));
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

    @Test
    void createBlockRejectsInvalidRange() {
        mockOwnedVehicle();

        assertThatThrownBy(() -> vehicleService.createBlock(2L, 1L,
                new VehicleBlockRequest(endDate, startDate, null)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));

        verify(blockRepository, never()).save(any());
    }

    @Test
    void createBlockRejectsPastStartDate() {
        mockOwnedVehicle();
        LocalDate past = LocalDate.now().minusDays(1);

        assertThatThrownBy(() -> vehicleService.createBlock(2L, 1L,
                new VehicleBlockRequest(past, past.plusDays(2), null)))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void createBlockRejectsOverlap() {
        mockOwnedVehicle();
        LocalDate blockStart = LocalDate.now().plusDays(5);
        LocalDate blockEnd = blockStart.plusDays(3);
        when(blockRepository.existsByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                1L, blockEnd, blockStart)).thenReturn(true);

        assertThatThrownBy(() -> vehicleService.createBlock(2L, 1L,
                new VehicleBlockRequest(blockStart, blockEnd, "Révision")))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.CONFLICT));

        verify(blockRepository, never()).save(any());
    }

    @Test
    void createBlockSavesForOwnedVehicle() {
        mockOwnedVehicle();
        LocalDate blockStart = LocalDate.now().plusDays(5);
        LocalDate blockEnd = blockStart.plusDays(3);
        when(blockRepository.existsByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                1L, blockEnd, blockStart)).thenReturn(false);
        when(blockRepository.save(any(VehicleBlock.class))).thenAnswer(invocation -> {
            VehicleBlock saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 9L);
            return saved;
        });

        VehicleBlockResponse result = vehicleService.createBlock(2L, 1L,
                new VehicleBlockRequest(blockStart, blockEnd, "  Révision  "));

        assertThat(result.id()).isEqualTo(9L);
        assertThat(result.vehicleId()).isEqualTo(1L);
        assertThat(result.startDate()).isEqualTo(blockStart);
        assertThat(result.endDate()).isEqualTo(blockEnd);
        assertThat(result.reason()).isEqualTo("Révision");
    }

    @Test
    void deleteBlockRejectsBlockFromAnotherVehicle() {
        mockOwnedVehicle();
        when(blockRepository.findById(9L))
                .thenReturn(Optional.of(block(2L, startDate, endDate)));

        assertThatThrownBy(() -> vehicleService.deleteBlock(2L, 1L, 9L))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.NOT_FOUND));

        verify(blockRepository, never()).delete(any());
    }

    @Test
    void deleteBlockRemovesOwnedBlock() {
        mockOwnedVehicle();
        VehicleBlock block = block(1L, startDate, endDate);
        ReflectionTestUtils.setField(block, "id", 9L);
        when(blockRepository.findById(9L)).thenReturn(Optional.of(block));

        vehicleService.deleteBlock(2L, 1L, 9L);

        verify(blockRepository).delete(block);
    }

    @Test
    void deleteVehicleRemovesReviewsAndBlocks() {
        mockOwnedVehicle();

        vehicleService.delete(2L, 1L);

        verify(reviewRepository).deleteByVehicleId(1L);
        verify(blockRepository).deleteByVehicleId(1L);
        verify(vehicleRepository).delete(any(Vehicle.class));
    }

    private void mockOwnedVehicle() {
        when(agencyLookupClient.findOwner(2L))
                .thenReturn(new AgencyRef(1L, 2L, "Driveo Test", "Tunis", "ACTIVE"));
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(vehicle(1L)));
    }

    private VehicleBlock block(Long vehicleId, LocalDate start, LocalDate end) {
        VehicleBlock block = new VehicleBlock();
        block.setVehicleId(vehicleId);
        block.setAgencyId(1L);
        block.setStartDate(start);
        block.setEndDate(end);
        block.setReason("Révision");
        return block;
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
