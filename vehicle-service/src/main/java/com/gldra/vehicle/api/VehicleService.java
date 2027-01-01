package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.AgencyRef;
import com.gldra.vehicle.api.dto.BusyRangeResponse;
import com.gldra.vehicle.api.dto.VehicleAvailabilityResponse;
import com.gldra.vehicle.api.dto.VehicleBlockRequest;
import com.gldra.vehicle.api.dto.VehicleBlockResponse;
import com.gldra.vehicle.api.dto.VehicleRequest;
import com.gldra.vehicle.api.dto.VehicleResponse;
import com.gldra.vehicle.client.AgencyLookupClient;
import com.gldra.vehicle.client.ReservationLookupClient;
import com.gldra.vehicle.domain.FuelType;
import com.gldra.vehicle.domain.Transmission;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleBlock;
import com.gldra.vehicle.domain.VehicleBlockRepository;
import com.gldra.vehicle.domain.VehicleCategory;
import com.gldra.vehicle.domain.VehicleRepository;
import com.gldra.vehicle.domain.VehicleReviewRepository;
import com.gldra.vehicle.domain.VehicleStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VehicleService {
    private static final Logger log = LoggerFactory.getLogger(VehicleService.class);
    private static final int MAX_AVAILABILITY_WINDOW_DAYS = 366;

    private final VehicleRepository vehicleRepository;
    private final VehicleReviewRepository reviewRepository;
    private final VehicleBlockRepository blockRepository;
    private final AgencyLookupClient agencyLookupClient;
    private final ReservationLookupClient reservationLookupClient;

    public VehicleService(VehicleRepository vehicleRepository,
                          VehicleReviewRepository reviewRepository,
                          VehicleBlockRepository blockRepository,
                          AgencyLookupClient agencyLookupClient,
                          ReservationLookupClient reservationLookupClient) {
        this.vehicleRepository = vehicleRepository;
        this.reviewRepository = reviewRepository;
        this.blockRepository = blockRepository;
        this.agencyLookupClient = agencyLookupClient;
        this.reservationLookupClient = reservationLookupClient;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> search(String query,
                                        String city,
                                        VehicleCategory category,
                                        Transmission transmission,
                                        FuelType fuel,
                                        BigDecimal maxPrice,
                                        Long agencyId,
                                        LocalDate startDate,
                                        LocalDate endDate) {
        String normalizedQuery = normalize(query);
        String normalizedCity = normalize(city);
        Set<Long> unavailable = resolveUnavailableVehicleIds(startDate, endDate);

        return vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE).stream()
                .filter(vehicle -> !unavailable.contains(vehicle.getId()))
                .filter(vehicle -> agencyId == null || agencyId.equals(vehicle.getAgencyId()))
                .filter(vehicle -> matchesCity(vehicle, normalizedCity))
                .filter(vehicle -> category == null || category == vehicle.getCategory())
                .filter(vehicle -> transmission == null || transmission == vehicle.getTransmission())
                .filter(vehicle -> fuel == null || fuel == vehicle.getFuel())
                .filter(vehicle -> maxPrice == null || vehicle.getDailyPrice().compareTo(maxPrice) <= 0)
                .filter(vehicle -> matchesQuery(vehicle, normalizedQuery))
                .map(VehicleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> featured(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 24));
        return vehicleRepository.findByStatusInOrderByCreatedAtDesc(
                        List.of(VehicleStatus.AVAILABLE, VehicleStatus.RENTED)).stream()
                .limit(safeLimit)
                .map(VehicleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse get(Long id) {
        return VehicleResponse.from(findVehicle(id));
    }

    @Transactional(readOnly = true)
    public VehicleAvailabilityResponse availability(Long id, LocalDate from, LocalDate to) {
        findVehicle(id);
        validateAvailabilityRange(from, to);

        List<BusyRangeResponse> ranges = new ArrayList<>();
        try {
            ranges.addAll(reservationLookupClient.busyRanges(id, from, to));
        } catch (Exception exception) {
            log.warn("Impossible de charger les indisponibilités du véhicule {} : {}",
                    id, exception.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le calendrier de disponibilité est momentanément indisponible");
        }

        blockRepository.findByVehicleIdAndStartDateLessThanAndEndDateGreaterThanOrderByStartDateAsc(
                        id, to, from)
                .forEach(block -> ranges.add(clamp(block, from, to)));

        return new VehicleAvailabilityResponse(id, mergeRanges(ranges));
    }

    @Transactional(readOnly = true)
    public List<VehicleBlockResponse> listBlocks(Long ownerUserId, Long vehicleId) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        requireOwnedVehicle(agency, vehicleId);
        return blockRepository.findByVehicleIdOrderByStartDateAsc(vehicleId).stream()
                .map(VehicleBlockResponse::from)
                .toList();
    }

    @Transactional
    public VehicleBlockResponse createBlock(Long ownerUserId, Long vehicleId, VehicleBlockRequest request) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        requireOwnedVehicle(agency, vehicleId);
        validateBlockRange(request.startDate(), request.endDate());

        if (blockRepository.existsByVehicleIdAndStartDateLessThanAndEndDateGreaterThan(
                vehicleId, request.endDate(), request.startDate())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cette période chevauche une indisponibilité déjà planifiée");
        }

        VehicleBlock block = new VehicleBlock();
        block.setVehicleId(vehicleId);
        block.setAgencyId(agency.id());
        block.setStartDate(request.startDate());
        block.setEndDate(request.endDate());
        block.setReason(trimToNull(request.reason()));
        return VehicleBlockResponse.from(blockRepository.save(block));
    }

    @Transactional
    public void deleteBlock(Long ownerUserId, Long vehicleId, Long blockId) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        requireOwnedVehicle(agency, vehicleId);
        VehicleBlock block = blockRepository.findById(blockId)
                .filter(item -> item.getVehicleId().equals(vehicleId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Indisponibilité introuvable"));
        blockRepository.delete(block);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> mine(Long ownerUserId) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        return vehicleRepository.findByAgencyIdOrderByCreatedAtDesc(agency.id()).stream()
                .map(VehicleResponse::from)
                .toList();
    }

    @Transactional
    public VehicleResponse create(Long ownerUserId, VehicleRequest request) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        validateYear(request.productionYear());

        Vehicle vehicle = new Vehicle();
        vehicle.setAgencyId(agency.id());
        vehicle.setAgencyName(agency.name());
        vehicle.setAgencyCity(agency.city());
        apply(vehicle, request);
        vehicle.setStatus(request.status() == null ? VehicleStatus.AVAILABLE : request.status());
        return VehicleResponse.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleResponse update(Long ownerUserId, Long vehicleId, VehicleRequest request) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        Vehicle vehicle = requireOwnedVehicle(agency, vehicleId);
        validateYear(request.productionYear());

        apply(vehicle, request);
        if (request.status() != null) {
            vehicle.setStatus(request.status());
        }
        return VehicleResponse.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleResponse updateStatus(Long ownerUserId, Long vehicleId, VehicleStatus status) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        Vehicle vehicle = requireOwnedVehicle(agency, vehicleId);
        vehicle.setStatus(status);
        return VehicleResponse.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleResponse updateStatusInternal(Long vehicleId, VehicleStatus status) {
        if (status == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le statut est obligatoire");
        }
        Vehicle vehicle = findVehicle(vehicleId);
        vehicle.setStatus(status);
        return VehicleResponse.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public void delete(Long ownerUserId, Long vehicleId) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        Vehicle vehicle = requireOwnedVehicle(agency, vehicleId);
        reviewRepository.deleteByVehicleId(vehicleId);
        blockRepository.deleteByVehicleId(vehicleId);
        vehicleRepository.delete(vehicle);
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> adminList() {
        return vehicleRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(VehicleResponse::from)
                .toList();
    }

    private AgencyRef requireActiveAgency(Long ownerUserId) {
        AgencyRef agency;
        try {
            agency = agencyLookupClient.findOwner(ownerUserId);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Créez d'abord la fiche de votre agence avant d'ajouter des véhicules");
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Le service des agences est momentanément indisponible");
        } catch (ResourceAccessException exception) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service des agences est momentanément indisponible");
        }

        if (agency == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Créez d'abord la fiche de votre agence avant d'ajouter des véhicules");
        }
        if (!"ACTIVE".equals(agency.status())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Votre agence est suspendue, vous ne pouvez pas gérer de véhicules");
        }
        return agency;
    }

    private Vehicle requireOwnedVehicle(AgencyRef agency, Long vehicleId) {
        Vehicle vehicle = findVehicle(vehicleId);
        if (!vehicle.getAgencyId().equals(agency.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Ce véhicule n'appartient pas à votre agence");
        }
        return vehicle;
    }

    private Vehicle findVehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Véhicule introuvable"));
    }

    private void validateYear(Integer year) {
        int nextYear = Year.now().getValue() + 1;
        if (year == null || year > nextYear) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "L'année du véhicule ne peut pas dépasser " + nextYear);
        }
    }

    private void validateAvailabilityRange(LocalDate from, LocalDate to) {
        if (from == null || to == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les dates de début et de fin sont obligatoires");
        }
        if (!to.isAfter(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de fin doit être postérieure à la date de début");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_AVAILABILITY_WINDOW_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La période maximale est de " + MAX_AVAILABILITY_WINDOW_DAYS + " jours");
        }
    }

    private void validateBlockRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les dates de début et de fin sont obligatoires");
        }
        if (!endDate.isAfter(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de fin doit être postérieure à la date de début");
        }
        if (startDate.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de début ne peut pas être dans le passé");
        }
        if (ChronoUnit.DAYS.between(startDate, endDate) > MAX_AVAILABILITY_WINDOW_DAYS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La période maximale est de " + MAX_AVAILABILITY_WINDOW_DAYS + " jours");
        }
    }

    private BusyRangeResponse clamp(VehicleBlock block, LocalDate from, LocalDate to) {
        LocalDate start = block.getStartDate().isAfter(from) ? block.getStartDate() : from;
        LocalDate end = block.getEndDate().isBefore(to) ? block.getEndDate() : to;
        return new BusyRangeResponse(start, end);
    }

    private List<BusyRangeResponse> mergeRanges(List<BusyRangeResponse> ranges) {
        List<BusyRangeResponse> sorted = ranges.stream()
                .filter(range -> range.startDate() != null
                        && range.endDate() != null
                        && range.startDate().isBefore(range.endDate()))
                .sorted(Comparator.comparing(BusyRangeResponse::startDate))
                .toList();

        List<BusyRangeResponse> merged = new ArrayList<>();
        for (BusyRangeResponse range : sorted) {
            if (merged.isEmpty()) {
                merged.add(range);
                continue;
            }
            BusyRangeResponse last = merged.get(merged.size() - 1);
            if (!range.startDate().isAfter(last.endDate())) {
                LocalDate end = range.endDate().isAfter(last.endDate()) ? range.endDate() : last.endDate();
                merged.set(merged.size() - 1, new BusyRangeResponse(last.startDate(), end));
            } else {
                merged.add(range);
            }
        }
        return merged;
    }

    private void apply(Vehicle vehicle, VehicleRequest request) {
        vehicle.setBrand(request.brand().trim());
        vehicle.setModel(request.model().trim());
        vehicle.setProductionYear(request.productionYear());
        vehicle.setCategory(request.category());
        vehicle.setTransmission(request.transmission());
        vehicle.setFuel(request.fuel());
        vehicle.setSeats(request.seats());
        vehicle.setDoors(request.doors());
        vehicle.setDailyPrice(request.dailyPrice());
        vehicle.setCity(request.city().trim());
        vehicle.setDescription(trimToNull(request.description()));
        vehicle.setImageUrl(trimToNull(request.imageUrl()));
        vehicle.setNextOilChangeDate(request.nextOilChangeDate());
        vehicle.setNextRevisionDate(request.nextRevisionDate());
        vehicle.setInsuranceExpiryDate(request.insuranceExpiryDate());
        vehicle.setTechnicalInspectionDate(request.technicalInspectionDate());
    }

    private boolean matchesCity(Vehicle vehicle, String city) {
        if (city == null) {
            return true;
        }
        return normalize(vehicle.getCity()).contains(city)
                || normalize(vehicle.getAgencyCity()).contains(city);
    }

    private boolean matchesQuery(Vehicle vehicle, String query) {
        if (query == null) {
            return true;
        }
        String haystack = normalize(vehicle.getBrand() + " " + vehicle.getModel());
        return haystack.contains(query)
                || normalize(vehicle.getDescription()).contains(query)
                || normalize(vehicle.getAgencyName()).contains(query);
    }

    private Set<Long> resolveUnavailableVehicleIds(LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            return Set.of();
        }
        if (startDate == null || endDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Les deux dates sont obligatoires pour filtrer par disponibilité");
        }
        if (!endDate.isAfter(startDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La date de fin doit être postérieure à la date de début");
        }
        Set<Long> unavailable = new HashSet<>();
        try {
            unavailable.addAll(reservationLookupClient.unavailableVehicleIds(startDate, endDate));
        } catch (Exception exception) {
            log.warn("Impossible de vérifier les disponibilités du {} au {} : {}",
                    startDate, endDate, exception.getMessage());
        }
        unavailable.addAll(blockRepository.findBlockedVehicleIds(startDate, endDate));
        return unavailable;
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
