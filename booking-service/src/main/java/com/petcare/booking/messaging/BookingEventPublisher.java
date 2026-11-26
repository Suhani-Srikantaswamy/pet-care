package com.petcare.booking.messaging;

import com.petcare.booking.entity.Booking;
import com.petcare.booking.event.BookingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Fire-and-forget publishing: booking-service does not wait for (or even know about)
 * notification-service. If the broker itself is unreachable the booking still succeeds.
 */
@Component
public class BookingEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(BookingEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final String exchange;

    public BookingEventPublisher(RabbitTemplate rabbitTemplate,
                                 @Value("${petcare.messaging.exchange}") String exchange) {
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
    }

    /** @param eventType e.g. BOOKING_CREATED -> routing key "booking.created" */
    public void publish(String eventType, Booking b) {
        BookingEvent event = new BookingEvent(eventType, b.getId(), b.getOwnerId(), b.getPetId(), b.getPetName(),
                b.getCaretakerId(), b.getCaretakerName(), b.getServiceType(), b.getStartTime(), b.getHours(),
                b.getTotalPrice(), b.getStatus().name(), LocalDateTime.now(), b.getReviewRating());
        String routingKey = eventType.toLowerCase().replace("_", ".");
        try {
            rabbitTemplate.convertAndSend(exchange, routingKey, event);
            log.info("Published {} for booking {} (routing key {})", eventType, b.getId(), routingKey);
        } catch (AmqpException ex) {
            log.error("Could not publish {} for booking {}: {}", eventType, b.getId(), ex.getMessage());
        }
    }
}
