package com.petcare.caretaker.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Consumer-side copy of booking-service's event contract (only the JSON format is shared). */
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
