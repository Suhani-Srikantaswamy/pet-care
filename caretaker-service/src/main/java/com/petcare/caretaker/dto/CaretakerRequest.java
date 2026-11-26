package com.petcare.caretaker.dto;

import com.petcare.caretaker.entity.ServiceType;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CaretakerRequest(
        @NotBlank String name,
        @NotNull ServiceType serviceType,
        @NotBlank String city,
        @NotNull @DecimalMin("0.0") BigDecimal pricePerHour,
        @Min(0) Integer experienceYears,
        @DecimalMin("0.0") @DecimalMax("5.0") Double rating,
        String bio) {
}
