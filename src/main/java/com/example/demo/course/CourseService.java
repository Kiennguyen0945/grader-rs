package com.example.demo.course;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.courseUser.CourseUser;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
public class CourseService {
    private static final String DEFAULT_IMPORT_PASSWORD = "student123";

    private final CourseRepository courseRepository;
    private final UserRepository userRepository;
    private final CourseUserRepository courseUserRepository;
    private final PasswordEncoder passwordEncoder;
    public CourseService(
            CourseRepository courseRepository,
            UserRepository userRepository,
            CourseUserRepository courseUserRepository,
            PasswordEncoder passwordEncoder) {
        this.courseRepository = courseRepository;
        this.userRepository = userRepository;
        this.courseUserRepository = courseUserRepository;
        this.passwordEncoder = passwordEncoder;
    }
    @Transactional
    public CourseResponseDto createCourse (
        Long userId,
        String code,
        String courseName,
        String description
    ) {
        User user = userRepository.findById(userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (courseRepository.existsByCode(code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Course already exists.");
        }
        Course course = new Course(
            code,
            courseName,
            description
        );
        course.addUser(user);
        return CourseResponseDto.fromEntity(courseRepository.save(course));
    }
    @Transactional
    public void deleteCourse(Long id)
    {
        Optional<Course> course = courseRepository.findById(id);
        if(course.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found.");
        }
        courseRepository.deleteById(id);
        
    }

    @Transactional 
    public CourseResponseDto partialUpdateCourse(Long id, String courseName, String description) {
        Course course = courseRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));
        if(courseName != null) {
            course.setCourseName(courseName);
        }
        if(description != null) {
            course.setDescription(description);
        }
        return CourseResponseDto.fromEntity(courseRepository.save(course));
    }

    public List<CourseResponseDto> getAllCourses() {
        return courseRepository.findAll().stream().map(CourseResponseDto::fromEntity).toList();
    }

    public List<CourseResponseDto> getCoursesForUser(Long userId, boolean isLecturer) {
        // Both roles are linked to their courses through course_users:
        // a lecturer owns the courses they created, a student is enrolled in theirs.
        List<Course> courses = courseRepository.findEnrolledCoursesByUserId(userId);
        return courses.stream().map(CourseResponseDto::fromEntity).toList();
    }

    public CourseResponseDto getCourseById(Long id) {
        return courseRepository.findById(id).map(CourseResponseDto::fromEntity).orElseThrow(() 
        -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Lecturer/admin action: add a student to a course. */
    @Transactional
    public List<MemberResponseDto> enrollUser(Long courseId, Long userId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        if (courseUserRepository.existsByCourseIdAndUserId(courseId, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "User is already a member of this course.");
        }
        course.addUser(user);
        courseRepository.save(course);
        return getMembers(courseId);
    }

    /** Everyone linked to the course (the lecturer who created it plus enrolled students). */
    @Transactional(readOnly = true)
    public List<MemberResponseDto> getMembers(Long courseId) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found.");
        }
        return courseUserRepository.findByCourseId(courseId).stream()
                .map(CourseUser::getUser)
                .map(MemberResponseDto::fromEntity)
                .toList();
    }

    /**
     * Bulk enrolls students from a 1- or 2-column CSV (username[,password]).
     * Existing STUDENT accounts are enrolled without modifying their passwords;
     * unknown usernames are auto-created as STUDENT accounts.
     */
    @Transactional
    public ImportMembersResponseDto importMembersCsv(
            Long courseId,
            MultipartFile file,
            String defaultPassword) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV file is required.");
        }

        String fallbackPassword = (defaultPassword == null || defaultPassword.isBlank())
                ? DEFAULT_IMPORT_PASSWORD
                : defaultPassword.trim();

        int createdCount = 0;
        int enrolledCount = 0;
        int alreadyEnrolledCount = 0;
        List<String> errors = new ArrayList<>();
        Set<Long> enrolledInBatch = new HashSet<>();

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

                if (!checkedHeader) {
                    checkedHeader = true;
                    if (username.equalsIgnoreCase("username")
                            || username.equalsIgnoreCase("student")
                            || username.equalsIgnoreCase("student_id")) {
                        continue;
                    }
                }

                if (username.isEmpty()) {
                    errors.add("Row " + lineNum + ": empty username");
                    continue;
                }

                Optional<User> existingOpt = userRepository.findByUsername(username);
                User user;
                if (existingOpt.isEmpty()) {
                    String passwordToEncode = rowPassword.isEmpty() ? fallbackPassword : rowPassword;
                    user = userRepository.save(new User(
                            username,
                            User.Role.STUDENT,
                            User.Status.ACTIVE,
                            passwordEncoder.encode(passwordToEncode)
                    ));
                    createdCount++;
                } else {
                    user = existingOpt.get();
                    if (user.getRole() != User.Role.STUDENT) {
                        errors.add("Row " + lineNum + ": '" + username + "' is not a STUDENT account");
                        continue;
                    }
                }

                boolean alreadyLinked = (user.getId() != null && enrolledInBatch.contains(user.getId()))
                        || (user.getId() != null && courseUserRepository.existsByCourseIdAndUserId(courseId, user.getId()));
                if (alreadyLinked) {
                    alreadyEnrolledCount++;
                    continue;
                }

                course.addUser(user);
                if (user.getId() != null) {
                    enrolledInBatch.add(user.getId());
                }
                enrolledCount++;
            }
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read CSV file.");
        }

        if (enrolledCount > 0) {
            courseRepository.save(course);
        }

        List<MemberResponseDto> members = courseUserRepository.findByCourseId(courseId).stream()
                .map(CourseUser::getUser)
                .map(MemberResponseDto::fromEntity)
                .toList();

        return new ImportMembersResponseDto(
                createdCount,
                enrolledCount,
                alreadyEnrolledCount,
                errors,
                members
        );
    }

    private static String stripQuotes(String value) {
        String s = value.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            return s.substring(1, s.length() - 1).replace("\"\"", "\"");
        }
        return s;
    }

    public record ImportMembersResponseDto(
            int createdCount,
            int enrolledCount,
            int alreadyEnrolledCount,
            List<String> errors,
            List<MemberResponseDto> members) {}

    public record MemberResponseDto(Long id, String username, User.Role role) {
        public static MemberResponseDto fromEntity(User user) {
            return new MemberResponseDto(user.getId(), user.getUsername(), user.getRole());
        }
    }

    public record CourseResponseDto(
        Long id,
        String code,
        String courseName,
        String description 
    ) {
       public static CourseResponseDto fromEntity(Course course) {
        return new CourseResponseDto(course.getId(), course.getCode(), course.getCourseName(), course.getDescription());
       }
    }
}
