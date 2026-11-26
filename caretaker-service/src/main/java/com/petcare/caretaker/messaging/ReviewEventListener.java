package com.petcare.caretaker.messaging;

import com.petcare.caretaker.event.BookingEvent;
import com.petcare.caretaker.exception.ApiException;
import com.petcare.caretaker.service.CaretakerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** ASYNCHRONOUS consumer: a new review from booking-service updates the caretaker's rating. */
@Component
public class ReviewEventListener {

    private static final Logger log = LoggerFactory.getLogger(ReviewEventListener.class);

    private final CaretakerService caretakerService;

    public ReviewEventListener(CaretakerService caretakerService) {
        this.caretakerService = caretakerService;
    }

    @RabbitListener(queues = "${petcare.messaging.review-queue}")
    public void onReview(BookingEvent event) {
        if (!"BOOKING_REVIEWED".equals(event.eventType()) || event.rating() == null) {
            return;
        }
        try {
            var updated = caretakerService.applyReview(event.caretakerId(), event.rating());
            log.info("Caretaker {} rated {} stars (booking {}) -> new rating {} from {} reviews",
                    event.caretakerId(), event.rating(), event.bookingId(), updated.rating(), updated.reviewCount());
        } catch (ApiException e) {
            log.warn("Ignoring review for unknown caretaker {}", event.caretakerId()); // don't retry forever
        }
    }
}
