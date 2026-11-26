package com.petcare.notification.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.petcare.notification.event.BookingEvent;
import com.petcare.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class BookingEventListenerTest {

    @Test
    void listenerDelegatesToService() {
        NotificationService service = mock(NotificationService.class);
        BookingEventListener listener = new BookingEventListener(service);
        BookingEvent event = new BookingEvent("BOOKING_CREATED", 1L, 5L, 1L, null, 1L, null, null,
                null, 2, null, "CONFIRMED", null, null);

        listener.onBookingEvent(event);

        verify(service).handleBookingEvent(event);
    }

    @Test
    void jsonFromProducerIsDeserialisedDespiteForeignTypeHeader() {
        Jackson2JsonMessageConverter converter =
                new Jackson2JsonMessageConverter(new ObjectMapper().registerModule(new JavaTimeModule()));
        converter.setAlwaysConvertToInferredType(true);

        String json = """
                {"eventType":"BOOKING_CREATED","bookingId":7,"ownerId":5,"petId":1,"caretakerId":2,
                 "caretakerName":"Priya","serviceType":"PET_SITTING","startTime":"2030-01-15T10:00:00",
                 "hours":3,"totalPrice":750.00,"status":"CONFIRMED","occurredAt":"2030-01-01T09:00:00"}
                """;
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setHeader("__TypeId__", "com.petcare.booking.event.BookingEvent"); // producer's class
        props.setInferredArgumentType(BookingEvent.class);

        Object result = converter.fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), props));

        assertThat(result).isInstanceOf(BookingEvent.class);
        BookingEvent e = (BookingEvent) result;
        assertThat(e.bookingId()).isEqualTo(7L);
        assertThat(e.startTime().getHour()).isEqualTo(10);
    }
}
