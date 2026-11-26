package com.petcare.booking.client;

import com.petcare.booking.exception.ApiException;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Verifies that the pet belongs to the owner making the booking.
 * <ul>
 *   <li>pet found          -> Optional.of(pet)</li>
 *   <li>404 from user-service -> 400 "pet not found for this owner"</li>
 *   <li>user-service down  -> fallback Optional.empty(): booking continues, check is skipped and logged</li>
 * </ul>
 */
@Component
public class PetOwnershipVerifier {

    private static final Logger log = LoggerFactory.getLogger(PetOwnershipVerifier.class);

    private final UserClient userClient;

    public PetOwnershipVerifier(UserClient userClient) {
        this.userClient = userClient;
    }

    @CircuitBreaker(name = "userService", fallbackMethod = "fallback")
    public Optional<PetInfo> verify(Long ownerId, Long petId) {
        return Optional.ofNullable(userClient.getPet(ownerId, petId));
    }

    @SuppressWarnings("unused")
    private Optional<PetInfo> fallback(Long ownerId, Long petId, Throwable t) {
        if (t instanceof FeignException.NotFound) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Pet " + petId + " does not exist or does not belong to you");
        }
        log.warn("user-service unavailable ({}), skipping ownership check of pet {}", t.getClass().getSimpleName(), petId);
        return Optional.empty();
    }
}
