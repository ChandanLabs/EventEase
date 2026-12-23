package com.eventease.config;

import com.eventease.entity.User;
import com.eventease.enums.Role;
import com.eventease.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class DataSeeder implements CommandLineRunner {

    private static final String ADMIN_EMAIL    = "admin@eventease.com";
    private static final String ADMIN_NAME     = "EventEase Admin";

    private final UserRepository  userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminInitialPassword;

    public DataSeeder(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${ADMIN_INITIAL_PASSWORD:}") String adminInitialPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminInitialPassword = adminInitialPassword;
    }

    @Override
    public void run(String... args) {
        if (userRepository.existsByEmail(ADMIN_EMAIL)) {
            log.info("DataSeeder: Admin user already exists — skipping seed.");
            return;
        }

        if (adminInitialPassword.isBlank()) {
            log.info("DataSeeder: Admin user not seeded; set ADMIN_INITIAL_PASSWORD to create one.");
            return;
        }

        User admin = User.builder()
                .name(ADMIN_NAME)
                .email(ADMIN_EMAIL)
                .password(passwordEncoder.encode(adminInitialPassword))
                .role(Role.ADMIN)
                .build();

        userRepository.save(admin);
        log.info("DataSeeder: Initial ADMIN user created.");
    }
}
