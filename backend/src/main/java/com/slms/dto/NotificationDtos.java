package com.slms.dto;

import java.time.LocalDateTime;

public final class NotificationDtos {

    private NotificationDtos() {
    }

    public record NotificationResponse(Long id, String type, String message, LocalDateTime createdAt,
                                       LocalDateTime readAt) {
    }

    public record UnreadCount(long unread) {
    }
}
