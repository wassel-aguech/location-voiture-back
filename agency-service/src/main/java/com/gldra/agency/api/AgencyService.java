package com.gldra.agency.api;

import com.gldra.agency.api.dto.AgencyRequest;
import com.gldra.agency.api.dto.AgencyResponse;
import com.gldra.agency.api.dto.AgencySummary;
import com.gldra.agency.api.dto.AgencyNotificationResponse;
import com.gldra.agency.api.dto.CreateNotificationRequest;
import com.gldra.agency.domain.Agency;
import com.gldra.agency.domain.AgencyNotification;
import com.gldra.agency.domain.AgencyNotificationRepository;
import com.gldra.agency.domain.AgencyRepository;
import com.gldra.agency.domain.AgencyStatus;
import com.gldra.agency.domain.NotificationType;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AgencyService {
    private final AgencyRepository agencyRepository;
    private final AgencyNotificationRepository notificationRepository;

    public AgencyService(AgencyRepository agencyRepository,
                         AgencyNotificationRepository notificationRepository) {
        this.agencyRepository = agencyRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<AgencyResponse> list(String query, String city) {
        String normalizedQuery = normalize(query);
        String normalizedCity = normalize(city);

        return agencyRepository.findByStatusOrderByNameAsc(AgencyStatus.ACTIVE).stream()
                .filter(agency -> matches(agency, normalizedQuery, normalizedCity))
                .map(AgencyResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public AgencyResponse get(Long id) {
        return AgencyResponse.from(findAgency(id));
    }

    @Transactional(readOnly = true)
    public AgencyResponse getMine(Long ownerUserId) {
        return AgencyResponse.from(findAgencyByOwner(ownerUserId));
    }

    @Transactional
    public AgencyResponse create(Long ownerUserId, AgencyRequest request) {
        if (agencyRepository.existsByOwnerUserId(ownerUserId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Une agence est déjà associée à ce compte");
        }

        Agency agency = new Agency();
        agency.setOwnerUserId(ownerUserId);
        apply(agency, request);
        agency.setStatus(AgencyStatus.ACTIVE);
        return AgencyResponse.from(agencyRepository.save(agency));
    }

    @Transactional
    public AgencyResponse updateMine(Long ownerUserId, AgencyRequest request) {
        Agency agency = findAgencyByOwner(ownerUserId);
        apply(agency, request);
        return AgencyResponse.from(agencyRepository.save(agency));
    }

    @Transactional(readOnly = true)
    public List<AgencyResponse> adminList() {
        return agencyRepository.findAllByOrderByNameAsc().stream()
                .map(AgencyResponse::from)
                .toList();
    }

    @Transactional
    public AgencyResponse updateStatus(Long id, AgencyStatus status) {
        Agency agency = findAgency(id);
        agency.setStatus(status);
        return AgencyResponse.from(agencyRepository.save(agency));
    }

    @Transactional(readOnly = true)
    public List<AgencyNotificationResponse> listNotifications(Long ownerUserId) {
        Agency agency = findAgencyByOwner(ownerUserId);
        return notificationRepository.findByAgencyIdOrderByCreatedAtDesc(agency.getId()).stream()
                .map(AgencyNotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnreadNotifications(Long ownerUserId) {
        Agency agency = findAgencyByOwner(ownerUserId);
        return notificationRepository.countByAgencyIdAndReadFalse(agency.getId());
    }

    @Transactional
    public AgencyNotificationResponse markNotificationRead(Long ownerUserId, Long notificationId) {
        Agency agency = findAgencyByOwner(ownerUserId);
        AgencyNotification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Notification introuvable"));

        if (!notification.getAgencyId().equals(agency.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cette notification ne vous appartient pas");
        }

        notification.setRead(true);
        return AgencyNotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional
    public AgencyNotificationResponse createNotification(Long agencyId, CreateNotificationRequest request) {
        Agency agency = findAgency(agencyId);

        AgencyNotification notification = new AgencyNotification();
        notification.setAgencyId(agency.getId());
        notification.setTitle(request.title());
        notification.setMessage(request.message());
        notification.setType(request.type() == null ? NotificationType.SYSTEM : request.type());
        return AgencyNotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional(readOnly = true)
    public AgencySummary findOwnerSummary(Long ownerUserId) {
        return AgencySummary.from(findAgencyByOwner(ownerUserId));
    }

    private Agency findAgency(Long id) {
        return agencyRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Agence introuvable"));
    }

    private Agency findAgencyByOwner(Long ownerUserId) {
        return agencyRepository.findByOwnerUserId(ownerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Aucune agence associée à ce compte"));
    }

    private void apply(Agency agency, AgencyRequest request) {
        agency.setName(request.name().trim());
        agency.setDescription(trimToNull(request.description()));
        agency.setAddress(trimToNull(request.address()));
        agency.setCity(request.city().trim());
        agency.setPhone(trimToNull(request.phone()));
        agency.setEmail(trimToNull(request.email()));
        agency.setLogoUrl(trimToNull(request.logoUrl()));
    }

    private boolean matches(Agency agency, String query, String city) {
        if (city != null && !normalize(agency.getCity()).contains(city)) {
            return false;
        }
        if (query == null) {
            return true;
        }
        return normalize(agency.getName()).contains(query)
                || normalize(agency.getDescription()).contains(query)
                || normalize(agency.getCity()).contains(query);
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
