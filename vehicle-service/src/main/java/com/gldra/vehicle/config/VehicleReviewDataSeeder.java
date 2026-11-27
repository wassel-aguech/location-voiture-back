package com.gldra.vehicle.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class VehicleReviewDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(VehicleReviewDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public VehicleReviewDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM vehicle_reviews", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        insert(1L, 2L, "Sami Ben Ali", 5,
                "Véhicule propre et très confortable. La prise en charge à Tunis s'est faite en cinq minutes.");
        insert(1L, 101L, "Ines Gharbi", 4,
                "Bon rapport qualité-prix pour un SUV. Un peu de bruit sur autoroute, rien de bloquant.");
        insert(2L, 102L, "Yassine Trabelsi", 4,
                "Citadine économique et facile à garer. Parfaite pour un week-end à Tunis.");
        insert(4L, 103L, "Leila Mansour", 5,
                "La Golf 8 est impeccable, boîte automatique très douce. Agence sérieuse et ponctuelle.");
        insert(5L, 2L, "Sami Ben Ali", 5,
                "Le Tucson a largement suffi pour un trajet en famille jusqu'à Djerba. Je recommande.");
        insert(7L, 104L, "Karim Bouazizi", 5,
                "Mercedes en excellent état, intérieur neuf. Un vrai plaisir pour un déplacement professionnel.");
        insert(8L, 2L, "Sami Ben Ali", 4,
                "La Tesla est silencieuse et agréable. Prévoir un peu d'anticipation pour les recharges.");

        log.info("Avis de démonstration créés");
    }

    private void insert(Long vehicleId, Long userId, String userName, int rating, String comment) {
        jdbcTemplate.update("""
                INSERT INTO vehicle_reviews (vehicle_id, user_id, user_name, rating, comment,
                                             created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, NOW(), NOW())
                """,
                vehicleId, userId, userName, rating, comment);
    }
}
