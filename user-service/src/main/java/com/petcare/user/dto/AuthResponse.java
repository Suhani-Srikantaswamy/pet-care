package com.petcare.user.dto;

public record AuthResponse(String token, String tokenType, long expiresInSeconds, UserResponse user) {
}
