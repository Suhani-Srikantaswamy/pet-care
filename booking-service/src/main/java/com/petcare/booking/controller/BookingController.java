package com.petcare.booking.controller;

import com.petcare.booking.dto.BookingRequest;
import com.petcare.booking.dto.BookingResponse;
import com.petcare.booking.dto.ReviewRequest;
import com.petcare.booking.dto.ReviewResponse;
import com.petcare.booking.exception.ApiException;
import com.petcare.booking.service.BookingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/bookings")
public class BookingController {

    private final BookingService service;

    public BookingController(BookingService service) {
        this.service = service;
    }

    /** 201 when confirmed, 202 when accepted but pending (caretaker-service down). */
    @PostMapping
    public ResponseEntity<BookingResponse> create(@RequestHeader("X-User-Id") Long ownerId,
                                                  @Valid @RequestBody BookingRequest request) {
        BookingResponse res = service.create(ownerId, request);
        int status = "PENDING_VERIFICATION".equals(res.status()) ? 202 : 201;
        return ResponseEntity.status(status).body(res);
    }

    @GetMapping
    public List<BookingResponse> mine(@RequestHeader("X-User-Id") Long ownerId) {
        return service.myBookings(ownerId);
    }

    @GetMapping("/{id}")
    public BookingResponse get(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id) {
        return service.get(ownerId, id);
    }

    @PatchMapping("/{id}/complete")
    public BookingResponse complete(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id) {
        return service.complete(ownerId, id);
    }

    @PostMapping("/{id}/review")
    public BookingResponse review(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id,
                                  @Valid @RequestBody ReviewRequest request) {
        return service.review(ownerId, id, request);
    }

    /** Reviews of a caretaker (shown on the caretaker's card). */
    @GetMapping("/reviews/caretaker/{caretakerId}")
    public List<ReviewResponse> caretakerReviews(@PathVariable Long caretakerId) {
        return service.reviewsForCaretaker(caretakerId);
    }

    @PatchMapping("/{id}/cancel")
    public BookingResponse cancel(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id) {
        return service.cancel(ownerId, id);
    }

    /* ---------- ADMIN (role comes from the JWT, forwarded by the gateway) ---------- */

    @GetMapping("/admin")
    public List<BookingResponse> all(@RequestHeader(value = "X-User-Role", required = false) String role) {
        requireAdmin(role);
        return service.allBookings();
    }

    @PatchMapping("/admin/{id}/cancel")
    public BookingResponse adminCancel(@RequestHeader(value = "X-User-Role", required = false) String role,
                                       @PathVariable Long id) {
        requireAdmin(role);
        return service.adminCancel(id);
    }

    private void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only ADMIN users can manage all bookings");
        }
    }
}
