package com.gldra.reservation.api;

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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReservationService {
    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    private static final Set<ReservationStatus> BLOCKING_STATUSES =
            EnumSet.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED, ReservationStatus.ONGOING);
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int MAX_RENTAL_DAYS = 60;
    private static final int MAX_AVAILABILITY_WINDOW_DAYS = 366;

    private final ReservationRepository reservationRepository;
    private final VehicleLookupClient vehicleLookupClient;
    private final AgencyLookupClient agencyLookupClient;
    private final NotificationClient notificationClient;
    private final VehicleStatusClient vehicleStatusClient;

    public ReservationService(ReservationRepository reservationRepository,
                              VehicleLookupClient vehicleLookupClient,
                              AgencyLookupClient agencyLookupClient,
                              NotificationClient notificationClient,
                              VehicleStatusClient vehicleStatusClient) {
        this.reservationRepository = reservationRepository;
        this.vehicleLookupClient = vehicleLookupClient;
        this.agencyLookupClient = agencyLookupClient;
        this.notificationClient = notificationClient;
        this.vehicleStatusClient = vehicleStatusClient;
    }

    @Transactional
    public ReservationResponse create(JwtUser client, CreateReservationRequest request) {
        validateDates(request.startDate(), request.endDate());
        VehicleSnapshot vehicle = lookupVehicle(request.vehicleId());

        if (!"AVAILABLE".equals(vehicle.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce véhicule n'est pas disponible à la réservation");
        }
        if (reservationRepository.existsOverlapping(vehicle.id(), request.startDate(),
                request.endDate(), BLOCKING_STATUSES)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ce véhicule est déjà réservé sur la période choisie");
        }

        int days = (int) ChronoUnit.DAYS.between(request.startDate(), request.endDate());
        BigDecimal dailyPrice = vehicle.dailyPrice();
        BigDecimal totalPrice = dailyPrice.multiply(BigDecimal.valueOf(days))
                .setScale(2, RoundingMode.HALF_UP);

        Reservation reservation = new Reservation();
        reservation.setReference(generateReference());
        reservation.setClientUserId(client.userId());
        String firstName = request.firstName().trim();
        String lastName = request.lastName().trim();
        reservation.setClientFirstName(firstName);
        reservation.setClientLastName(lastName);
        reservation.setClientName(firstName + " " + lastName);
        reservation.setClientEmail(client.email());
        reservation.setClientAge(request.age());
        reservation.setClientCin(request.cin().trim());
        reservation.setClientPhone(request.phone().trim());
        reservation.setDriverEmail(request.driverEmail().trim().toLowerCase(Locale.ROOT));
        reservation.setAgencyId(vehicle.agencyId());
        reservation.setAgencyName(vehicle.agencyName());
        reservation.setAgencyOwnerUserId(lookupAgencyOwner(vehicle.agencyId()));
        reservation.setVehicleId(vehicle.id());
        reservation.setVehicleLabel(vehicle.label());
        reservation.setVehicleImage(vehicle.imageUrl());
        reservation.setPickupCity(resolvePickupCity(request.pickupCity(), vehicle.city()));
        reservation.setStartDate(request.startDate());
        reservation.setEndDate(request.endDate());
        reservation.setDays(days);
        reservation.setDailyPrice(dailyPrice);
        reservation.setTotalPrice(totalPrice);
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setNotes(trimToNull(request.notes()));

        Reservation saved = reservationRepository.save(reservation);
        notifyUser(saved.getAgencyOwnerUserId(), "AGENCY", "RESERVATION_CREATED",
                "Nouvelle réservation",
                saved.getClientName() + " souhaite réserver " + saved.getVehicleLabel()
                        + " du " + DATE_FORMAT.format(saved.getStartDate())
                        + " au " + DATE_FORMAT.format(saved.getEndDate())
                        + " (référence " + saved.getReference() + ").",
                "/agence");
        return ReservationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listMine(Long clientUserId) {
        return reservationRepository.findByClientUserIdOrderByCreatedAtDesc(clientUserId).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listAgency(Long ownerUserId) {
        AgencyRef agency = requireAgency(ownerUserId);
        return reservationRepository.findByAgencyIdOrderByCreatedAtDesc(agency.id()).stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> listAll() {
        return reservationRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Long> unavailableVehicleIds(LocalDate startDate, LocalDate endDate) {
        validateRange(startDate, endDate);
        return reservationRepository.findUnavailableVehicleIds(startDate, endDate, BLOCKING_STATUSES);
    }

    @Transactional(readOnly = true)
    public List<BusyRangeResponse> busyRanges(Long vehicleId, LocalDate from, LocalDate to) {
        if (vehicleId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le véhicule est obligatoire");
        }
        validateRange(from, to);
        if (ChronoUnit.DAYS.between(from, to) > MAX_AVAILABILITY_WINDOW_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La période maximale est de " + MAX_AVAILABILITY_WINDOW_DAYS + " jours");
        }
        return reservationRepository.findOverlappingForVehicle(vehicleId, from, to, BLOCKING_STATUSES)
                .stream()
                .map(reservation -> new BusyRangeResponse(
                        later(reservation.getStartDate(), from),
                        earlier(reservation.getEndDate(), to)))
                .toList();
    }

    @Transactional(readOnly = true)
    public ReservationResponse get(JwtUser user, Long id) {
        Reservation reservation = findReservation(id);
        checkReadAccess(user, reservation);
        return ReservationResponse.from(reservation);
    }

    @Transactional
    public ReservationResponse updateStatus(JwtUser user, Long id, ReservationStatus target) {
        if (!"AGENCY".equals(user.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Seule l'agence concernée peut traiter cette réservation");
        }
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le statut est obligatoire");
        }

        Reservation reservation = findReservation(id);
        AgencyRef agency = requireAgency(user.userId());
        if (!reservation.getAgencyId().equals(agency.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette réservation n'appartient pas à votre agence");
        }
        if (reservation.getStatus() == target) {
            return ReservationResponse.from(reservation);
        }
        if (!isAgencyTransitionAllowed(reservation.getStatus(), target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Transition de statut non autorisée");
        }
        if (target == ReservationStatus.ONGOING) {
            updateVehicleStatusOrFail(reservation.getVehicleId(), "RENTED");
        } else if (target == ReservationStatus.COMPLETED) {
            updateVehicleStatusOrFail(reservation.getVehicleId(), "AVAILABLE");
        }

        reservation.setStatus(target);
        Reservation saved = reservationRepository.save(reservation);
        notifyClientStatus(saved, target);
        return ReservationResponse.from(saved);
    }

    @Transactional
    public ReservationResponse cancelByAgency(JwtUser user, Long id, String reason) {
        if (!"AGENCY".equals(user.role())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Seule l'agence concernée peut annuler cette réservation");
        }
        String cancellationReason = trimToNull(reason);
        if (cancellationReason == null || cancellationReason.length() < 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Le motif d'annulation doit contenir au moins 5 caractères");
        }

        Reservation reservation = findReservation(id);
        AgencyRef agency = requireAgency(user.userId());
        if (!reservation.getAgencyId().equals(agency.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette réservation n'appartient pas à votre agence");
        }
        if (reservation.getStatus() != ReservationStatus.PENDING
                && reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette réservation ne peut plus être annulée par l'agence");
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancellationReason(cancellationReason);
        Reservation saved = reservationRepository.save(reservation);
        notifyClientStatus(saved, ReservationStatus.CANCELLED);
        return ReservationResponse.from(saved);
    }

    @Transactional
    public ReservationResponse cancel(JwtUser client, Long id) {
        Reservation reservation = findReservation(id);
        if (!reservation.getClientUserId().equals(client.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette réservation ne vous appartient pas");
        }
        if (reservation.getStatus() != ReservationStatus.PENDING
                && reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette réservation ne peut plus être annulée");
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);
        notifyUser(saved.getAgencyOwnerUserId(), "AGENCY", "RESERVATION_CANCELLED",
                "Réservation annulée",
                saved.getClientName() + " a annulé sa réservation " + saved.getReference()
                        + " pour " + saved.getVehicleLabel() + ".",
                "/agence");
        return ReservationResponse.from(saved);
    }

    private void updateVehicleStatusOrFail(Long vehicleId, String status) {
        try {
            vehicleStatusClient.updateStatus(vehicleId, status);
        } catch (RestClientResponseException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Le service des véhicules est momentanément indisponible");
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service des véhicules est momentanément indisponible");
        }
    }

    private void notifyClientStatus(Reservation reservation, ReservationStatus status) {
        String type;
        String title;
        String message;
        switch (status) {
            case CONFIRMED -> {
                type = "RESERVATION_CONFIRMED";
                title = "Réservation confirmée";
                message = "Votre réservation " + reservation.getReference() + " pour "
                        + reservation.getVehicleLabel() + " est confirmée par "
                        + reservation.getAgencyName() + ".";
            }
            case REJECTED -> {
                type = "RESERVATION_REJECTED";
                title = "Réservation refusée";
                message = "Votre réservation " + reservation.getReference() + " a été refusée par "
                        + reservation.getAgencyName() + ".";
            }
            case ONGOING -> {
                type = "SYSTEM";
                title = "Location en cours";
                message = "Votre location de " + reservation.getVehicleLabel() + " a débuté.";
            }
            case COMPLETED -> {
                type = "RESERVATION_COMPLETED";
                title = "Location terminée";
                message = "Merci d'avoir loué " + reservation.getVehicleLabel()
                        + ". Nous espérons vous revoir bientôt.";
            }
            case CANCELLED -> {
                type = "RESERVATION_CANCELLED";
                title = "Réservation annulée";
                message = "Votre réservation " + reservation.getReference() + " pour "
                        + reservation.getVehicleLabel() + " a été annulée par "
                        + reservation.getAgencyName() + ". Motif : "
                        + (reservation.getCancellationReason() == null
                                ? "annulation effectuée par l'agence."
                                : reservation.getCancellationReason());
            }
            default -> {
                return;
            }
        }
        notifyUser(reservation.getClientUserId(), "CLIENT", type, title, message, "/client");
    }

    private void notifyUser(Long recipientId, String recipientRole, String type,
                            String title, String message, String link) {
        if (recipientId == null) {
            return;
        }
        try {
            notificationClient.notifyUser(recipientId, recipientRole, type, title, message, link);
        } catch (Exception exception) {
            log.warn("Impossible d'envoyer la notification à {} {} : {}",
                    recipientRole, recipientId, exception.getMessage());
        }
    }

    private Long lookupAgencyOwner(Long agencyId) {
        try {
            AgencyRef agency = agencyLookupClient.findById(agencyId);
            return agency == null ? null : agency.ownerUserId();
        } catch (Exception exception) {
            log.warn("Impossible de résoudre le propriétaire de l'agence {} : {}",
                    agencyId, exception.getMessage());
            return null;
        }
    }

    private void checkReadAccess(JwtUser user, Reservation reservation) {
        if ("ADMIN".equals(user.role())) {
            return;
        }
        if ("AGENCY".equals(user.role())) {
            AgencyRef agency = requireAgency(user.userId());
            if (!reservation.getAgencyId().equals(agency.id())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Cette réservation n'appartient pas à votre agence");
            }
            return;
        }
        if (!reservation.getClientUserId().equals(user.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette réservation ne vous appartient pas");
        }
    }

    private boolean isAgencyTransitionAllowed(ReservationStatus from, ReservationStatus to) {
        return switch (from) {
            case PENDING -> to == ReservationStatus.CONFIRMED
                    || to == ReservationStatus.REJECTED;
            case CONFIRMED -> to == ReservationStatus.ONGOING;
            case ONGOING -> to == ReservationStatus.COMPLETED;
            default -> false;
        };
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        validateRange(startDate, endDate);
        if (startDate.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de début ne peut pas être dans le passé");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_RENTAL_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La durée maximale d'une réservation est de " + MAX_RENTAL_DAYS + " jours");
        }
    }

    private void validateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les dates de début et de fin sont obligatoires");
        }
        if (!endDate.isAfter(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de fin doit être postérieure à la date de début");
        }
    }

    private LocalDate later(LocalDate value, LocalDate bound) {
        return value.isAfter(bound) ? value : bound;
    }

    private LocalDate earlier(LocalDate value, LocalDate bound) {
        return value.isBefore(bound) ? value : bound;
    }

    private VehicleSnapshot lookupVehicle(Long vehicleId) {
        try {
            VehicleSnapshot vehicle = vehicleLookupClient.find(vehicleId);
            if (vehicle == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable");
            }
            return vehicle;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Véhicule introuvable");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Le service des véhicules est momentanément indisponible");
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service des véhicules est momentanément indisponible");
        }
    }

    private AgencyRef requireAgency(Long ownerUserId) {
        AgencyRef agency;
        try {
            agency = agencyLookupClient.findOwner(ownerUserId);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Créez d'abord la fiche de votre agence");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Le service des agences est momentanément indisponible");
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service des agences est momentanément indisponible");
        }

        if (agency == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Créez d'abord la fiche de votre agence");
        }
        return agency;
    }

    private Reservation findReservation(Long id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Réservation introuvable"));
    }

    private String generateReference() {
        String year = String.valueOf(LocalDate.now().getYear());
        String suffix = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 8).toUpperCase(Locale.ROOT);
        return "DRV-" + year + "-" + suffix;
    }

    private String resolvePickupCity(String requestedCity, String vehicleCity) {
        String city = trimToNull(requestedCity);
        return city == null ? vehicleCity : city;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
