package com.example.demo.user;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.courseUser.CourseUserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;
    private final CourseUserRepository courseUserRepository;

    public UserController(UserService userService, CourseUserRepository courseUserRepository) {
        this.userService = userService;
        this.courseUserRepository = courseUserRepository;
    }

    /**
     * Slim projection: never serialize the JPA entity (it pulls in assignments,
     * submissions, course memberships and grading runs -> huge, lazily-loaded JSON).
     */
    @GetMapping
    public List<UserSummary> getUsers() {
        Map<Long, Long> courseCounts = new HashMap<>();
        for (Object[] row : courseUserRepository.countCoursesByUser()) {
            courseCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return userService.getAllUsers().stream()
                .map(u -> UserSummary.fromEntity(u, courseCounts.getOrDefault(u.getId(), 0L)))
                .toList();
    }

    @PostMapping
    public UserSummary createUser(@RequestBody CreateUserRequest request) {
        User created = userService.createUser(
            request.username(),
            request.role(),
            request.passwordHash()
        );
        return UserSummary.fromEntity(created, 0L);
    }

    @PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public UserService.ImportUsersResponseDto importUsers(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "defaultPassword", required = false) String defaultPassword,
            @RequestParam(value = "defaultRole", required = false) User.Role defaultRole) {
        return userService.importUsersCsv(file, defaultPassword, defaultRole);
    }

    @PatchMapping("/{userId}")
    public UserSummary updateUser(
            @PathVariable Long userId,
            @RequestBody UpdateUserRequest request,
            @AuthenticationPrincipal CustomUserPrincipal principal) {
        Long actorId = principal != null ? principal.getId() : null;
        User updated = userService.updateUser(
                userId,
                actorId,
                request.role(),
                request.status(),
                request.password()
        );
        long count = courseUserRepository.countCoursesByUser().stream()
                .filter(row -> ((Number) row[0]).longValue() == userId)
                .mapToLong(row -> ((Number) row[1]).longValue())
                .findFirst()
                .orElse(0L);
        return UserSummary.fromEntity(updated, count);
    }

    public record UserSummary(Long id, String username, User.Role role, User.Status status, long courseCount) {
        public static UserSummary fromEntity(User user, long courseCount) {
            return new UserSummary(user.getId(), user.getUsername(), user.getRole(), user.getStatus(), courseCount);
        }
    }

    public record CreateUserRequest(
        String username,
        User.Role role,
        String passwordHash
    ) {}

    public record UpdateUserRequest(
        User.Role role,
        User.Status status,
        String password
    ) {}
}