package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.AgencyRef;
import com.gldra.vehicle.api.dto.VehicleRequest;
import com.gldra.vehicle.api.dto.VehicleResponse;
import com.gldra.vehicle.client.AgencyLookupClient;
import com.gldra.vehicle.domain.FuelType;
import com.gldra.vehicle.domain.Transmission;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleCategory;
import com.gldra.vehicle.domain.VehicleRepository;
import com.gldra.vehicle.domain.VehicleReviewRepository;
import com.gldra.vehicle.domain.VehicleStatus;
import java.math.BigDecimal;
import java.time.Year;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VehicleService {
    private final VehicleRepository vehicleRepository;
    private final VehicleReviewRepository reviewRepository;
    private final AgencyLookupClient agencyLookupClient;

    public VehicleService(VehicleRepository vehicleRepository,
                          VehicleReviewRepository reviewRepository,
                          AgencyLookupClient agencyLookupClient) {
        this.vehicleRepository = vehicleRepository;
        this.reviewRepository = reviewRepository;
        this.agencyLookupClient = agencyLookupClient;
    }

    @Transactional(readOnly = true)
    public List<VehicleResponse> search(String query,
                                        String city,
                                        VehicleCategory category,
                                        Transmission transmission,
                                        FuelType fuel,
                                        BigDecimal maxPrice,
                                        Long agencyId) {
        String normalizedQuery = normalize(query);
        String normalizedCity = normalize(city);

        return vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE).stream()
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
        return vehicleRepository.findByStatusOrderByCreatedAtDesc(VehicleStatus.AVAILABLE).stream()
                .limit(safeLimit)
                .map(VehicleResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public VehicleResponse get(Long id) {
        return VehicleResponse.from(findVehicle(id));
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
    public void delete(Long ownerUserId, Long vehicleId) {
        AgencyRef agency = requireActiveAgency(ownerUserId);
        Vehicle vehicle = requireOwnedVehicle(agency, vehicleId);
        reviewRepository.deleteByVehicleId(vehicleId);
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
