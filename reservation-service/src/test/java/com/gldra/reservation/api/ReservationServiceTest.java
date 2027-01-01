package com.gldra.reservation.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gldra.reservation.api.dto.AgencyRef;
import com.gldra.reservation.api.dto.BusyRangeResponse;
import com.gldra.reservation.api.dto.CreateReservationRequest;
import com.gldra.reservation.api.dto.ReservationResponse;
import com.gldra.reservation.api.dto.VehicleSnapshot;
import com.gldra.reservation.client.AgencyLookupClient;
import com.gldra.reservation.client.NotificationClient;
import com.gldra.reservation.client.VehicleLookupClient;
import com.gldra.reservation.client.VehicleStatusClient;
import com.gldra.reservation.domain.Reservation;
import com.gldra.reservation.domain.ReservationRepository;
import com.gldra.reservation.domain.ReservationStatus;
import com.gldra.reservation.security.JwtUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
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

    @Mock
    private VehicleStatusClient vehicleStatusClient;

    private ReservationService reservationService;

    private final LocalDate startDate = LocalDate.of(2026, 12, 10);
    private final LocalDate endDate = LocalDate.of(2026, 12, 14);

    @BeforeEach
    void setUp() {
        reservationService = new ReservationService(reservationRepository, vehicleLookupClient,
                agencyLookupClient, notificationClient, vehicleStatusClient);
    }

    @Test
    void adminCannotUpdateReservationStatus() {
        JwtUser admin = new JwtUser(1L, "admin@driveo.tn", "Admin", "ADMIN");

        assertThatThrownBy(() -> reservationService.updateStatus(admin, 42L, ReservationStatus.CONFIRMED))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void agencyCancellationRequiresAReason() {
        JwtUser agency = new JwtUser(3L, "agence@driveo.tn", "Agence", "AGENCY");

        assertThatThrownBy(() -> reservationService.cancelByAgency(agency, 7L, "  "))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(exception -> assertThat(((ResponseStatusException) exception).getStatusCode())
                        .isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void agencyCancellationStoresReasonAndNotifiesClient() {
        JwtUser agencyUser = new JwtUser(3L, "agence@driveo.tn", "Agence", "AGENCY");
        Reservation reservation = new Reservation();
        reservation.setReference("DRV-TEST-0001");
        reservation.setClientUserId(2L);
        reservation.setClientName("Amira Demo");
        reservation.setAgencyId(1L);
        reservation.setAgencyName("Horizon Cars");
        reservation.setVehicleLabel("Peugeot 208");
        reservation.setStatus(ReservationStatus.PENDING);
        when(reservationRepository.findById(7L)).thenReturn(Optional.of(reservation));
        when(agencyLookupClient.findOwner(3L))
                .thenReturn(new AgencyRef(1L, 3L, "Horizon Cars", "Tunis", "ACTIVE"));
        when(reservationRepository.save(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservationResponse result = reservationService.cancelByAgency(
                agencyUser, 7L, "Véhicule indisponible pour ces dates");

        assertThat(result.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(result.cancellationReason()).isEqualTo("Véhicule indisponible pour ces dates");
        verify(notificationClient).notifyUser(eq(2L), eq("CLIENT"), eq("RESERVATION_CANCELLED"),
                eq("Réservation annulée"), org.mockito.ArgumentMatchers.contains("Véhicule indisponible"),
                eq("/client"));
    }

    @Test
    void createStoresDriverDetails() {
        LocalDate start = LocalDate.now().plusDays(10);
        LocalDate end = start.plusDays(4);
        when(vehicleLookupClient.find(3L)).thenReturn(new VehicleSnapshot(
                3L, 1L, "Horizon Cars", "Dacia Duster", null,
                new BigDecimal("120.00"), "Tunis", "AVAILABLE"));
        when(reservationRepository.existsOverlapping(eq(3L), eq(start), eq(end), anyCollection()))
                .thenReturn(false);
        when(agencyLookupClient.findById(1L))
                .thenReturn(new AgencyRef(1L, 3L, "Horizon Cars", "Tunis", "ACTIVE"));
        when(reservationRepository.save(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        JwtUser client = new JwtUser(2L, "client@driveo.tn", "Sami Ben Ali", "CLIENT");
        CreateReservationRequest request = new CreateReservationRequest(
                3L, "  Amine ", "  Trabelsi ", 29, "12345678",
                " +216 55 123 456 ", " Amine@Example.TN ", start, end, "Tunis", "Test");

        ReservationResponse result = reservationService.create(client, request);

        assertThat(result.clientFirstName()).isEqualTo("Amine");
        assertThat(result.clientLastName()).isEqualTo("Trabelsi");
        assertThat(result.clientName()).isEqualTo("Amine Trabelsi");
        assertThat(result.clientEmail()).isEqualTo("client@driveo.tn");
        assertThat(result.clientAge()).isEqualTo(29);
        assertThat(result.clientCin()).isEqualTo("12345678");
        assertThat(result.clientPhone()).isEqualTo("+216 55 123 456");
        assertThat(result.driverEmail()).isEqualTo("amine@example.tn");
        assertThat(result.days()).isEqualTo(4);
        assertThat(result.totalPrice()).isEqualByComparingTo("480.00");
    }

    @Test
    void agencyStartingReservationMarksVehicleAsRented() {
        JwtUser agencyUser = new JwtUser(3L, "agence@driveo.tn", "Agence", "AGENCY");
        Reservation reservation = new Reservation();
        reservation.setReference("DRV-TEST-0002");
        reservation.setClientUserId(2L);
        reservation.setClientName("Amira Demo");
        reservation.setAgencyId(1L);
        reservation.setAgencyName("Horizon Cars");
        reservation.setVehicleId(3L);
        reservation.setVehicleLabel("Peugeot 208");
        reservation.setStatus(ReservationStatus.CONFIRMED);
        when(reservationRepository.findById(7L)).thenReturn(Optional.of(reservation));
        when(agencyLookupClient.findOwner(3L))
                .thenReturn(new AgencyRef(1L, 3L, "Horizon Cars", "Tunis", "ACTIVE"));
        when(reservationRepository.save(any(Reservation.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReservationResponse result = reservationService.updateStatus(
                agencyUser, 7L, ReservationStatus.ONGOING);

        assertThat(result.status()).isEqualTo(ReservationStatus.ONGOING);
        verify(vehicleStatusClient).updateStatus(3L, "RENTED");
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
