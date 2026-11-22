package com.example.demo.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    @Test
    void updateUser_updatesRoleStatusAndPassword() {
        User target = new User("alice", User.Role.STUDENT, User.Status.ACTIVE, "old-hash");
        ReflectionTestUtils.setField(target, "id", 2L);
        when(userRepository.findById(2L)).thenReturn(Optional.of(target));
        when(passwordEncoder.encode("NewPass123!")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User updated = userService.updateUser(2L, 1L, User.Role.LECTURER, User.Status.LOCKED, "NewPass123!");

        assertEquals(User.Role.LECTURER, updated.getRole());
        assertEquals(User.Status.LOCKED, updated.getStatus());
        assertEquals("new-hash", updated.getPasswordHash());
        verify(passwordEncoder).encode("NewPass123!");
    }

    @Test
    void updateUser_preventsSelfLockOrDemote() {
        User admin = new User("admin", User.Role.ADMIN, User.Status.ACTIVE, "pw");
        ReflectionTestUtils.setField(admin, "id", 1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        ResponseStatusException lockEx = assertThrows(
                ResponseStatusException.class,
                () -> userService.updateUser(1L, 1L, null, User.Status.LOCKED, null)
        );
        assertEquals(HttpStatus.BAD_REQUEST, lockEx.getStatusCode());

        ResponseStatusException roleEx = assertThrows(
                ResponseStatusException.class,
                () -> userService.updateUser(1L, 1L, User.Role.STUDENT, null, null)
        );
        assertEquals(HttpStatus.BAD_REQUEST, roleEx.getStatusCode());
    }
}
