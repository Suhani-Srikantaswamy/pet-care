package com.petcare.notification.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Consumer-side copy of the event contract published by booking-service.
 * (Services do not share code - only the JSON message contract.)
 */
public record BookingEvent(
        String eventType,
        Long bookingId,
        Long ownerId,
        Long petId,
        String petName,
        Long caretakerId,
        String caretakerName,
        String serviceType,
        LocalDateTime startTime,
        Integer hours,
        BigDecimal totalPrice,
        String status,
        LocalDateTime occurredAt,
        Integer rating) {
}
