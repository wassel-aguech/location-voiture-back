package com.gldra.reservation.api;

import com.gldra.reservation.client.NotificationClient;
import com.gldra.reservation.client.VehicleStatusClient;
import com.gldra.reservation.domain.Reservation;
import com.gldra.reservation.domain.ReservationRepository;
import com.gldra.reservation.domain.ReservationStatus;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReservationLifecycleScheduler {
    private static final Logger log = LoggerFactory.getLogger(ReservationLifecycleScheduler.class);
    private static final ZoneId TUNIS_TIME_ZONE = ZoneId.of("Africa/Tunis");

    private final ReservationRepository reservationRepository;
    private final VehicleStatusClient vehicleStatusClient;
    private final NotificationClient notificationClient;

    public ReservationLifecycleScheduler(ReservationRepository reservationRepository,
                                         VehicleStatusClient vehicleStatusClient,
                                         NotificationClient notificationClient) {
        this.reservationRepository = reservationRepository;
        this.vehicleStatusClient = vehicleStatusClient;
        this.notificationClient = notificationClient;
    }

    @Scheduled(fixedDelayString = "${app.reservations.lifecycle-check-ms:60000}",
            initialDelayString = "${app.reservations.lifecycle-initial-delay-ms:10000}")
    public synchronized void synchronizeReservationLifecycle() {
        LocalDate today = LocalDate.now(TUNIS_TIME_ZONE);
        Set<Long> changedVehicleIds = new LinkedHashSet<>();

        List<Reservation> startingToday = reservationRepository
                .findByStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
                        ReservationStatus.CONFIRMED, today, today);
        for (Reservation reservation : startingToday) {
            if (!updateVehicleStatus(reservation.getVehicleId(), "RENTED")) {
                continue;
            }
            reservation.setStatus(ReservationStatus.ONGOING);
            reservationRepository.save(reservation);
            changedVehicleIds.add(reservation.getVehicleId());
            notifyClient(reservation, "SYSTEM", "Location commencée",
                    "La location de " + reservation.getVehicleLabel()
                            + " a commencé à la date prévue.");
        }

        List<Reservation> expiredConfirmed = reservationRepository
                .findByStatusAndEndDateLessThanEqual(ReservationStatus.CONFIRMED, today);
        List<Reservation> expiredOngoing = reservationRepository
                .findByStatusAndEndDateLessThanEqual(ReservationStatus.ONGOING, today);
        List<Reservation> endingToday = new ArrayList<>(expiredConfirmed);
        endingToday.addAll(expiredOngoing);

        for (Reservation reservation : endingToday) {
            boolean anotherRentalIsActive = reservationRepository
                    .existsByVehicleIdAndStatusAndStartDateLessThanEqualAndEndDateGreaterThan(
                            reservation.getVehicleId(), ReservationStatus.ONGOING, today, today);
            String targetVehicleStatus = anotherRentalIsActive ? "RENTED" : "AVAILABLE";
            if (!updateVehicleStatus(reservation.getVehicleId(), targetVehicleStatus)) {
                continue;
            }
            reservation.setStatus(ReservationStatus.COMPLETED);
            reservationRepository.save(reservation);
            changedVehicleIds.add(reservation.getVehicleId());
            notifyClient(reservation, "RESERVATION_COMPLETED", "Location terminée",
                    "La location de " + reservation.getVehicleLabel()
                            + " est terminée. Merci d'avoir choisi Driveo.");
        }

        if (!changedVehicleIds.isEmpty()) {
            log.info("Cycle de location synchronisé pour {} véhicule(s)", changedVehicleIds.size());
        }
    }

    private boolean updateVehicleStatus(Long vehicleId, String status) {
        try {
            vehicleStatusClient.updateStatus(vehicleId, status);
            return true;
        } catch (Exception exception) {
            log.warn("Impossible de passer le véhicule {} au statut {} : {}",
                    vehicleId, status, exception.getMessage());
            return false;
        }
    }

    private void notifyClient(Reservation reservation, String type, String title, String message) {
        if (reservation.getClientUserId() == null) {
            return;
        }
        try {
            notificationClient.notifyUser(reservation.getClientUserId(), "CLIENT", type,
                    title, message, "/client");
        } catch (Exception exception) {
            log.warn("Impossible d'envoyer la notification de réservation {} : {}",
                    reservation.getReference(), exception.getMessage());
        }
    }
}
