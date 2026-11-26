package com.petcare.booking.dto;

import com.petcare.booking.entity.Booking;

import java.time.LocalDateTime;

/** Public view of a review (no owner details). */
public record ReviewResponse(Long bookingId, Long caretakerId, String petName, String serviceType,
                             Integer rating, String comment, LocalDateTime reviewedAt) {
    public static ReviewResponse from(Booking b) {
        return new ReviewResponse(b.getId(), b.getCaretakerId(), b.getPetName(), b.getServiceType(),
                b.getReviewRating(), b.getReviewComment(), b.getReviewedAt());
    }
}
