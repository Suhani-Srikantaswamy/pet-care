package com.petcare.booking.entity;

public enum BookingStatus {
    /** caretaker-service confirmed availability and price */
    CONFIRMED,
    /** caretaker-service was DOWN when booking was made - will be re-verified automatically */
    PENDING_VERIFICATION,
    /** re-verification found the caretaker unavailable */
    REJECTED,
    CANCELLED,
    COMPLETED
}
