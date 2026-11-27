package com.gldra.agency.api.dto;

import com.gldra.agency.domain.AgencyNotification;
import com.gldra.agency.domain.NotificationType;
import java.time.Instant;

public record AgencyNotificationResponse(
        Long id,
        Long agencyId,
        String title,
        String message,
        NotificationType type,
        boolean read,
        Instant createdAt
) {
    public static AgencyNotificationResponse from(AgencyNotification notification) {
        return new AgencyNotificationResponse(
                notification.getId(),
                notification.getAgencyId(),
                notification.getTitle(),
                notification.getMessage(),
                notification.getType(),
                notification.isRead(),
                notification.getCreatedAt()
        );
    }
}
