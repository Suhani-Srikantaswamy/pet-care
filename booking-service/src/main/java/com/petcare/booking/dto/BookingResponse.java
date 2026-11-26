package com.petcare.booking.dto;

import com.petcare.booking.entity.Booking;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record BookingResponse(Long id, Long ownerId, Long petId, String petName, Long caretakerId,
                              String caretakerName, String serviceType, LocalDateTime startTime,
                              LocalDateTime endTime, Integer hours, BigDecimal totalPrice, String status,
                              String notes, Integer reviewRating, String reviewComment,
                              LocalDateTime createdAt, String message) {

    public static BookingResponse from(Booking b, String message) {
        return new BookingResponse(b.getId(), b.getOwnerId(), b.getPetId(), b.getPetName(), b.getCaretakerId(),
                b.getCaretakerName(), b.getServiceType(), b.getStartTime(), b.getEndTime(), b.getHours(),
                b.getTotalPrice(), b.getStatus().name(), b.getNotes(), b.getReviewRating(), b.getReviewComment(),
                b.getCreatedAt(), message);
    }

    public static BookingResponse from(Booking b) {
        return from(b, null);
    }
}
