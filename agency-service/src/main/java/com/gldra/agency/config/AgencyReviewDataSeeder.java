package com.gldra.agency.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class AgencyReviewDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(AgencyReviewDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public AgencyReviewDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM agency_reviews", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        Integer seededAgencies = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agencies WHERE id IN (1, 2)", Integer.class);
        if (seededAgencies == null || seededAgencies < 2) {
            return;
        }

        insert(1L, 2L, "Sami Ben Ali", 5,
                "Prise en charge rapide et voiture impeccable. L'équipe a même proposé un siège bébé.");
        insert(1L, 101L, "Ines Gharbi", 4,
                "Agence sérieuse et bien située. Un peu d'attente au comptoir le samedi matin.");
        insert(2L, 102L, "Yassine Trabelsi", 5,
                "Retrait à l'aéroport très simple, véhicule propre et plein d'essence fait. Je recommande.");
        insert(2L, 103L, "Leila Mansour", 4,
                "Bon accueil et tarifs clairs. La navette aérienne est un vrai plus.");

        log.info("Avis d'agences de démonstration créés");
    }

    private void insert(Long agencyId, Long userId, String userName, int rating, String comment) {
        jdbcTemplate.update("""
                INSERT INTO agency_reviews (agency_id, user_id, user_name, rating, comment,
                                            created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, NOW(), NOW())
                """,
                agencyId, userId, userName, rating, comment);
    }
}
