package com.petcare.booking.service;

import com.petcare.booking.client.CaretakerAvailability;
import com.petcare.booking.client.CaretakerAvailabilityChecker;
import com.petcare.booking.client.PetInfo;
import com.petcare.booking.client.PetOwnershipVerifier;
import com.petcare.booking.dto.BookingRequest;
import com.petcare.booking.dto.BookingResponse;
import com.petcare.booking.dto.ReviewRequest;
import com.petcare.booking.dto.ReviewResponse;
import com.petcare.booking.entity.Booking;
import com.petcare.booking.entity.BookingStatus;
import com.petcare.booking.exception.ApiException;
import com.petcare.booking.messaging.BookingEventPublisher;
import com.petcare.booking.repository.BookingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);

    /** bookings that occupy the caretaker's time slot */
    static final List<BookingStatus> ACTIVE = List.of(BookingStatus.CONFIRMED, BookingStatus.PENDING_VERIFICATION);

    private final BookingRepository repository;
    private final CaretakerAvailabilityChecker caretakerChecker;
    private final PetOwnershipVerifier petVerifier;
    private final BookingEventPublisher publisher;

    public BookingService(BookingRepository repository, CaretakerAvailabilityChecker caretakerChecker,
                          PetOwnershipVerifier petVerifier, BookingEventPublisher publisher) {
        this.repository = repository;
        this.caretakerChecker = caretakerChecker;
        this.petVerifier = petVerifier;
        this.publisher = publisher;
    }

    @Transactional
    public BookingResponse create(Long ownerId, BookingRequest req) {
        Booking booking = new Booking(ownerId, req.petId(), req.caretakerId(), req.startTime(), req.hours(),
                req.notes());

        // 1a) SYNCHRONOUS call to user-service: the pet must belong to this owner
        petVerifier.verify(ownerId, req.petId()).map(PetInfo::name).ifPresent(booking::setPetName);

        // local rule (own database): no double-booking of a caretaker's time slot
        if (repository.existsOverlapping(req.caretakerId(), booking.getStartTime(), booking.getEndTime(), ACTIVE)) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "This caretaker is already booked between " + booking.getStartTime() + " and " + booking.getEndTime());
        }

        // 1b) SYNCHRONOUS call to caretaker-service (protected by circuit breaker)
        Optional<CaretakerAvailability> check = caretakerChecker.check(req.caretakerId());
        String message;
        if (check.isPresent()) {
            CaretakerAvailability c = check.get();
            if (!c.available()) {
                throw new ApiException(HttpStatus.CONFLICT, "Caretaker " + c.name() + " is not available");
            }
            applyCaretaker(booking, c);
            booking.setStatus(BookingStatus.CONFIRMED);
            message = "Booking confirmed with " + c.name();
        } else {
            booking.setStatus(BookingStatus.PENDING_VERIFICATION);
            message = "Caretaker service is temporarily unavailable. Your booking was accepted and will be "
                    + "verified automatically once it is back.";
        }
        Booking saved = repository.save(booking);

        // 2) ASYNCHRONOUS event -> RabbitMQ -> notification-service
        publisher.publish("BOOKING_CREATED", saved);
        return BookingResponse.from(saved, message);
    }

    public List<BookingResponse> myBookings(Long ownerId) {
        return repository.findByOwnerIdOrderByStartTimeDesc(ownerId).stream().map(BookingResponse::from).toList();
    }

    public BookingResponse get(Long ownerId, Long id) {
        return BookingResponse.from(find(ownerId, id));
    }

    @Transactional
    public BookingResponse cancel(Long ownerId, Long id) {
        return doCancel(find(ownerId, id), "Booking cancelled");
    }

    /* ---------- ADMIN ---------- */

    /** Every booking on the platform, newest first (admin dashboard). */
    public List<BookingResponse> allBookings() {
        return repository.findAllByOrderByCreatedAtDesc().stream().map(BookingResponse::from).toList();
    }

    /** Admin can cancel any booking (e.g. the caretaker dropped out); the owner is notified via the event. */
    @Transactional
    public BookingResponse adminCancel(Long id) {
        Booking b = repository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found: " + id));
        return doCancel(b, "Booking cancelled by admin");
    }

    private BookingResponse doCancel(Booking b, String message) {
        if (b.getStatus() == BookingStatus.CANCELLED || b.getStatus() == BookingStatus.COMPLETED
                || b.getStatus() == BookingStatus.REJECTED) {
            throw new ApiException(HttpStatus.CONFLICT, "Booking is already " + b.getStatus());
        }
        b.setStatus(BookingStatus.CANCELLED);
        Booking saved = repository.save(b);
        publisher.publish("BOOKING_CANCELLED", saved);
        return BookingResponse.from(saved, message);
    }

    /** The service was delivered - the owner can now leave a review. */
    @Transactional
    public BookingResponse complete(Long ownerId, Long id) {
        Booking b = find(ownerId, id);
        if (b.getStatus() != BookingStatus.CONFIRMED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only CONFIRMED bookings can be completed (current: " + b.getStatus() + ")");
        }
        b.setStatus(BookingStatus.COMPLETED);
        Booking saved = repository.save(b);
        publisher.publish("BOOKING_COMPLETED", saved);
        return BookingResponse.from(saved, "Booking completed - you can now rate " + b.getCaretakerName());
    }

    /**
     * Stores the review and publishes BOOKING_REVIEWED. caretaker-service consumes that event
     * asynchronously to update the caretaker's average rating.
     */
    @Transactional
    public BookingResponse review(Long ownerId, Long id, ReviewRequest req) {
        Booking b = find(ownerId, id);
        if (b.getStatus() != BookingStatus.COMPLETED) {
            throw new ApiException(HttpStatus.CONFLICT, "Only COMPLETED bookings can be reviewed");
        }
        if (b.getReviewRating() != null) {
            throw new ApiException(HttpStatus.CONFLICT, "This booking has already been reviewed");
        }
        b.review(req.rating(), req.comment());
        Booking saved = repository.save(b);
        publisher.publish("BOOKING_REVIEWED", saved);
        return BookingResponse.from(saved, "Thanks for your review!");
    }

    public List<ReviewResponse> reviewsForCaretaker(Long caretakerId) {
        return repository.findByCaretakerIdAndReviewRatingIsNotNullOrderByReviewedAtDesc(caretakerId).stream()
                .map(ReviewResponse::from).toList();
    }

    /**
     * Self-healing: bookings taken while caretaker-service was down are re-verified
     * periodically. When it comes back they become CONFIRMED (or REJECTED) and an event is sent.
     */
    @Scheduled(fixedDelayString = "${petcare.pending-recheck-ms:20000}")
    @Transactional
    public void reverifyPendingBookings() {
        List<Booking> pending = repository.findByStatus(BookingStatus.PENDING_VERIFICATION);
        for (Booking b : pending) {
            Optional<CaretakerAvailability> check;
            try {
                check = caretakerChecker.check(b.getCaretakerId());
            } catch (ApiException notFound) {
                check = Optional.of(new CaretakerAvailability(b.getCaretakerId(), null, null, null, false));
            }
            if (check.isEmpty()) {
                return; // still down - try again next round
            }
            CaretakerAvailability c = check.get();
            if (c.available()) {
                applyCaretaker(b, c);
                b.setStatus(BookingStatus.CONFIRMED);
                publisher.publish("BOOKING_CONFIRMED", repository.save(b));
            } else {
                b.setStatus(BookingStatus.REJECTED);
                publisher.publish("BOOKING_REJECTED", repository.save(b));
            }
            log.info("Re-verified booking {} -> {}", b.getId(), b.getStatus());
        }
    }

    private void applyCaretaker(Booking booking, CaretakerAvailability c) {
        booking.setCaretakerName(c.name());
        booking.setServiceType(c.serviceType());
        booking.setTotalPrice(c.pricePerHour().multiply(BigDecimal.valueOf(booking.getHours())));
    }

    private Booking find(Long ownerId, Long id) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Booking not found: " + id));
    }
}
