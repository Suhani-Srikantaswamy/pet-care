package com.petcare.caretaker.service;

import com.petcare.caretaker.dto.AvailabilityResponse;
import com.petcare.caretaker.dto.CaretakerRequest;
import com.petcare.caretaker.dto.CaretakerResponse;
import com.petcare.caretaker.entity.Caretaker;
import com.petcare.caretaker.entity.ServiceType;
import com.petcare.caretaker.exception.ApiException;
import com.petcare.caretaker.repository.CaretakerRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CaretakerService {

    private final CaretakerRepository repository;

    public CaretakerService(CaretakerRepository repository) {
        this.repository = repository;
    }

    public List<CaretakerResponse> search(ServiceType serviceType, String city, boolean onlyAvailable) {
        return repository.search(serviceType, city, onlyAvailable).stream().map(CaretakerResponse::from).toList();
    }

    public CaretakerResponse get(Long id) {
        return CaretakerResponse.from(find(id));
    }

    public CaretakerResponse create(CaretakerRequest req) {
        Caretaker c = new Caretaker(req.name(), req.serviceType(), req.city(), req.pricePerHour(),
                req.experienceYears(), req.rating() == null ? 0.0 : req.rating(), true, req.bio());
        return CaretakerResponse.from(repository.save(c));
    }

    /** Admin edit of the profile. Rating and review count are NOT editable - only real reviews change them. */
    public CaretakerResponse update(Long id, CaretakerRequest req) {
        Caretaker c = find(id);
        c.setName(req.name());
        c.setServiceType(req.serviceType());
        c.setCity(req.city());
        c.setPricePerHour(req.pricePerHour());
        c.setExperienceYears(req.experienceYears());
        c.setBio(req.bio());
        return CaretakerResponse.from(repository.save(c));
    }

    public CaretakerResponse setAvailability(Long id, boolean available) {
        Caretaker c = find(id);
        c.setAvailable(available);
        return CaretakerResponse.from(repository.save(c));
    }

    /** Endpoint used by booking-service (synchronous cross-service call). */
    public AvailabilityResponse checkAvailability(Long id) {
        Caretaker c = find(id);
        return new AvailabilityResponse(c.getId(), c.getName(), c.getServiceType().name(),
                c.getPricePerHour(), c.isAvailable());
    }

    /**
     * Called asynchronously when booking-service publishes BOOKING_REVIEWED:
     * recalculates the running average rating.
     */
    public CaretakerResponse applyReview(Long caretakerId, int stars) {
        Caretaker c = find(caretakerId);
        int count = c.getReviewCount();
        double current = c.getRating() == null ? 0.0 : c.getRating();
        double updated = (current * count + stars) / (count + 1);
        c.setRating(Math.round(updated * 10.0) / 10.0);
        c.setReviewCount(count + 1);
        return CaretakerResponse.from(repository.save(c));
    }

    public void delete(Long id) {
        repository.delete(find(id));
    }

    private Caretaker find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Caretaker not found: " + id));
    }
}
