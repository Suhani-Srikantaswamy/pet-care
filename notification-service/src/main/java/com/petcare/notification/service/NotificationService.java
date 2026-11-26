package com.petcare.notification.service;

import com.petcare.notification.dto.NotificationResponse;
import com.petcare.notification.entity.Notification;
import com.petcare.notification.event.BookingEvent;
import com.petcare.notification.exception.ApiException;
import com.petcare.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    public Notification handleBookingEvent(BookingEvent e) {
        String when = e.startTime() == null ? "" : " on " + e.startTime().format(FMT);
        String pet = e.petName() == null ? "" : " for " + e.petName();
        String who = e.caretakerName() == null ? "caretaker #" + e.caretakerId() : e.caretakerName();
        String message = switch (e.eventType()) {
            case "BOOKING_CREATED" -> "PENDING_VERIFICATION".equals(e.status())
                    ? "Booking #" + e.bookingId() + pet + " received" + when + ". We are confirming the caretaker's availability."
                    : "Booking #" + e.bookingId() + pet + " confirmed with " + who + when + ". Total: Rs. " + e.totalPrice();
            case "BOOKING_CONFIRMED" -> "Good news! Booking #" + e.bookingId() + " is now confirmed with " + who
                    + when + ". Total: Rs. " + e.totalPrice();
            case "BOOKING_REJECTED" -> "Sorry, booking #" + e.bookingId() + " could not be confirmed - "
                    + who + " is not available.";
            case "BOOKING_COMPLETED" -> "Booking #" + e.bookingId() + " with " + who + " is complete."
                    + (e.petName() == null ? "" : " We hope " + e.petName() + " had a great time!")
                    + " Please leave a review.";
            case "BOOKING_REVIEWED" -> "Thanks for rating " + who + " " + e.rating() + "/5 for booking #"
                    + e.bookingId() + ".";
            case "BOOKING_CANCELLED" -> "Booking #" + e.bookingId() + " with " + who + " has been cancelled.";
            default -> "Update on booking #" + e.bookingId() + ": " + e.status();
        };
        Notification saved = repository.save(new Notification(e.ownerId(), e.bookingId(), e.eventType(), message));
        log.info("Notification {} stored for owner {}: {}", saved.getId(), e.ownerId(), message);
        return saved;
    }

    public List<NotificationResponse> forOwner(Long ownerId, boolean unreadOnly) {
        List<Notification> list = unreadOnly
                ? repository.findByOwnerIdAndReadFlagFalse(ownerId)
                : repository.findByOwnerIdOrderByCreatedAtDesc(ownerId);
        return list.stream().map(NotificationResponse::from).toList();
    }

    public NotificationResponse markRead(Long ownerId, Long id) {
        Notification n = repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Notification not found: " + id));
        n.setReadFlag(true);
        return NotificationResponse.from(repository.save(n));
    }
}
