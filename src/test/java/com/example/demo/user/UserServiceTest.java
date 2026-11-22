package com.example.demo.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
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

    @Test
    void importUsersCsv_createsMixedRolesSkipsDuplicatesAndReportsInvalidRoles() {
        when(userRepository.existsByUsername("existing.user")).thenReturn(true);
        when(userRepository.existsByUsername("stu.new")).thenReturn(false);
        when(userRepository.existsByUsername("dr.hung")).thenReturn(false);
        when(passwordEncoder.encode("Custom123")).thenReturn("hash-custom");
        when(passwordEncoder.encode("InitPass")).thenReturn("hash-default");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        String csv = "\uFEFFusername,password,role\r\n"
                + "existing.user,ignored,STUDENT\r\n"
                + "stu.new,Custom123,\r\n"
                + "dr.hung,,LECTURER\r\n"
                + "dr.hung,,LECTURER\r\n"
                + "bad.role,pw,SUPERUSER\r\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "users.csv",
                "text/csv",
                csv.getBytes(StandardCharsets.UTF_8)
        );

        UserService.ImportUsersResponseDto res =
                userService.importUsersCsv(file, "InitPass", User.Role.STUDENT);

        assertEquals(2, res.createdCount());
        assertEquals(2, res.skippedCount()); // existing.user + duplicate dr.hung
        assertEquals(1, res.errors().size());
        assertTrue(res.errors().get(0).contains("SUPERUSER"));
        verify(passwordEncoder).encode("Custom123");
        verify(passwordEncoder).encode("InitPass");
    }
}
