package com.petcare.caretaker.dto;

import java.math.BigDecimal;

/** Returned to booking-service on the synchronous availability check. */
public record AvailabilityResponse(Long caretakerId, String name, String serviceType,
                                   BigDecimal pricePerHour, boolean available) {
}
