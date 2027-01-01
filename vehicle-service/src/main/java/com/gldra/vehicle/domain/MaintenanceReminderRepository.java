package com.gldra.vehicle.domain;

import java.time.LocalDate;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceReminderRepository extends JpaRepository<MaintenanceReminder, Long> {
    boolean existsByVehicleIdAndMaintenanceTypeAndDueDateAndStage(
            Long vehicleId, MaintenanceType maintenanceType, LocalDate dueDate, MaintenanceReminderStage stage);
}
