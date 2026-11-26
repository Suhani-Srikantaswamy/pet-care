package com.petcare.user.config;

import com.petcare.user.entity.Role;
import com.petcare.user.entity.User;
import com.petcare.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Seeds a default admin account so caretakers can be managed in the demo. */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final PasswordEncoder encoder;

    public DataSeeder(UserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (!users.existsByEmail("admin@petcare.com")) {
            users.save(new User("Platform Admin", "admin@petcare.com",
                    encoder.encode("admin123"), "0000000000", Role.ADMIN));
            log.info("Seeded admin user admin@petcare.com / admin123");
        }
    }
}
