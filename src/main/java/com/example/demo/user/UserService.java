package com.example.demo.user;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserService {
    private static final String DEFAULT_IMPORT_PASSWORD = "student123";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User createUser(
        String username,
        User.Role role,
        String password
    ) {
        if (userRepository.existsByUsername(username)) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Username already exists"
            );
        }
        String encodedPassword = passwordEncoder.encode(password);
        User user = new User(
            username,
            role,
            User.Status.ACTIVE,
            encodedPassword
        );
        return userRepository.save(user);
    }

    @Transactional
    public User updateUser(
        Long targetUserId,
        Long actorUserId,
        User.Role role,
        User.Status status,
        String newPassword
    ) {
        User user = userRepository.findById(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

        boolean isSelf = actorUserId != null && actorUserId.equals(targetUserId);
        if (isSelf && status == User.Status.LOCKED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot lock your own account.");
        }
        if (isSelf && role != null && role != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot remove your own ADMIN role.");
        }

        if (role != null) {
            user.setRole(role);
        }
        if (status != null) {
            user.setStatus(status);
        }
        if (newPassword != null && !newPassword.isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(newPassword));
        }
        return userRepository.save(user);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    /**
     * Bulk-creates users from a 1-, 2-, or 3-column CSV (username[,password[,role]]).
     * Existing usernames are skipped without modifying them.
     */
    @Transactional
    public ImportUsersResponseDto importUsersCsv(
            MultipartFile file,
            String defaultPassword,
            User.Role defaultRole) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV file is required.");
        }

        String fallbackPassword = (defaultPassword == null || defaultPassword.isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : defaultPassword.trim();
        User.Role fallbackRole = defaultRole != null ? defaultRole : User.Role.STUDENT;

        int createdCount = 0;
        int skippedCount = 0;
        List<String> errors = new ArrayList<>();
        Set<String> seenInBatch = new HashSet<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String rawLine;
            int lineNum = 0;
            boolean checkedHeader = false;
            while ((rawLine = reader.readLine()) != null) {
                lineNum++;
                String line = lineNum == 1 && rawLine.startsWith("\uFEFF")
                        ? rawLine.substring(1)
                        : rawLine;
                if (line.trim().isEmpty()) {
                    continue;
                }

                String[] parts = line.split(",", -1);
                String username = stripQuotes(parts[0]).trim();
                String rowPassword = parts.length > 1 ? stripQuotes(parts[1]).trim() : "";
                String rowRoleRaw = parts.length > 2 ? stripQuotes(parts[2]).trim() : "";

                if (!checkedHeader) {
                    checkedHeader = true;
                    if (username.equalsIgnoreCase("username")
                            || username.equalsIgnoreCase("user")
                            || username.equalsIgnoreCase("student_id")) {
                        continue;
                    }
                }

                if (username.isEmpty()) {
                    errors.add("Row " + lineNum + ": empty username");
                    continue;
                }

                User.Role resolvedRole = fallbackRole;
                if (!rowRoleRaw.isEmpty()) {
                    try {
                        resolvedRole = User.Role.valueOf(rowRoleRaw.toUpperCase());
                    } catch (IllegalArgumentException ex) {
                        errors.add("Row " + lineNum + ": invalid role '" + rowRoleRaw + "'");
                        continue;
                    }
                }

                if (seenInBatch.contains(username) || userRepository.existsByUsername(username)) {
                    skippedCount++;
                    continue;
                }

                String passwordToEncode = rowPassword.isEmpty() ? fallbackPassword : rowPassword;
                userRepository.save(new User(
                        username,
                        resolvedRole,
                        User.Status.ACTIVE,
                        passwordEncoder.encode(passwordToEncode)
                ));
                seenInBatch.add(username);
                createdCount++;
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read CSV file.");
        }

        return new ImportUsersResponseDto(createdCount, skippedCount, errors);
    }

    private static String stripQuotes(String value) {
        String s = value.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1).replace("\"\"", "\"");
        }
        return s;
    }

    public record ImportUsersResponseDto(
            int createdCount,
            int skippedCount,
            List<String> errors) {}
}