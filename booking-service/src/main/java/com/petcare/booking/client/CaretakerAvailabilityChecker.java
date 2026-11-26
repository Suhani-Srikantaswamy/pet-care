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
 * Wraps the Feign call in a Resilience4j circuit breaker.
 * <ul>
 *   <li>caretaker-service up   -> Optional.of(availability)</li>
 *   <li>caretaker-service down -> fallback returns Optional.empty() so booking-service keeps working
 *       (booking is stored as PENDING_VERIFICATION instead of failing).</li>
 * </ul>
 */
@Component
public class CaretakerAvailabilityChecker {

    private static final Logger log = LoggerFactory.getLogger(CaretakerAvailabilityChecker.class);

    private final CaretakerClient caretakerClient;

    public CaretakerAvailabilityChecker(CaretakerClient caretakerClient) {
        this.caretakerClient = caretakerClient;
    }

    @CircuitBreaker(name = "caretakerService", fallbackMethod = "fallback")
    public Optional<CaretakerAvailability> check(Long caretakerId) {
        return Optional.ofNullable(caretakerClient.checkAvailability(caretakerId));
    }

    @SuppressWarnings("unused")
    private Optional<CaretakerAvailability> fallback(Long caretakerId, Throwable t) {
        if (t instanceof FeignException.NotFound) {
            // A business error, not an outage: propagate it.
            throw new ApiException(HttpStatus.NOT_FOUND, "Caretaker not found: " + caretakerId);
        }
        log.warn("caretaker-service unavailable ({}), using fallback for caretaker {}",
                t.getClass().getSimpleName(), caretakerId);
        return Optional.empty();
    }
}
