package com.gldra.user.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class UserDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(UserDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;

    public UserDataSeeder(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM users", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        insert(1L, "Administrateur Driveo", "admin@driveo.tn", "Admin@2026", "ADMIN", null);
        insert(2L, "Sami Ben Ali", "client@driveo.tn", "Client@2026", "CLIENT", "+216 22 145 870");
        insert(3L, "Horizon Cars", "agence@driveo.tn", "Agence@2026", "AGENCY", "+216 71 250 300");
        insert(4L, "Medina Rent", "medina@driveo.tn", "Agence@2026", "AGENCY", "+216 73 400 210");

        log.info("Données de démonstration utilisateurs créées (admin@driveo.tn / Admin@2026)");
    }

    private void insert(Long id, String fullName, String email, String rawPassword, String role, String phone) {
        jdbcTemplate.update("""
                INSERT INTO users (id, full_name, email, password, phone, role, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, NOW(), NOW())
                """,
                id, fullName, email, passwordEncoder.encode(rawPassword), phone, role);
    }
}
