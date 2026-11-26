package com.petcare.booking.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record BookingRequest(
        @NotNull Long petId,
        @NotNull Long caretakerId,
        @NotNull @Future LocalDateTime startTime,
        @NotNull @Min(1) @Max(72) Integer hours,
        String notes) {
}
