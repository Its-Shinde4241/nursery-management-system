package com.app.nurseryServer.dto;

import java.time.LocalDateTime;

public record NotificationResponse(
        String notificationId,
        String userId,
        String message,
        String title,
        Boolean isRead,
        LocalDateTime createdAt
) {
}
