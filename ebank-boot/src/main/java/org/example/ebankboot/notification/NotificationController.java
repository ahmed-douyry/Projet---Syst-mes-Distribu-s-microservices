package org.example.ebankboot.notification;
import org.example.ebankboot.credit.JwtRoles;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.util.List;
import java.util.UUID;
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notifications;
    public NotificationController(NotificationService notifications) { this.notifications = notifications; }
    @GetMapping("/mine")
    public List<NotificationService.Notification> mine(@AuthenticationPrincipal Jwt jwt) {
        JwtRoles.require(jwt, "CLIENT"); return notifications.mine(jwt.getSubject());
    }
    @GetMapping("/unread-count")
    public Count unread(@AuthenticationPrincipal Jwt jwt) {
        JwtRoles.require(jwt, "CLIENT"); return new Count(notifications.unreadCount(jwt.getSubject()));
    }
    @PatchMapping("/{id}/read")
    public void markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        JwtRoles.require(jwt, "CLIENT"); notifications.markRead(jwt.getSubject(), id);
    }
    @PostMapping("/read-all")
    public void markAll(@AuthenticationPrincipal Jwt jwt) {
        JwtRoles.require(jwt, "CLIENT"); notifications.markAllRead(jwt.getSubject());
    }
    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@AuthenticationPrincipal Jwt jwt) {
        JwtRoles.require(jwt, "CLIENT"); return notifications.stream(jwt.getSubject());
    }
    public record Count(long unread) { }
}
