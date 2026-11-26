package com.petcare.caretaker.messaging;

import com.petcare.caretaker.dto.CaretakerResponse;
import com.petcare.caretaker.event.BookingEvent;
import com.petcare.caretaker.exception.ApiException;
import com.petcare.caretaker.service.CaretakerService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class ReviewEventListenerTest {

    private final CaretakerService service = mock(CaretakerService.class);
    private final ReviewEventListener listener = new ReviewEventListener(service);

    private BookingEvent event(String type, Integer rating) {
        return new BookingEvent(type, 1L, 5L, 2L, "Bruno", 7L, "Priya", "PET_SITTING",
                null, 2, BigDecimal.TEN, "COMPLETED", null, rating);
    }

    @Test
    void reviewEventUpdatesRating() {
        when(service.applyReview(7L, 4)).thenReturn(
                new CaretakerResponse(7L, "Priya", "PET_SITTING", "Bangalore", BigDecimal.TEN, 3, 4.5, 10, true, null));

        listener.onReview(event("BOOKING_REVIEWED", 4));

        verify(service).applyReview(7L, 4);
    }

    @Test
    void otherEventsAreIgnored() {
        listener.onReview(event("BOOKING_CREATED", null));
        verifyNoInteractions(service);
    }

    @Test
    void unknownCaretakerDoesNotThrow() {
        when(service.applyReview(anyLong(), anyInt())).thenThrow(new ApiException(HttpStatus.NOT_FOUND, "x"));
        assertThatCode(() -> listener.onReview(event("BOOKING_REVIEWED", 5))).doesNotThrowAnyException();
    }
}
