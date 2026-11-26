package com.petcare.booking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * Synchronous call to user-service: user-service only returns the pet if it belongs
 * to the owner in X-User-Id, so a 404 means "not your pet".
 */
@FeignClient(name = "user-service")
public interface UserClient {

    @GetMapping("/pets/{id}")
    PetInfo getPet(@RequestHeader("X-User-Id") Long ownerId, @PathVariable("id") Long petId);
}
