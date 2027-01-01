package com.gldra.vehicle.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MaintenanceReminderSchedulerTest {
    @Mock
    private VehicleRepository vehicleRepository;

    @Mock
    private MaintenanceReminderRepository reminderRepository;

    @Mock
    private AgencyLookupClient agencyLookupClient;

    @Mock
    private MaintenanceNotificationClient notificationClient;

    private MaintenanceReminderScheduler scheduler;

    @BeforeEach
    void setUp() {
        scheduler = new MaintenanceReminderScheduler(vehicleRepository, reminderRepository,
                agencyLookupClient, notificationClient);
    }

    @Test
    void sendsUpcomingReminderToOwningAgencyOnlyOnce() {
        LocalDate today = LocalDate.of(2026, 12, 3);
        Vehicle vehicle = vehicle(41L, 7L);
        vehicle.setNextOilChangeDate(today.plusDays(10));
        AtomicBoolean reminderSaved = new AtomicBoolean(false);

        when(vehicleRepository.findAll()).thenReturn(List.of(vehicle));
        when(agencyLookupClient.findById(7L)).thenReturn(new AgencyRef(7L, 99L, "Agence Tunis", "Tunis", "ACTIVE"));
        when(reminderRepository.existsByVehicleIdAndMaintenanceTypeAndDueDateAndStage(
                41L, MaintenanceType.OIL_CHANGE, today.plusDays(10), MaintenanceReminderStage.UPCOMING))
                .thenAnswer(invocation -> reminderSaved.get());
        when(reminderRepository.save(any(MaintenanceReminder.class))).thenAnswer(invocation -> {
            reminderSaved.set(true);
            return invocation.getArgument(0);
        });
        doAnswer(invocation -> {
            reminderSaved.set(true);
            return null;
        }).when(notificationClient).sendReminder(eq(99L), eq(41L), any(), any());

        scheduler.processReminders(today);
        scheduler.processReminders(today);

        ArgumentCaptor<String> message = ArgumentCaptor.forClass(String.class);
        verify(notificationClient, times(1)).sendReminder(eq(99L), eq(41L), eq("Entretien à prévoir : vidange"), message.capture());
        assertThat(message.getValue()).contains("Peugeot 208", "véhicule #41", "10 jours");
        ArgumentCaptor<MaintenanceReminder> reminder = ArgumentCaptor.forClass(MaintenanceReminder.class);
        verify(reminderRepository).save(reminder.capture());
        assertThat(reminder.getValue().getVehicleId()).isEqualTo(41L);
        assertThat(reminder.getValue().getStage()).isEqualTo(MaintenanceReminderStage.UPCOMING);
    }

    @Test
    void sendsDueAndOverdueRemindersWithTheirCurrentStatus() {
        LocalDate today = LocalDate.of(2026, 12, 3);
        Vehicle dueVehicle = vehicle(51L, 8L);
        dueVehicle.setInsuranceExpiryDate(today);
        Vehicle overdueVehicle = vehicle(52L, 9L);
        overdueVehicle.setNextRevisionDate(today.minusDays(3));

        when(vehicleRepository.findAll()).thenReturn(List.of(dueVehicle, overdueVehicle));
        when(agencyLookupClient.findById(8L)).thenReturn(new AgencyRef(8L, 80L, "Agence Nord", "Tunis", "ACTIVE"));
        when(agencyLookupClient.findById(9L)).thenReturn(new AgencyRef(9L, 90L, "Agence Sud", "Sfax", "ACTIVE"));
        when(reminderRepository.save(any(MaintenanceReminder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        scheduler.processReminders(today);

        verify(notificationClient).sendReminder(eq(80L), eq(51L), eq("Échéance aujourd'hui : assurance"),
                org.mockito.ArgumentMatchers.contains("est aujourd'hui"));
        verify(notificationClient).sendReminder(eq(90L), eq(52L), eq("Entretien en retard : révision"),
                org.mockito.ArgumentMatchers.contains("retard de 3 jours"));
    }

    private Vehicle vehicle(Long id, Long agencyId) {
        Vehicle vehicle = new Vehicle();
        ReflectionTestUtils.setField(vehicle, "id", id);
        vehicle.setAgencyId(agencyId);
        vehicle.setBrand("Peugeot");
        vehicle.setModel("208");
        return vehicle;
    }
}
