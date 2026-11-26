package com.petcare.user.dto;

import com.petcare.user.entity.User;

public record UserResponse(Long id, String name, String email, String phone, String role) {
    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole().name());
    }
}
