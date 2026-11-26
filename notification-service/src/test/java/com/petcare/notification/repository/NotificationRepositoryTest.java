package com.petcare.notification.repository;

import com.petcare.notification.entity.Notification;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class NotificationRepositoryTest {

    @Autowired
    private NotificationRepository repository;

    @Test
    void unreadAndOwnerQueries() {
        Notification a = repository.save(new Notification(1L, 10L, "BOOKING_CREATED", "a"));
        repository.save(new Notification(1L, 10L, "BOOKING_CANCELLED", "b"));
        repository.save(new Notification(2L, 11L, "BOOKING_CREATED", "c"));
        a.setReadFlag(true);
        repository.save(a);

        assertThat(repository.findByOwnerIdOrderByCreatedAtDesc(1L)).hasSize(2);
        assertThat(repository.findByOwnerIdAndReadFlagFalse(1L)).extracting(Notification::getMessage)
                .containsExactly("b");
        assertThat(repository.findByBookingId(10L)).hasSize(2);
        assertThat(repository.findByIdAndOwnerId(a.getId(), 2L)).isEmpty();
    }
}
