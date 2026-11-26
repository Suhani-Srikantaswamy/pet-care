package com.petcare.notification.dto;

import com.petcare.notification.entity.Notification;

import java.time.LocalDateTime;

public record NotificationResponse(Long id, Long bookingId, String type, String message, boolean read,
                                   LocalDateTime createdAt) {
    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getBookingId(), n.getType(), n.getMessage(), n.isReadFlag(),
                n.getCreatedAt());
    }
}
