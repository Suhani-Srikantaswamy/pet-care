package com.petcare.notification.messaging;

import com.petcare.notification.event.BookingEvent;
import com.petcare.notification.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/** ASYNCHRONOUS consumer of booking events published by booking-service. */
@Component
public class BookingEventListener {

    private static final Logger log = LoggerFactory.getLogger(BookingEventListener.class);

    private final NotificationService notificationService;

    public BookingEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @RabbitListener(queues = "${petcare.messaging.queue}")
    public void onBookingEvent(BookingEvent event) {
        log.info("Received {} for booking {}", event.eventType(), event.bookingId());
        notificationService.handleBookingEvent(event);
    }
}
