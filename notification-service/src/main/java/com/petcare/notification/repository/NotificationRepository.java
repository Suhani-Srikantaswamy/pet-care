package com.petcare.notification.repository;

import com.petcare.notification.entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByOwnerIdOrderByCreatedAtDesc(Long ownerId);

    List<Notification> findByOwnerIdAndReadFlagFalse(Long ownerId);

    Optional<Notification> findByIdAndOwnerId(Long id, Long ownerId);

    List<Notification> findByBookingId(Long bookingId);
}
