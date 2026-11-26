package com.petcare.caretaker.controller;

import com.petcare.caretaker.dto.AvailabilityResponse;
import com.petcare.caretaker.dto.CaretakerRequest;
import com.petcare.caretaker.dto.CaretakerResponse;
import com.petcare.caretaker.entity.ServiceType;
import com.petcare.caretaker.exception.ApiException;
import com.petcare.caretaker.service.CaretakerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/caretakers")
public class CaretakerController {

    private final CaretakerService service;

    public CaretakerController(CaretakerService service) {
        this.service = service;
    }

    @GetMapping
    public List<CaretakerResponse> search(@RequestParam(required = false) ServiceType serviceType,
                                          @RequestParam(required = false) String city,
                                          @RequestParam(defaultValue = "false") boolean onlyAvailable) {
        return service.search(serviceType, city, onlyAvailable);
    }

    @GetMapping("/{id}")
    public CaretakerResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @GetMapping("/{id}/availability")
    public AvailabilityResponse availability(@PathVariable Long id) {
        return service.checkAvailability(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CaretakerResponse create(@RequestHeader(value = "X-User-Role", required = false) String role,
                                    @Valid @RequestBody CaretakerRequest request) {
        requireAdmin(role);
        return service.create(request);
    }

    @PutMapping("/{id}")
    public CaretakerResponse update(@RequestHeader(value = "X-User-Role", required = false) String role,
                                    @PathVariable Long id, @Valid @RequestBody CaretakerRequest request) {
        requireAdmin(role);
        return service.update(id, request);
    }

    @PatchMapping("/{id}/availability")
    public CaretakerResponse setAvailability(@RequestHeader(value = "X-User-Role", required = false) String role,
                                             @PathVariable Long id, @RequestParam boolean available) {
        requireAdmin(role);
        return service.setAvailability(id, available);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader(value = "X-User-Role", required = false) String role, @PathVariable Long id) {
        requireAdmin(role);
        service.delete(id);
    }

    /** Role comes from the JWT, validated and forwarded by the API gateway. */
    private void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only ADMIN users can manage caretakers");
        }
    }
}
