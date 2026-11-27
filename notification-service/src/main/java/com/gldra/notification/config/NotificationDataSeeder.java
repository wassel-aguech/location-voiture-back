package com.gldra.notification.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationDataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(NotificationDataSeeder.class);

    private final JdbcTemplate jdbcTemplate;

    public NotificationDataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notifications", Integer.class);
        if (count != null && count > 0) {
            return;
        }

        insert(2L, "CLIENT", "SYSTEM", "Bienvenue sur Driveo",
                "Votre compte est prêt. Trouvez la voiture idéale et réservez en quelques clics.", "/recherche");
        insert(3L, "AGENCY", "SYSTEM", "Bienvenue sur Driveo",
                "Complétez la fiche de votre agence puis ajoutez vos véhicules à la flotte.", "/agence");
        insert(4L, "AGENCY", "SYSTEM", "Bienvenue sur Driveo",
                "Complétez la fiche de votre agence puis ajoutez vos véhicules à la flotte.", "/agence");

        log.info("Notifications de démonstration créées");
    }

    private void insert(Long recipientId, String recipientRole, String type,
                        String title, String message, String link) {
        jdbcTemplate.update("""
                INSERT INTO notifications (recipient_id, recipient_role, type, title, message, link, is_read, created_at)
                VALUES (?, ?, ?, ?, ?, ?, false, NOW())
                """,
                recipientId, recipientRole, type, title, message, link);
    }
}
