package com.petcare.booking.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * SYNCHRONOUS cross-service call (HTTP/REST via OpenFeign).
 * "caretaker-service" is resolved through Eureka + Spring Cloud LoadBalancer.
 */
@FeignClient(name = "caretaker-service")
public interface CaretakerClient {

    @GetMapping("/caretakers/{id}/availability")
    CaretakerAvailability checkAvailability(@PathVariable("id") Long caretakerId);
}
