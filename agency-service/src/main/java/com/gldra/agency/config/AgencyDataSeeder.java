package com.gldra.agency.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class AgencyDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(AgencyDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public AgencyDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM agencies", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        insert(1L, 3L, "Horizon Cars",
                "Location de véhicules premium au cœur de Tunis. Une flotte récente et un service attentionné.",
                "12 avenue Habib Bourguiba", "Tunis", "+216 71 250 300", "contact@horizoncars.tn");
        insert(2L, 4L, "Medina Rent",
                "Spécialiste de la location longue durée sur la côte. Retrait à l'aéroport et en centre-ville.",
                "Route de la Corniche", "Sousse", "+216 73 400 210", "contact@medinarent.tn");

        log.info("Agences de démonstration créées");
    }

    private void insert(Long id, Long ownerUserId, String name, String description,
                        String address, String city, String phone, String email) {
        jdbcTemplate.update("""
                INSERT INTO agencies (id, owner_user_id, name, description, address, city, phone, email,
                                      logo_url, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, 'ACTIVE', NOW(), NOW())
                """,
                id, ownerUserId, name, description, address, city, phone, email);
    }
}
