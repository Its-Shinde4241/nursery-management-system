package com.app.nurseryServer.controller;

import com.app.nurseryServer.Service.NotificationService;
import com.app.nurseryServer.dto.NotificationResponse;
import com.app.nurseryServer.model.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.app.nurseryServer.model.MyUserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public ResponseEntity<?> getUserNotifications(@AuthenticationPrincipal MyUserDetails userDetails, Pageable pageable) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Page<Notification> notifications = notificationService.getUserNotifications(userDetails.getUser().getUserId(), pageable);
            return ResponseEntity.ok(notifications.map(this::toNotificationResponse));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/unread")
    public ResponseEntity<?> getUnreadNotifications(@AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            return ResponseEntity.ok(notificationService.getUnreadNotifications(userDetails.getUser().getUserId()).stream()
                    .map(this::toNotificationResponse).collect(Collectors.toList()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getNotificationById(
            @PathVariable UUID id,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Notification notification = notificationService.getNotificationById(id);
            boolean isOwner = notification.getUser().getUserId().equals(userDetails.getUser().getUserId());
            boolean isAdmin = userDetails.getUser().getRoles().stream()
                    .anyMatch(role -> role.toString().contains("ADMIN"));
            if (!isOwner && !isAdmin) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "You do not have access to this notification"));
            }
            return ResponseEntity.ok(toNotificationResponse(notification));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<?> markAsRead(
            @PathVariable UUID id,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Notification notification = notificationService.getNotificationById(id);
            boolean isOwner = notification.getUser().getUserId().equals(userDetails.getUser().getUserId());
            boolean isAdmin = userDetails.getUser().getRoles().stream()
                    .anyMatch(role -> role.toString().contains("ADMIN"));
            if (!isOwner && !isAdmin) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "You do not have access to this notification"));
            }

            notification = notificationService.markAsRead(id);
            return ResponseEntity.ok(toNotificationResponse(notification));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteNotification(
            @PathVariable UUID id,
            @AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            Notification notification = notificationService.getNotificationById(id);
            boolean isOwner = notification.getUser().getUserId().equals(userDetails.getUser().getUserId());
            boolean isAdmin = userDetails.getUser().getRoles().stream()
                    .anyMatch(role -> role.toString().contains("ADMIN"));
            if (!isOwner && !isAdmin) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("error", "You do not have access to this notification"));
            }

            notificationService.deleteNotification(id);
            return ResponseEntity.ok(Map.of("message", "Notification deleted successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    @DeleteMapping
    public ResponseEntity<?> deleteAllUserNotifications(@AuthenticationPrincipal MyUserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("User not authenticated");
        }
        try {
            notificationService.deleteUserNotifications(userDetails.getUser().getUserId());
            return ResponseEntity.ok(Map.of("message", "All notifications deleted"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", e.getMessage()));
        }
    }

    private NotificationResponse toNotificationResponse(Notification notification) {
        return new NotificationResponse(
                notification.getNotificationId(),
                notification.getUser().getUserId(),
                notification.getMessage(),
                notification.getTitle(),
                notification.getIsRead(),
                notification.getCreatedAt()
        );
    }
}
