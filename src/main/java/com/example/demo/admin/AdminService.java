package com.example.demo.admin;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.assignment.AssignmentRepository;
import com.example.demo.course.Course;
import com.example.demo.course.CourseRepository;
import com.example.demo.courseUser.CourseUser;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.gradingrun.GradingRun;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.submission.Submission;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@Service
public class AdminService {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final CourseUserRepository courseUserRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final GradingRunRepository gradingRunRepository;
    private final ConnectionFactory rabbitConnectionFactory;

    public AdminService(
            UserRepository userRepository,
            CourseRepository courseRepository,
            CourseUserRepository courseUserRepository,
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            GradingRunRepository gradingRunRepository,
            ConnectionFactory rabbitConnectionFactory) {
        this.userRepository = userRepository;
        this.courseRepository = courseRepository;
        this.courseUserRepository = courseUserRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.gradingRunRepository = gradingRunRepository;
        this.rabbitConnectionFactory = rabbitConnectionFactory;
    }

    @Transactional(readOnly = true)
    public AdminOverviewDto getOverview() {
        long totalUsers = userRepository.count();
        long activeUsers = userRepository.countByStatus(User.Status.ACTIVE);
        long lockedUsers = userRepository.countByStatus(User.Status.LOCKED);
        long totalCourses = courseRepository.count();
        long totalAssignments = assignmentRepository.count();
        long totalSubmissions = submissionRepository.countByIsTestRunFalse();

        long queuedSubmissions = submissionRepository.countByStatusAndIsTestRunFalse(Submission.Status.QUEUED);
        long runningSubmissions = submissionRepository.countByStatusAndIsTestRunFalse(Submission.Status.RUNNING);
        long systemErrorSubmissions = submissionRepository.countByStatusAndIsTestRunFalse(Submission.Status.SYSTEM_ERROR);

        List<Submission> activeQueueSubs = submissionRepository.findByStatusInWithDetails(
                List.of(Submission.Status.QUEUED, Submission.Status.RUNNING),
                PageRequest.of(0, 20)
        );
        List<Submission> recentSubs = submissionRepository.findRecentWithDetails(PageRequest.of(0, 12));

        Map<Long, LocalDateTime> submittedAtBySubId = loadSubmittedTimestamps(activeQueueSubs, recentSubs);

        List<AdminSubmissionItemDto> activeQueue = activeQueueSubs.stream()
                .map(s -> toSubmissionItem(s, submittedAtBySubId.get(s.getId())))
                .toList();
        List<AdminSubmissionItemDto> recentSubmissions = recentSubs.stream()
                .map(s -> toSubmissionItem(s, submittedAtBySubId.get(s.getId())))
                .toList();

        boolean rabbitMqUp = checkRabbitMqHealth();

        return new AdminOverviewDto(
                totalUsers,
                activeUsers,
                lockedUsers,
                totalCourses,
                totalAssignments,
                totalSubmissions,
                queuedSubmissions,
                runningSubmissions,
                systemErrorSubmissions,
                true,
                rabbitMqUp,
                activeQueue,
                recentSubmissions
        );
    }

    @Transactional(readOnly = true)
    public List<AdminCourseSummaryDto> getAllCoursesWithStats() {
        List<Course> courses = courseRepository.findAll();
        Map<Long, Long> assignmentCounts = new HashMap<>();
        for (Object[] row : assignmentRepository.countAssignmentsByCourse()) {
            assignmentCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        Map<Long, List<String>> lecturersByCourse = new HashMap<>();
        Map<Long, Long> memberCountByCourse = new HashMap<>();
        Map<Long, Long> studentCountByCourse = new HashMap<>();

        for (CourseUser cu : courseUserRepository.findAllWithUserAndCourse()) {
            Long courseId = cu.getCourse().getId();
            memberCountByCourse.merge(courseId, 1L, Long::sum);
            if (cu.getUser().getRole() == User.Role.LECTURER) {
                lecturersByCourse.computeIfAbsent(courseId, k -> new ArrayList<>())
                        .add(cu.getUser().getUsername());
            } else if (cu.getUser().getRole() == User.Role.STUDENT) {
                studentCountByCourse.merge(courseId, 1L, Long::sum);
            }
        }

        return courses.stream()
                .map(c -> new AdminCourseSummaryDto(
                        c.getId(),
                        c.getCode(),
                        c.getCourseName(),
                        c.getDescription(),
                        lecturersByCourse.getOrDefault(c.getId(), List.of()),
                        assignmentCounts.getOrDefault(c.getId(), 0L),
                        memberCountByCourse.getOrDefault(c.getId(), 0L),
                        studentCountByCourse.getOrDefault(c.getId(), 0L)
                ))
                .toList();
    }

    private Map<Long, LocalDateTime> loadSubmittedTimestamps(
            List<Submission> activeQueueSubs,
            List<Submission> recentSubs) {
        List<Long> ids = new ArrayList<>();
        for (Submission s : activeQueueSubs) {
            ids.add(s.getId());
        }
        for (Submission s : recentSubs) {
            if (!ids.contains(s.getId())) {
                ids.add(s.getId());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, LocalDateTime> map = new HashMap<>();
        for (GradingRun run : gradingRunRepository.findBySubmission_IdIn(ids)) {
            Long subId = run.getSubmission().getId();
            LocalDateTime ts = run.getCreatedAt();
            if (ts != null) {
                map.merge(subId, ts, (a, b) -> b.isAfter(a) ? b : a);
            }
        }
        return map;
    }

    private AdminSubmissionItemDto toSubmissionItem(Submission s, LocalDateTime submittedAt) {
        return new AdminSubmissionItemDto(
                s.getId(),
                s.getAssignment().getCourse().getId(),
                s.getAssignment().getCourse().getCode(),
                s.getAssignment().getId(),
                s.getAssignment().getCode(),
                s.getUser().getUsername(),
                s.getAttemptNumber(),
                s.getStatus(),
                s.getProgrammingLanguage() != null ? s.getProgrammingLanguage().name() : null,
                s.getGrade(),
                submittedAt
        );
    }

    private boolean checkRabbitMqHealth() {
        if (rabbitConnectionFactory == null) {
            return false;
        }
        try (Connection conn = rabbitConnectionFactory.createConnection()) {
            return conn != null && conn.isOpen();
        } catch (Exception e) {
            return false;
        }
    }

    public record AdminSubmissionItemDto(
            Long submissionId,
            Long courseId,
            String courseCode,
            Long assignmentId,
            String assignmentCode,
            String username,
            Integer attemptNumber,
            Submission.Status status,
            String programmingLanguage,
            Double grade,
            LocalDateTime submittedAt) {}

    public record AdminOverviewDto(
            long totalUsers,
            long activeUsers,
            long lockedUsers,
            long totalCourses,
            long totalAssignments,
            long totalSubmissions,
            long queuedSubmissions,
            long runningSubmissions,
            long systemErrorSubmissions,
            boolean databaseUp,
            boolean rabbitMqUp,
            List<AdminSubmissionItemDto> activeQueue,
            List<AdminSubmissionItemDto> recentSubmissions) {}

    public record AdminCourseSummaryDto(
            Long id,
            String code,
            String courseName,
            String description,
            List<String> lecturers,
            long assignmentCount,
            long memberCount,
            long studentCount) {}
}
