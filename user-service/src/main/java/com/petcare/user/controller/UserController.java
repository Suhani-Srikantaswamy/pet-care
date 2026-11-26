package com.petcare.user.controller;

import com.petcare.user.dto.UserResponse;
import com.petcare.user.dto.UserSummary;
import com.petcare.user.service.AdminService;
import com.petcare.user.service.AuthService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/users")
public class UserController {

    private final AuthService authService;
    private final AdminService adminService;

    public UserController(AuthService authService, AdminService adminService) {
        this.authService = authService;
        this.adminService = adminService;
    }

    /** ADMIN only: every registered account with its number of pets. */
    @GetMapping
    public List<UserSummary> all(@RequestHeader(value = "X-User-Role", required = false) String role) {
        AdminService.requireAdmin(role);
        return adminService.allUsers();
    }

    /** X-User-Id is injected by the API gateway after it validated the JWT. */
    @GetMapping("/me")
    public UserResponse me(@RequestHeader("X-User-Id") Long userId) {
        return authService.getUser(userId);
    }

    @GetMapping("/{id}")
    public UserResponse byId(@PathVariable Long id) {
        return authService.getUser(id);
    }
}
