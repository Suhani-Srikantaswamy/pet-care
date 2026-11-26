package com.petcare.user.dto;

import com.petcare.user.entity.User;

import java.time.LocalDateTime;

/** Row of the admin "Users" table: account details plus how many pets the owner registered. */
public record UserSummary(Long id, String name, String email, String phone, String role,
                          long petCount, LocalDateTime joinedAt) {
    public static UserSummary from(User u, long petCount) {
        return new UserSummary(u.getId(), u.getName(), u.getEmail(), u.getPhone(), u.getRole().name(),
                petCount, u.getCreatedAt());
    }
}
