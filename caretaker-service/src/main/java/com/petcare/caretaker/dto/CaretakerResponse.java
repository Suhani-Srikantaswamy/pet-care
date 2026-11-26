package com.petcare.caretaker.dto;

import com.petcare.caretaker.entity.Caretaker;

import java.math.BigDecimal;

public record CaretakerResponse(Long id, String name, String serviceType, String city, BigDecimal pricePerHour,
                                Integer experienceYears, Double rating, int reviewCount, boolean available,
                                String bio) {
    public static CaretakerResponse from(Caretaker c) {
        return new CaretakerResponse(c.getId(), c.getName(), c.getServiceType().name(), c.getCity(),
                c.getPricePerHour(), c.getExperienceYears(), c.getRating(), c.getReviewCount(), c.isAvailable(), c.getBio());
    }
}
