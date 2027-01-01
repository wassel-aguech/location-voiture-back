package com.gldra.reservation.config;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class ReservationDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(ReservationDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public ReservationDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM reservations", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        insert(1L, "DRV-DEMO-0001", 1L, "Horizon Cars", 3L, 1L, "Dacia Duster",
                "https://images.unsplash.com/photo-1533473359331-0135ef1b58bf?auto=format&fit=crop&w=1200&q=80",
                "Tunis", 3, 6, "120.00", "PENDING",
                "Prise en charge à l'aéroport Tunis-Carthage.");
        insert(2L, "DRV-DEMO-0002", 1L, "Horizon Cars", 3L, 4L, "Volkswagen Golf 8",
                "https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?auto=format&fit=crop&w=1200&q=80",
                "Tunis", 7, 10, "110.00", "CONFIRMED",
                "Départ tôt le matin, retour en fin de journée.");
        insert(3L, "DRV-DEMO-0003", 2L, "Medina Rent", 4L, 5L, "Hyundai Tucson",
                "https://images.unsplash.com/photo-1552519507-da3b142c6e3d?auto=format&fit=crop&w=1200&q=80",
                "Sousse", -10, -7, "140.00", "COMPLETED",
                null);

        log.info("Réservations de démonstration créées");
    }

    private void insert(Long id, String reference, Long agencyId, String agencyName, Long agencyOwnerUserId,
                        Long vehicleId, String vehicleLabel, String vehicleImage, String pickupCity,
                        int startOffsetDays, int endOffsetDays, String dailyPrice, String status, String notes) {
        BigDecimal price = new BigDecimal(dailyPrice);
        int days = endOffsetDays - startOffsetDays;
        jdbcTemplate.update("""
                INSERT INTO reservations (id, reference, client_user_id, client_name, client_email,
                                          client_first_name, client_last_name, client_age, client_phone,
                                          agency_id, agency_name, agency_owner_user_id, vehicle_id, vehicle_label,
                                          vehicle_image, pickup_city, start_date, end_date, days, daily_price,
                                          total_price, status, notes, created_at, updated_at)
                VALUES (?, ?, 2, 'Sami Ben Ali', 'client@driveo.tn',
                        'Sami', 'Ben Ali', 34, '+216 22 145 870',
                        ?, ?, ?, ?, ?,
                        ?, ?, DATE_ADD(CURDATE(), INTERVAL ? DAY), DATE_ADD(CURDATE(), INTERVAL ? DAY),
                        ?, ?, ?, ?, ?, NOW(), NOW())
                """,
                id, reference, agencyId, agencyName, agencyOwnerUserId, vehicleId, vehicleLabel,
                vehicleImage, pickupCity, startOffsetDays, endOffsetDays,
                days, price, price.multiply(BigDecimal.valueOf(days)), status, notes);
    }
}
