package com.example.demo.user;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Service
public class UserService {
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
}