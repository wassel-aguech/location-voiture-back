package com.gldra.notification.api;

import com.gldra.notification.security.JwtUser;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/me")
    public List<NotificationDtos.NotificationResponse> listMine(@AuthenticationPrincipal JwtUser user) {
        return notificationService.listMine(user);
    }

    @GetMapping("/me/unread-count")
    public NotificationDtos.UnreadCount unreadCount(@AuthenticationPrincipal JwtUser user) {
        return new NotificationDtos.UnreadCount(notificationService.countUnread(user));
    }

    @PatchMapping("/me/read-all")
    public void markAllRead(@AuthenticationPrincipal JwtUser user) {
        notificationService.markAllRead(user);
    }

    @PatchMapping("/{id}/read")
    public NotificationDtos.NotificationResponse markRead(@AuthenticationPrincipal JwtUser user,
                                                          @PathVariable Long id) {
        return notificationService.markRead(user, id);
    }
}
