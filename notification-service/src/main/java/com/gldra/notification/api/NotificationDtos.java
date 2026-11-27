package com.gldra.notification.api;

import com.gldra.notification.domain.Notification;
import com.gldra.notification.domain.NotificationType;
import com.gldra.notification.domain.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class NotificationDtos {
    private NotificationDtos() { }

    public record NotificationResponse(
            Long id,
            NotificationType type,
            String title,
            String message,
            String link,
            boolean read,
            Instant createdAt) {
        public static NotificationResponse from(Notification notification) {
            return new NotificationResponse(
                    notification.getId(),
                    notification.getType(),
                    notification.getTitle(),
                    notification.getMessage(),
                    notification.getLink(),
                    notification.isRead(),
                    notification.getCreatedAt());
        }
    }

    public record CreateNotificationRequest(
            @NotNull(message = "Le destinataire est obligatoire") Long recipientId,
            @NotNull(message = "Le rôle du destinataire est obligatoire") Role recipientRole,
            NotificationType type,
            @NotBlank(message = "Le titre est obligatoire")
            @Size(max = 160, message = "Le titre ne peut pas dépasser 160 caractères")
            String title,
            @NotBlank(message = "Le message est obligatoire")
            @Size(max = 1000, message = "Le message ne peut pas dépasser 1000 caractères")
            String message,
            @Size(max = 255, message = "Le lien ne peut pas dépasser 255 caractères")
            String link) { }

    public record UnreadCount(long count) { }
}
