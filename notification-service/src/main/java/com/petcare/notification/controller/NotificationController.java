package com.petcare.notification.controller;

import com.petcare.notification.dto.NotificationResponse;
import com.petcare.notification.service.NotificationService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<NotificationResponse> mine(@RequestHeader("X-User-Id") Long ownerId,
                                           @RequestParam(defaultValue = "false") boolean unreadOnly) {
        return service.forOwner(ownerId, unreadOnly);
    }

    @PatchMapping("/{id}/read")
    public NotificationResponse markRead(@RequestHeader("X-User-Id") Long ownerId, @PathVariable Long id) {
        return service.markRead(ownerId, id);
    }
}
