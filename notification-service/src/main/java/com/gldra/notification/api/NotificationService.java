package com.gldra.notification.api;

import com.gldra.notification.domain.Notification;
import com.gldra.notification.domain.NotificationRepository;
import com.gldra.notification.domain.NotificationType;
import com.gldra.notification.domain.Role;
import com.gldra.notification.security.JwtUser;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {
    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationDtos.NotificationResponse> listMine(JwtUser user) {
        return notificationRepository
                .findByRecipientIdAndRecipientRoleOrderByCreatedAtDesc(user.userId(), role(user))
                .stream()
                .map(NotificationDtos.NotificationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public long countUnread(JwtUser user) {
        return notificationRepository.countByRecipientIdAndRecipientRoleAndReadFalse(user.userId(), role(user));
    }

    @Transactional
    public NotificationDtos.NotificationResponse markRead(JwtUser user, Long notificationId) {
        Notification notification = notificationRepository
                .findByIdAndRecipientIdAndRecipientRole(notificationId, user.userId(), role(user))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Notification introuvable"));
        notification.setRead(true);
        return NotificationDtos.NotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional
    public void markAllRead(JwtUser user) {
        notificationRepository.markAllRead(user.userId(), role(user));
    }

    @Transactional
    public NotificationDtos.NotificationResponse create(NotificationDtos.CreateNotificationRequest request) {
        Notification notification = new Notification();
        notification.setRecipientId(request.recipientId());
        notification.setRecipientRole(request.recipientRole());
        notification.setType(request.type() == null ? NotificationType.SYSTEM : request.type());
        notification.setTitle(request.title().trim());
        notification.setMessage(request.message().trim());
        notification.setLink(request.link());
        return NotificationDtos.NotificationResponse.from(notificationRepository.save(notification));
    }

    private Role role(JwtUser user) {
        try {
            return Role.valueOf(user.role());
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Rôle inconnu");
        }
    }
}
