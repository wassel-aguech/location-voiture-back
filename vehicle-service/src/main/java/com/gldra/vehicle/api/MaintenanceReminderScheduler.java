package com.gldra.vehicle.api;

import com.gldra.vehicle.api.dto.AgencyRef;
import com.gldra.vehicle.client.AgencyLookupClient;
import com.gldra.vehicle.client.MaintenanceNotificationClient;
import com.gldra.vehicle.domain.MaintenanceReminder;
import com.gldra.vehicle.domain.MaintenanceReminderRepository;
import com.gldra.vehicle.domain.MaintenanceReminderStage;
import com.gldra.vehicle.domain.MaintenanceType;
import com.gldra.vehicle.domain.Vehicle;
import com.gldra.vehicle.domain.VehicleRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MaintenanceReminderScheduler {
    private static final Logger log = LoggerFactory.getLogger(MaintenanceReminderScheduler.class);
    private static final ZoneId TUNIS_TIME_ZONE = ZoneId.of("Africa/Tunis");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int REMINDER_WINDOW_DAYS = 10;

    private final VehicleRepository vehicleRepository;
    private final MaintenanceReminderRepository reminderRepository;
    private final AgencyLookupClient agencyLookupClient;
    private final MaintenanceNotificationClient notificationClient;

    public MaintenanceReminderScheduler(VehicleRepository vehicleRepository,
                                        MaintenanceReminderRepository reminderRepository,
                                        AgencyLookupClient agencyLookupClient,
                                        MaintenanceNotificationClient notificationClient) {
        this.vehicleRepository = vehicleRepository;
        this.reminderRepository = reminderRepository;
        this.agencyLookupClient = agencyLookupClient;
        this.notificationClient = notificationClient;
    }

    @Scheduled(cron = "0 0 8 * * *", zone = "Africa/Tunis")
    public void runDaily() {
        processReminders(LocalDate.now(TUNIS_TIME_ZONE));
    }

    public synchronized void processReminders(LocalDate today) {
        for (Vehicle vehicle : vehicleRepository.findAll()) {
            List<ReminderCandidate> candidates = reminderCandidates(vehicle, today);
            if (candidates.isEmpty()) {
                continue;
            }

            AgencyRef agency;
            try {
                agency = agencyLookupClient.findById(vehicle.getAgencyId());
            } catch (Exception exception) {
                log.warn("Impossible de retrouver l'agence {} pour les rappels du véhicule {} : {}",
                        vehicle.getAgencyId(), vehicle.getId(), exception.getMessage());
                continue;
            }
            if (agency == null || agency.ownerUserId() == null) {
                log.warn("Le propriétaire de l'agence {} est introuvable pour le véhicule {}",
                        vehicle.getAgencyId(), vehicle.getId());
                continue;
            }

            for (ReminderCandidate candidate : candidates) {
                if (reminderRepository.existsByVehicleIdAndMaintenanceTypeAndDueDateAndStage(
                        vehicle.getId(), candidate.type(), candidate.dueDate(), candidate.stage())) {
                    continue;
                }
                try {
                    notificationClient.sendReminder(agency.ownerUserId(), vehicle.getId(),
                            candidate.title(), candidate.message());
                    reminderRepository.save(toReminder(vehicle, candidate));
                } catch (Exception exception) {
                    log.warn("Impossible d'envoyer le rappel {} du véhicule {} : {}",
                            candidate.type(), vehicle.getId(), exception.getMessage());
                }
            }
        }
    }

    private List<ReminderCandidate> reminderCandidates(Vehicle vehicle, LocalDate today) {
        List<ReminderCandidate> candidates = new ArrayList<>();
        addCandidate(candidates, vehicle, MaintenanceType.OIL_CHANGE, vehicle.getNextOilChangeDate(), today);
        addCandidate(candidates, vehicle, MaintenanceType.REVISION, vehicle.getNextRevisionDate(), today);
        addCandidate(candidates, vehicle, MaintenanceType.INSURANCE, vehicle.getInsuranceExpiryDate(), today);
        addCandidate(candidates, vehicle, MaintenanceType.TECHNICAL_INSPECTION,
                vehicle.getTechnicalInspectionDate(), today);
        return candidates;
    }

    private void addCandidate(List<ReminderCandidate> candidates, Vehicle vehicle,
                              MaintenanceType type, LocalDate dueDate, LocalDate today) {
        if (dueDate == null) {
            return;
        }

        long daysRemaining = ChronoUnit.DAYS.between(today, dueDate);
        MaintenanceReminderStage stage;
        if (daysRemaining > REMINDER_WINDOW_DAYS) {
            return;
        } else if (daysRemaining > 0) {
            stage = MaintenanceReminderStage.UPCOMING;
        } else if (daysRemaining == 0) {
            stage = MaintenanceReminderStage.DUE;
        } else {
            boolean dueReminderSent = reminderRepository.existsByVehicleIdAndMaintenanceTypeAndDueDateAndStage(
                    vehicle.getId(), type, dueDate, MaintenanceReminderStage.DUE);
            if (dueReminderSent) {
                return;
            }
            stage = MaintenanceReminderStage.OVERDUE;
        }

        String title = titleFor(type, stage);
        String message = messageFor(vehicle, type, dueDate, daysRemaining, stage);
        candidates.add(new ReminderCandidate(type, dueDate, stage, title, message));
    }

    private String titleFor(MaintenanceType type, MaintenanceReminderStage stage) {
        return switch (stage) {
            case UPCOMING -> "Entretien à prévoir : " + type.label();
            case DUE -> "Échéance aujourd'hui : " + type.label();
            case OVERDUE -> "Entretien en retard : " + type.label();
        };
    }

    private String messageFor(Vehicle vehicle, MaintenanceType type, LocalDate dueDate,
                              long daysRemaining, MaintenanceReminderStage stage) {
        String vehicleName = vehicle.getBrand() + " " + vehicle.getModel() + " (véhicule #" + vehicle.getId() + ")";
        String dueDateText = DATE_FORMAT.format(dueDate);
        return switch (stage) {
            case UPCOMING -> "Votre véhicule " + vehicleName + " : " + type.label()
                    + " prévue le " + dueDateText + ". Il reste " + daysRemaining
                    + (daysRemaining == 1 ? " jour." : " jours. Pensez à planifier l'intervention.");
            case DUE -> "Votre véhicule " + vehicleName + " : l'échéance de " + type.label()
                    + " est aujourd'hui (" + dueDateText + "). L'intervention est à effectuer.";
            case OVERDUE -> "Votre véhicule " + vehicleName + " : l'échéance de " + type.label()
                    + " était le " + dueDateText + ". Elle est en retard de " + Math.abs(daysRemaining)
                    + (daysRemaining == -1 ? " jour." : " jours. Merci de régulariser la situation.");
        };
    }

    private MaintenanceReminder toReminder(Vehicle vehicle, ReminderCandidate candidate) {
        MaintenanceReminder reminder = new MaintenanceReminder();
        reminder.setVehicleId(vehicle.getId());
        reminder.setMaintenanceType(candidate.type());
        reminder.setDueDate(candidate.dueDate());
        reminder.setStage(candidate.stage());
        return reminder;
    }

    private record ReminderCandidate(MaintenanceType type, LocalDate dueDate,
                                    MaintenanceReminderStage stage, String title, String message) {
    }
}
