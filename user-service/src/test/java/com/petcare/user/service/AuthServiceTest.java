package com.petcare.user.service;

import com.petcare.user.dto.AuthResponse;
import com.petcare.user.dto.LoginRequest;
import com.petcare.user.dto.RegisterRequest;
import com.petcare.user.dto.UserResponse;
import com.petcare.user.entity.Role;
import com.petcare.user.entity.User;
import com.petcare.user.exception.ApiException;
import com.petcare.user.repository.UserRepository;
import com.petcare.user.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private final JwtService jwtService = new JwtService("test-secret-key-that-is-at-least-32-bytes-long", 600);
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, encoder, jwtService);
    }

    @Test
    void registerHashesPasswordAndSavesOwner() {
        when(userRepository.existsByEmail("asha@mail.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        UserResponse res = authService.register(new RegisterRequest("Asha", "Asha@Mail.com", "secret1", "999"));

        assertThat(res.id()).isEqualTo(1L);
        assertThat(res.email()).isEqualTo("asha@mail.com");
        assertThat(res.role()).isEqualTo("OWNER");
        verify(userRepository).save(argThat(u -> !u.getPasswordHash().equals("secret1")
                && encoder.matches("secret1", u.getPasswordHash())));
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(userRepository.existsByEmail("asha@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(new RegisterRequest("Asha", "asha@mail.com", "secret1", null)))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginReturnsValidJwtWithUserClaims() {
        User user = new User("Asha", "asha@mail.com", encoder.encode("secret1"), null, Role.OWNER);
        user.setId(7L);
        when(userRepository.findByEmail("asha@mail.com")).thenReturn(Optional.of(user));

        AuthResponse res = authService.login(new LoginRequest("asha@mail.com", "secret1"));

        assertThat(res.tokenType()).isEqualTo("Bearer");
        var claims = jwtService.parse(res.token());
        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.get("role", String.class)).isEqualTo("OWNER");
    }

    @Test
    void loginFailsWithWrongPassword() {
        User user = new User("Asha", "asha@mail.com", encoder.encode("secret1"), null, Role.OWNER);
        when(userRepository.findByEmail("asha@mail.com")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.login(new LoginRequest("asha@mail.com", "wrong")))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Invalid");
    }
}
