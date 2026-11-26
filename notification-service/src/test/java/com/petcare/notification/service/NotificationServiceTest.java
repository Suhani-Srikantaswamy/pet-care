package com.petcare.notification.service;

import com.petcare.notification.entity.Notification;
import com.petcare.notification.event.BookingEvent;
import com.petcare.notification.exception.ApiException;
import com.petcare.notification.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationRepository repository;

    @InjectMocks
    private NotificationService service;

    private BookingEvent event(String type, String status) {
        return new BookingEvent(type, 42L, 5L, 1L, "Bruno", 1L, "Priya", "PET_SITTING",
                LocalDateTime.of(2030, 1, 15, 10, 0), 3, new BigDecimal("750"), status, LocalDateTime.now(), 4);
    }

    @Test
    void confirmedBookingCreatesConfirmationMessage() {
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Notification n = service.handleBookingEvent(event("BOOKING_CREATED", "CONFIRMED"));

        assertThat(n.getOwnerId()).isEqualTo(5L);
        assertThat(n.getMessage()).contains("#42 for Bruno confirmed with Priya").contains("750").contains("15 Jan 2030");
    }

    @Test
    void pendingBookingCreatesPendingMessage() {
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Notification n = service.handleBookingEvent(event("BOOKING_CREATED", "PENDING_VERIFICATION"));

        assertThat(n.getMessage()).contains("confirming the caretaker's availability");
    }

    @Test
    void cancelledBookingMessage() {
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        Notification n = service.handleBookingEvent(event("BOOKING_CANCELLED", "CANCELLED"));

        assertThat(n.getType()).isEqualTo("BOOKING_CANCELLED");
        assertThat(n.getMessage()).contains("cancelled");
    }

    @Test
    void completedAndReviewedMessages() {
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.handleBookingEvent(event("BOOKING_COMPLETED", "COMPLETED")).getMessage())
                .contains("is complete").contains("Bruno had a great time").contains("leave a review");
        assertThat(service.handleBookingEvent(event("BOOKING_REVIEWED", "COMPLETED")).getMessage())
                .isEqualTo("Thanks for rating Priya 4/5 for booking #42.");
    }

    @Test
    void markReadOfOtherOwnersNotificationFails() {
        when(repository.findByIdAndOwnerId(1L, 99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.markRead(99L, 1L)).isInstanceOf(ApiException.class);
    }
}
