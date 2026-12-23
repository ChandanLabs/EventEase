package com.eventease.config;

import com.eventease.entity.User;
import com.eventease.enums.Role;
import com.eventease.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataSeederTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    void skipsAdminCreationWhenInitialPasswordIsNotConfigured() {
        DataSeeder seeder = new DataSeeder(userRepository, passwordEncoder, " ");

        seeder.run();

        verify(userRepository, never()).save(any(User.class));
        verify(passwordEncoder, never()).encode(any());
    }

    @Test
    void createsAdminUsingConfiguredInitialPassword() {
        String initialPassword = "a-unique-initial-admin-password";
        when(userRepository.existsByEmail("admin@eventease.com")).thenReturn(false);
        when(passwordEncoder.encode(initialPassword)).thenReturn("encoded-password");
        DataSeeder seeder = new DataSeeder(userRepository, passwordEncoder, initialPassword);

        seeder.run();

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertThat(userCaptor.getValue().getEmail()).isEqualTo("admin@eventease.com");
        assertThat(userCaptor.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(userCaptor.getValue().getPassword()).isEqualTo("encoded-password");
    }
}
