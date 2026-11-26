package com.petcare.booking.service;

import com.petcare.booking.client.CaretakerAvailability;
import com.petcare.booking.client.CaretakerAvailabilityChecker;
import com.petcare.booking.client.PetInfo;
import com.petcare.booking.client.PetOwnershipVerifier;
import com.petcare.booking.dto.BookingRequest;
import com.petcare.booking.dto.BookingResponse;
import com.petcare.booking.dto.ReviewRequest;
import com.petcare.booking.entity.Booking;
import com.petcare.booking.entity.BookingStatus;
import com.petcare.booking.exception.ApiException;
import com.petcare.booking.messaging.BookingEventPublisher;
import com.petcare.booking.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository repository;
    @Mock
    private CaretakerAvailabilityChecker checker;
    @Mock
    private PetOwnershipVerifier petVerifier;
    @Mock
    private BookingEventPublisher publisher;

    @InjectMocks
    private BookingService service;

    private final BookingRequest request =
            new BookingRequest(10L, 1L, LocalDateTime.now().plusDays(1), 3, "Feed twice");

    private void saveEchoesEntity() {
        when(repository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(100L);
            return b;
        });
    }

    private void petBelongsToOwner() {
        when(petVerifier.verify(5L, 10L)).thenReturn(Optional.of(new PetInfo(10L, 5L, "Bruno", "Dog")));
    }

    @Test
    void bookingForSomeoneElsesPetIsRejectedBeforeCallingCaretakerService() {
        when(petVerifier.verify(5L, 10L)).thenThrow(new ApiException(HttpStatus.BAD_REQUEST, "Pet 10 does not belong to you"));

        assertThatThrownBy(() -> service.create(5L, request))
                .isInstanceOf(ApiException.class).hasMessageContaining("does not belong");
        verifyNoInteractions(checker, publisher);
        verify(repository, never()).save(any());
    }

    @Test
    void bookingStillWorksWhenUserServiceIsDown() {
        when(petVerifier.verify(5L, 10L)).thenReturn(Optional.empty()); // circuit-breaker fallback
        when(checker.check(1L)).thenReturn(Optional.of(
                new CaretakerAvailability(1L, "Priya", "PET_SITTING", new BigDecimal("250"), true)));
        saveEchoesEntity();

        BookingResponse res = service.create(5L, request);

        assertThat(res.status()).isEqualTo("CONFIRMED");
        assertThat(res.petName()).isNull();
    }

    @Test
    void confirmedBookingWhenCaretakerAvailable() {
        petBelongsToOwner();
        when(checker.check(1L)).thenReturn(Optional.of(
                new CaretakerAvailability(1L, "Priya", "PET_SITTING", new BigDecimal("250"), true)));
        saveEchoesEntity();

        BookingResponse res = service.create(5L, request);

        assertThat(res.status()).isEqualTo("CONFIRMED");
        assertThat(res.totalPrice()).isEqualByComparingTo("750");
        assertThat(res.caretakerName()).isEqualTo("Priya");
        assertThat(res.petName()).isEqualTo("Bruno");
        verify(publisher).publish(eq("BOOKING_CREATED"), any(Booking.class));
    }

    @Test
    void conflictWhenCaretakerNotAvailable() {
        petBelongsToOwner();
        when(checker.check(1L)).thenReturn(Optional.of(
                new CaretakerAvailability(1L, "Priya", "PET_SITTING", new BigDecimal("250"), false)));

        assertThatThrownBy(() -> service.create(5L, request))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus()).isEqualTo(HttpStatus.CONFLICT);
        verify(repository, never()).save(any());
        verifyNoInteractions(publisher);
    }

    @Test
    void pendingBookingWhenCaretakerServiceIsDown() {
        petBelongsToOwner();
        when(checker.check(1L)).thenReturn(Optional.empty()); // circuit-breaker fallback
        saveEchoesEntity();

        BookingResponse res = service.create(5L, request);

        assertThat(res.status()).isEqualTo("PENDING_VERIFICATION");
        assertThat(res.totalPrice()).isNull();
        assertThat(res.message()).contains("temporarily unavailable");
        verify(publisher).publish(eq("BOOKING_CREATED"), any(Booking.class));
    }

    @Test
    void reverifyConfirmsPendingBookingWhenServiceRecovers() {
        Booking pending = new Booking(5L, 10L, 1L, LocalDateTime.now().plusDays(1), 2, null);
        pending.setId(7L);
        pending.setStatus(BookingStatus.PENDING_VERIFICATION);
        when(repository.findByStatus(BookingStatus.PENDING_VERIFICATION)).thenReturn(List.of(pending));
        when(checker.check(1L)).thenReturn(Optional.of(
                new CaretakerAvailability(1L, "Priya", "PET_SITTING", new BigDecimal("100"), true)));
        saveEchoesEntity();

        service.reverifyPendingBookings();

        assertThat(pending.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(pending.getTotalPrice()).isEqualByComparingTo("200");
        verify(publisher).publish("BOOKING_CONFIRMED", pending);
    }

    @Test
    void reverifyLeavesBookingPendingWhileServiceStillDown() {
        Booking pending = new Booking(5L, 10L, 1L, LocalDateTime.now().plusDays(1), 2, null);
        pending.setStatus(BookingStatus.PENDING_VERIFICATION);
        when(repository.findByStatus(BookingStatus.PENDING_VERIFICATION)).thenReturn(List.of(pending));
        when(checker.check(1L)).thenReturn(Optional.empty());

        service.reverifyPendingBookings();

        assertThat(pending.getStatus()).isEqualTo(BookingStatus.PENDING_VERIFICATION);
        verifyNoInteractions(publisher);
    }

    @Test
    void cancelPublishesEventAndRejectsDoubleCancel() {
        Booking b = new Booking(5L, 10L, 1L, LocalDateTime.now().plusDays(1), 2, null);
        b.setId(3L);
        b.setStatus(BookingStatus.CONFIRMED);
        when(repository.findByIdAndOwnerId(3L, 5L)).thenReturn(Optional.of(b));
        saveEchoesEntity();

        assertThat(service.cancel(5L, 3L).status()).isEqualTo("CANCELLED");
        verify(publisher).publish("BOOKING_CANCELLED", b);

        assertThatThrownBy(() -> service.cancel(5L, 3L)).isInstanceOf(ApiException.class);
    }

    @Test
    void overlappingTimeSlotIsRejectedWithoutCallingCaretakerService() {
        petBelongsToOwner();
        when(repository.existsOverlapping(eq(1L), any(), any(), any())).thenReturn(true);

        assertThatThrownBy(() -> service.create(5L, request))
                .isInstanceOf(ApiException.class).hasMessageContaining("already booked");
        verifyNoInteractions(checker, publisher);
    }

    private Booking bookingWithStatus(BookingStatus status) {
        Booking b = new Booking(5L, 10L, 1L, LocalDateTime.now().plusDays(1), 2, null);
        b.setId(3L);
        b.setCaretakerName("Priya");
        b.setStatus(status);
        when(repository.findByIdAndOwnerId(3L, 5L)).thenReturn(Optional.of(b));
        return b;
    }

    @Test
    void completeConfirmedBookingPublishesEvent() {
        Booking b = bookingWithStatus(BookingStatus.CONFIRMED);
        saveEchoesEntity();

        assertThat(service.complete(5L, 3L).status()).isEqualTo("COMPLETED");
        verify(publisher).publish("BOOKING_COMPLETED", b);
    }

    @Test
    void cannotCompletePendingBooking() {
        bookingWithStatus(BookingStatus.PENDING_VERIFICATION);
        assertThatThrownBy(() -> service.complete(5L, 3L)).isInstanceOf(ApiException.class);
    }

    @Test
    void reviewCompletedBookingOnceOnly() {
        Booking b = bookingWithStatus(BookingStatus.COMPLETED);
        saveEchoesEntity();

        BookingResponse res = service.review(5L, 3L, new ReviewRequest(5, "Lovely care"));

        assertThat(res.reviewRating()).isEqualTo(5);
        assertThat(b.getReviewedAt()).isNotNull();
        verify(publisher).publish("BOOKING_REVIEWED", b);
        assertThatThrownBy(() -> service.review(5L, 3L, new ReviewRequest(4, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("already been reviewed");
    }

    @Test
    void cannotReviewBookingThatIsNotCompleted() {
        bookingWithStatus(BookingStatus.CONFIRMED);
        assertThatThrownBy(() -> service.review(5L, 3L, new ReviewRequest(5, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("COMPLETED");
    }

    @Test
    void ownerCannotSeeSomeoneElsesBooking() {
        when(repository.findByIdAndOwnerId(3L, 99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(99L, 3L))
                .isInstanceOf(ApiException.class).hasMessageContaining("not found");
    }

    @Test
    void adminCanCancelAnyOwnersBookingAndOwnerIsNotified() {
        Booking b = new Booking(42L, 10L, 1L, LocalDateTime.now().plusDays(1), 2, null);
        b.setId(7L);
        b.setStatus(BookingStatus.PENDING_VERIFICATION);
        when(repository.findById(7L)).thenReturn(Optional.of(b));
        saveEchoesEntity();

        var res = service.adminCancel(7L);

        assertThat(res.status()).isEqualTo("CANCELLED");
        assertThat(res.message()).contains("admin");
        verify(publisher).publish("BOOKING_CANCELLED", b); // event carries ownerId 42 -> owner gets notified
    }

    @Test
    void adminCannotCancelCompletedBooking() {
        Booking b = new Booking(42L, 10L, 1L, LocalDateTime.now().plusDays(1), 2, null);
        b.setId(8L);
        b.setStatus(BookingStatus.COMPLETED);
        when(repository.findById(8L)).thenReturn(Optional.of(b));

        assertThatThrownBy(() -> service.adminCancel(8L)).isInstanceOf(ApiException.class)
                .hasMessageContaining("COMPLETED");
        verifyNoInteractions(publisher);
    }
}
