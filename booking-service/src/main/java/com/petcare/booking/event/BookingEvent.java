package com.petcare.booking.event;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** ASYNCHRONOUS event published to RabbitMQ (exchange petcare.booking.exchange). */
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
