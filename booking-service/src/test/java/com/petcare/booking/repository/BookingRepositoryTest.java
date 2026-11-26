package com.petcare.booking.repository;

import com.petcare.booking.entity.Booking;
import com.petcare.booking.entity.BookingStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BookingRepositoryTest {

    @Autowired
    private BookingRepository repository;

    private Booking booking(Long owner, BookingStatus status, int daysAhead) {
        Booking b = new Booking(owner, 1L, 1L, LocalDateTime.now().plusDays(daysAhead), 2, null);
        b.setStatus(status);
        return repository.save(b);
    }

    @Test
    void ownerBookingsAreNewestFirst() {
        booking(1L, BookingStatus.CONFIRMED, 1);
        booking(1L, BookingStatus.CONFIRMED, 5);
        booking(2L, BookingStatus.CONFIRMED, 3);

        var list = repository.findByOwnerIdOrderByStartTimeDesc(1L);
        assertThat(list).hasSize(2);
        assertThat(list.get(0).getStartTime()).isAfter(list.get(1).getStartTime());
        assertThat(repository.countByOwnerId(1L)).isEqualTo(2);
    }

    @Test
    void findByStatusReturnsPendingOnly() {
        booking(1L, BookingStatus.PENDING_VERIFICATION, 1);
        booking(1L, BookingStatus.CONFIRMED, 1);

        assertThat(repository.findByStatus(BookingStatus.PENDING_VERIFICATION)).hasSize(1);
    }

    @Test
    void overlapDetectionOnlyCountsActiveBookingsOfSameCaretaker() {
        LocalDateTime t = LocalDateTime.now().plusDays(2).withNano(0);
        Booking existing = new Booking(1L, 1L, 7L, t, 3, null);        // 7 caretaker, [t, t+3h)
        existing.setStatus(BookingStatus.CONFIRMED);
        repository.save(existing);
        Booking cancelled = new Booking(1L, 1L, 7L, t.plusHours(5), 2, null);
        cancelled.setStatus(BookingStatus.CANCELLED);
        repository.save(cancelled);
        var active = java.util.List.of(BookingStatus.CONFIRMED, BookingStatus.PENDING_VERIFICATION);

        assertThat(repository.existsOverlapping(7L, t.plusHours(2), t.plusHours(4), active)).isTrue();  // overlaps
        assertThat(repository.existsOverlapping(7L, t.plusHours(3), t.plusHours(4), active)).isFalse(); // back-to-back
        assertThat(repository.existsOverlapping(7L, t.plusHours(5), t.plusHours(6), active)).isFalse(); // only cancelled
        assertThat(repository.existsOverlapping(8L, t, t.plusHours(1), active)).isFalse();              // other caretaker
    }

    @Test
    void timestampsArePopulatedOnPersist() {
        Booking b = booking(1L, BookingStatus.CONFIRMED, 1);
        assertThat(b.getCreatedAt()).isNotNull();
        assertThat(b.getUpdatedAt()).isNotNull();
    }
}
