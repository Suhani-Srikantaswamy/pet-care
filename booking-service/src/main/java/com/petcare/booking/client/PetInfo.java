package com.petcare.booking.client;

/** Response of user-service GET /pets/{id} (only the fields booking-service needs). */
public record PetInfo(Long id, Long ownerId, String name, String species) {
}
