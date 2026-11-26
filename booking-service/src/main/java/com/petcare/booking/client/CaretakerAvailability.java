package com.petcare.booking.client;

import java.math.BigDecimal;

/** Response of caretaker-service GET /caretakers/{id}/availability */
public record CaretakerAvailability(Long caretakerId, String name, String serviceType,
                                    BigDecimal pricePerHour, boolean available) {
}
