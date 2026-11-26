package com.petcare.user.repository;

import com.petcare.user.entity.Role;
import com.petcare.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void findByEmailAndExistsByEmail() {
        userRepository.save(new User("Ravi", "ravi@mail.com", "hash", "123", Role.OWNER));

        assertThat(userRepository.findByEmail("ravi@mail.com")).isPresent()
                .get().extracting(User::getCreatedAt).isNotNull();
        assertThat(userRepository.existsByEmail("ravi@mail.com")).isTrue();
        assertThat(userRepository.existsByEmail("nobody@mail.com")).isFalse();
    }
}
