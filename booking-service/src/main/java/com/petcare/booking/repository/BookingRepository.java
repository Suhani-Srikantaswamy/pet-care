package com.petcare.booking.repository;

import com.petcare.booking.entity.Booking;
import com.petcare.booking.entity.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;

import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByOwnerIdOrderByStartTimeDesc(Long ownerId);

    Optional<Booking> findByIdAndOwnerId(Long id, Long ownerId);

    List<Booking> findByStatus(BookingStatus status);

    List<Booking> findAllByOrderByCreatedAtDesc();

    List<Booking> findByCaretakerIdAndStatus(Long caretakerId, BookingStatus status);

    long countByOwnerId(Long ownerId);

    List<Booking> findByCaretakerIdAndReviewRatingIsNotNullOrderByReviewedAtDesc(Long caretakerId);

    /** true if the caretaker already has an active booking whose time range overlaps [start, end) */
    @Query("""
            select count(b) > 0 from Booking b
            where b.caretakerId = :caretakerId
              and b.status in :activeStatuses
              and b.startTime < :end
              and b.endTime > :start
            """)
    boolean existsOverlapping(@Param("caretakerId") Long caretakerId,
                              @Param("start") LocalDateTime start,
                              @Param("end") LocalDateTime end,
                              @Param("activeStatuses") Collection<BookingStatus> activeStatuses);
}
