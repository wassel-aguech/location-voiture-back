package com.gldra.notification.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByRecipientIdAndRecipientRoleOrderByCreatedAtDesc(Long recipientId, Role recipientRole);

    long countByRecipientIdAndRecipientRoleAndReadFalse(Long recipientId, Role recipientRole);

    Optional<Notification> findByIdAndRecipientIdAndRecipientRole(Long id, Long recipientId, Role recipientRole);

    @Modifying
    @Query("update Notification n set n.read = true where n.recipientId = :recipientId and n.recipientRole = :role and n.read = false")
    int markAllRead(@Param("recipientId") Long recipientId, @Param("role") Role role);
}
