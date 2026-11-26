package com.petcare.user.service;

import com.petcare.user.dto.UserSummary;
import com.petcare.user.exception.ApiException;
import com.petcare.user.repository.PetRepository;
import com.petcare.user.repository.UserRepository;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final PetRepository petRepository;

    public AdminService(UserRepository userRepository, PetRepository petRepository) {
        this.userRepository = userRepository;
        this.petRepository = petRepository;
    }

    /** Role comes from the JWT, validated and forwarded by the API gateway. */
    public static void requireAdmin(String role) {
        if (!"ADMIN".equals(role)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Only ADMIN users can view all users");
        }
    }

    public List<UserSummary> allUsers() {
        return userRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(u -> UserSummary.from(u, petRepository.countByOwnerId(u.getId())))
                .toList();
    }
}
