package com.gldra.vehicle.config;

import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class VehicleDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(VehicleDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public VehicleDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM vehicles", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        // Horizon Cars (agency 1, Tunis)
        insert(1L, 1L, "Horizon Cars", "Tunis", "Dacia", "Duster", 2023, "SUV", "MANUELLE", "DIESEL",
                5, 5, "120.00", "Tunis",
                "Un SUV robuste et confortable, parfait pour les escapades hors de la ville.",
                "https://images.unsplash.com/photo-1533473359331-0135ef1b58bf?auto=format&fit=crop&w=1200&q=80");
        insert(2L, 1L, "Horizon Cars", "Tunis", "Renault", "Clio 5", 2022, "CITADINE", "MANUELLE", "ESSENCE",
                5, 5, "75.00", "Tunis",
                "La citadine idéale pour se déplacer en ville avec un budget maîtrisé.",
                "https://images.unsplash.com/photo-1541899481282-d53bffe3c35d?auto=format&fit=crop&w=1200&q=80");
        insert(3L, 1L, "Horizon Cars", "Tunis", "Peugeot", "208", 2024, "CITADINE", "AUTOMATIQUE", "ESSENCE",
                5, 5, "85.00", "Tunis",
                "Compacte, moderne et automatique : agréable aussi bien en ville que sur autoroute.",
                "https://images.unsplash.com/photo-1502877338535-766e1452684a?auto=format&fit=crop&w=1200&q=80");
        insert(4L, 1L, "Horizon Cars", "Tunis", "Volkswagen", "Golf 8", 2023, "BERLINE", "AUTOMATIQUE", "DIESEL",
                5, 5, "110.00", "Tunis",
                "La référence des compactes, sobre sur autoroute et très confortable.",
                "https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?auto=format&fit=crop&w=1200&q=80");

        // Medina Rent (agency 2, Sousse)
        insert(5L, 2L, "Medina Rent", "Sousse", "Hyundai", "Tucson", 2023, "SUV", "AUTOMATIQUE", "DIESEL",
                5, 5, "140.00", "Sousse",
                "Un SUV familial spacieux, idéal pour les longs trajets sur la côte.",
                "https://images.unsplash.com/photo-1552519507-da3b142c6e3d?auto=format&fit=crop&w=1200&q=80");
        insert(6L, 2L, "Medina Rent", "Sousse", "Kia", "Picanto", 2022, "CITADINE", "MANUELLE", "ESSENCE",
                4, 5, "60.00", "Sousse",
                "Petite, économique et facile à garer : parfaite pour découvrir la médina.",
                "https://images.unsplash.com/photo-1494976388531-d1058494cdd8?auto=format&fit=crop&w=1200&q=80");
        insert(7L, 2L, "Medina Rent", "Sousse", "Mercedes", "Classe C", 2024, "PREMIUM", "AUTOMATIQUE", "ESSENCE",
                5, 4, "220.00", "Sousse",
                "Le confort premium allemand pour vos déplacements d'affaires.",
                "https://images.unsplash.com/photo-1583121274602-3e2820c69888?auto=format&fit=crop&w=1200&q=80");
        insert(8L, 2L, "Medina Rent", "Sousse", "Tesla", "Model 3", 2024, "PREMIUM", "AUTOMATIQUE", "ELECTRIQUE",
                5, 4, "260.00", "Sousse",
                "100 % électrique, silencieuse et dotée d'une autonomie confortable.",
                "https://images.unsplash.com/photo-1560958089-b8a1929cea89?auto=format&fit=crop&w=1200&q=80");

        log.info("Véhicules de démonstration créés");
    }

    private void insert(Long id, Long agencyId, String agencyName, String agencyCity,
                        String brand, String model, int year, String category, String transmission,
                        String fuel, int seats, int doors, String dailyPrice, String city,
                        String description, String imageUrl) {
        jdbcTemplate.update("""
                INSERT INTO vehicles (id, agency_id, agency_name, agency_city, brand, model, production_year,
                                      category, transmission, fuel, seats, doors, daily_price, city, description,
                                      image_url, status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'AVAILABLE', NOW(), NOW())
                """,
                id, agencyId, agencyName, agencyCity, brand, model, year, category, transmission,
                fuel, seats, doors, new BigDecimal(dailyPrice), city, description, imageUrl);
    }
}
