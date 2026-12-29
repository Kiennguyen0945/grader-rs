package com.example.demo.course;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.assignment.Assignment;
import com.example.demo.assignment.AssignmentRepository;
import com.example.demo.courseUser.CourseUser;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.gradingrun.GradingRun;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.submission.Submission;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.submissiontest.SubmissionTestRepository;
import com.example.demo.test.TestRepository;
import com.example.demo.user.User;

@Service
public class CourseLeaderboardService {

    private final CourseRepository courseRepository;
    private final CourseUserRepository courseUserRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final GradingRunRepository gradingRunRepository;
    private final SubmissionTestRepository submissionTestRepository;
    private final TestRepository testRepository;

    public CourseLeaderboardService(
            CourseRepository courseRepository,
            CourseUserRepository courseUserRepository,
            AssignmentRepository assignmentRepository,
            SubmissionRepository submissionRepository,
            GradingRunRepository gradingRunRepository,
            SubmissionTestRepository submissionTestRepository,
            TestRepository testRepository) {
        this.courseRepository = courseRepository;
        this.courseUserRepository = courseUserRepository;
        this.assignmentRepository = assignmentRepository;
        this.submissionRepository = submissionRepository;
        this.gradingRunRepository = gradingRunRepository;
        this.submissionTestRepository = submissionTestRepository;
        this.testRepository = testRepository;
    }

    @Transactional(readOnly = true)
    public LeaderboardResponseDto getCourseLeaderboard(Long courseId) {
        return getCourseLeaderboard(courseId, null);
    }

    /**
     * Computes the live leaderboard for a course across all non-DRAFT assignments,
     * or for a single non-DRAFT assignment when {@code assignmentId} is provided.
     * Includes every enrolled STUDENT (even with 0 submissions) and ranks by:
     * 1) highest bestScore (DESC), 2) earliest achievement timestamp (ASC), 3) fewest attempts (ASC).
     */
    @Transactional(readOnly = true)
    public LeaderboardResponseDto getCourseLeaderboard(Long courseId, Long assignmentId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));

        List<User> enrolledStudents = courseUserRepository.findByCourseId(courseId).stream()
                .map(CourseUser::getUser)
                .filter(user -> user.getRole() == User.Role.STUDENT)
                .toList();

        List<Assignment> assignments;
        Long filteredAssignmentId = null;
        String filteredAssignmentCode = null;
        if (assignmentId != null) {
            Assignment assignment = assignmentRepository.findById(assignmentId)
                    .filter(a -> a.getCourse().getId().equals(courseId))
                    .filter(a -> a.getAssignmentStatus() != Assignment.AssignmentStatus.DRAFT)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Assignment not found in this course."
                    ));
            assignments = List.of(assignment);
            filteredAssignmentId = assignment.getId();
            filteredAssignmentCode = assignment.getCode();
        } else {
            assignments = assignmentRepository.findByCourseIdAndAssignmentStatusNot(
                    courseId,
                    Assignment.AssignmentStatus.DRAFT
            );
        }

        if (assignments.isEmpty() || enrolledStudents.isEmpty()) {
            List<LeaderboardEntryDto> emptyEntries = buildEmptyEntries(enrolledStudents, assignments.size());
            return new LeaderboardResponseDto(
                    course.getId(),
                    course.getCode(),
                    course.getCourseName(),
                    filteredAssignmentId,
                    filteredAssignmentCode,
                    assignments.size(),
                    0L,
                    emptyEntries
            );
        }

        List<Long> assignmentIds = assignments.stream().map(Assignment::getId).toList();
        long totalTests = sumTotalTests(assignmentIds);

        List<Submission> submissions = submissionRepository.findByAssignmentIdInAndIsTestRunFalse(assignmentIds);
        Map<Long, GradingRun> primaryRunBySubmissionId = loadPrimaryRunsBySubmissionId(submissions);
        Map<Long, Long> passedTestsByRunId = loadPassedTestsByRunId(primaryRunBySubmissionId.values().stream().toList());

        Map<Long, List<Submission>> submissionsByStudent = groupSubmissionsByStudent(submissions);

        List<StudentScoreSummary> summaries = enrolledStudents.stream()
                .map(student -> summarizeStudent(
                        student,
                        assignments.size(),
                        submissionsByStudent.getOrDefault(student.getId(), List.of()),
                        primaryRunBySubmissionId,
                        passedTestsByRunId
                ))
                .sorted(LEADERBOARD_COMPARATOR)
                .toList();

        List<LeaderboardEntryDto> entries = new ArrayList<>(summaries.size());
        for (int i = 0; i < summaries.size(); i++) {
            StudentScoreSummary summary = summaries.get(i);
            entries.add(new LeaderboardEntryDto(
                    i + 1,
                    summary.userId(),
                    summary.username(),
                    summary.bestScore(),
                    summary.testsPassed(),
                    totalTests,
                    summary.assignmentsSolved(),
                    assignments.size(),
                    summary.attempts(),
                    summary.achievedAt(),
                    summary.lastActiveAt()
            ));
        }

        return new LeaderboardResponseDto(
                course.getId(),
                course.getCode(),
                course.getCourseName(),
                filteredAssignmentId,
                filteredAssignmentCode,
                assignments.size(),
                totalTests,
                entries
        );
    }

    private List<LeaderboardEntryDto> buildEmptyEntries(List<User> students, int totalAssignments) {
        List<User> sorted = students.stream()
                .sorted(Comparator.comparing(User::getUsername, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(User::getId))
                .toList();
        List<LeaderboardEntryDto> entries = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            User student = sorted.get(i);
            entries.add(new LeaderboardEntryDto(
                    i + 1,
                    student.getId(),
                    student.getUsername(),
                    0.0,
                    0L,
                    0L,
                    0,
                    totalAssignments,
                    0,
                    null,
                    null
            ));
        }
        return entries;
    }

    private long sumTotalTests(List<Long> assignmentIds) {
        long total = 0L;
        for (Object[] row : testRepository.countTestsByAssignmentIds(assignmentIds)) {
            total += ((Number) row[1]).longValue();
        }
        return total;
    }

    private Map<Long, GradingRun> loadPrimaryRunsBySubmissionId(List<Submission> submissions) {
        if (submissions.isEmpty()) {
            return Map.of();
        }
        List<Long> submissionIds = submissions.stream().map(Submission::getId).toList();
        List<GradingRun> runs = gradingRunRepository.findBySubmission_IdIn(submissionIds);

        Map<Long, GradingRun> bestRunBySubmission = new HashMap<>();
        for (GradingRun run : runs) {
            Long submissionId = run.getSubmission().getId();
            bestRunBySubmission.merge(submissionId, run, this::preferPrimaryRun);
        }
        return bestRunBySubmission;
    }

    private GradingRun preferPrimaryRun(GradingRun existing, GradingRun candidate) {
        boolean existingCompleted = existing.getStatus() == GradingRun.Status.COMPLETED;
        boolean candidateCompleted = candidate.getStatus() == GradingRun.Status.COMPLETED;
        if (existingCompleted != candidateCompleted) {
            return candidateCompleted ? candidate : existing;
        }
        return candidate.getId() > existing.getId() ? candidate : existing;
    }

    private Map<Long, Long> loadPassedTestsByRunId(List<GradingRun> runs) {
        if (runs.isEmpty()) {
            return Map.of();
        }
        List<Long> runIds = runs.stream().map(GradingRun::getId).toList();
        Map<Long, Long> passedMap = new HashMap<>();
        for (Object[] row : submissionTestRepository.countPassedByGradingRunIds(runIds)) {
            Long runId = ((Number) row[0]).longValue();
            Long count = ((Number) row[1]).longValue();
            passedMap.put(runId, count);
        }
        return passedMap;
    }

    private Map<Long, List<Submission>> groupSubmissionsByStudent(List<Submission> submissions) {
        Map<Long, List<Submission>> byStudent = new HashMap<>();
        for (Submission submission : submissions) {
            byStudent.computeIfAbsent(submission.getUser().getId(), k -> new ArrayList<>())
                    .add(submission);
        }
        return byStudent;
    }

    private StudentScoreSummary summarizeStudent(
            User student,
            int totalAssignments,
            List<Submission> studentSubmissions,
            Map<Long, GradingRun> primaryRunBySubmissionId,
            Map<Long, Long> passedTestsByRunId) {

        int attempts = studentSubmissions.size();
        LocalDateTime lastActiveAt = null;
        Map<Long, BestAssignmentSubmission> bestByAssignment = new HashMap<>();

        for (Submission submission : studentSubmissions) {
            GradingRun run = primaryRunBySubmissionId.get(submission.getId());
            LocalDateTime runTimestamp = resolveRunTimestamp(run);
            if (runTimestamp != null && (lastActiveAt == null || runTimestamp.isAfter(lastActiveAt))) {
                lastActiveAt = runTimestamp;
            }

            if (submission.getGrade() == null) {
                continue;
            }

            long passedTests = run != null ? passedTestsByRunId.getOrDefault(run.getId(), 0L) : 0L;
            BestAssignmentSubmission candidate = new BestAssignmentSubmission(
                    submission,
                    submission.getGrade(),
                    runTimestamp,
                    passedTests
            );

            Long assignmentId = submission.getAssignment().getId();
            bestByAssignment.merge(assignmentId, candidate, this::pickBetterAssignmentSubmission);
        }

        double gradeSum = 0.0;
        long totalTestsPassed = 0L;
        int assignmentsSolved = 0;
        LocalDateTime achievedAt = null;

        for (BestAssignmentSubmission best : bestByAssignment.values()) {
            gradeSum += best.grade();
            totalTestsPassed += best.passedTests();
            if (best.submission().getStatus() == Submission.Status.ACCEPTED) {
                assignmentsSolved++;
            }
            if (best.achievedAt() != null && (achievedAt == null || best.achievedAt().isAfter(achievedAt))) {
                achievedAt = best.achievedAt();
            }
        }

        double bestScore = Math.round((gradeSum / totalAssignments) * 100.0) / 100.0;
        return new StudentScoreSummary(
                student.getId(),
                student.getUsername(),
                bestScore,
                totalTestsPassed,
                assignmentsSolved,
                attempts,
                achievedAt,
                lastActiveAt
        );
    }

    private LocalDateTime resolveRunTimestamp(GradingRun run) {
        if (run == null) {
            return null;
        }
        return run.getFinishedAt() != null ? run.getFinishedAt() : run.getCreatedAt();
    }

    private BestAssignmentSubmission pickBetterAssignmentSubmission(
            BestAssignmentSubmission current,
            BestAssignmentSubmission candidate) {
        int gradeCompare = Double.compare(candidate.grade(), current.grade());
        if (gradeCompare != 0) {
            return gradeCompare > 0 ? candidate : current;
        }
        int timeCompare = compareNullableTimestampsAsc(candidate.achievedAt(), current.achievedAt());
        if (timeCompare != 0) {
            return timeCompare < 0 ? candidate : current;
        }
        return candidate.submission().getId() < current.submission().getId() ? candidate : current;
    }

    private static int compareNullableTimestampsAsc(LocalDateTime a, LocalDateTime b) {
        if (Objects.equals(a, b)) {
            return 0;
        }
        if (a == null) {
            return 1;
        }
        if (b == null) {
            return -1;
        }
        return a.compareTo(b);
    }

    private static final Comparator<StudentScoreSummary> LEADERBOARD_COMPARATOR = (a, b) -> {
        int scoreCompare = Double.compare(b.bestScore(), a.bestScore());
        if (scoreCompare != 0) {
            return scoreCompare;
        }
        int timeCompare = compareNullableTimestampsAsc(a.achievedAt(), b.achievedAt());
        if (timeCompare != 0) {
            return timeCompare;
        }
        int attemptsCompare = Integer.compare(a.attempts(), b.attempts());
        if (attemptsCompare != 0) {
            return attemptsCompare;
        }
        int nameCompare = String.CASE_INSENSITIVE_ORDER.compare(a.username(), b.username());
        if (nameCompare != 0) {
            return nameCompare;
        }
        return Long.compare(a.userId(), b.userId());
    };

    private record BestAssignmentSubmission(
            Submission submission,
            double grade,
            LocalDateTime achievedAt,
            long passedTests) {}

    private record StudentScoreSummary(
            Long userId,
            String username,
            double bestScore,
            long testsPassed,
            int assignmentsSolved,
            int attempts,
            LocalDateTime achievedAt,
            LocalDateTime lastActiveAt) {}

    public record LeaderboardEntryDto(
            int rank,
            Long userId,
            String username,
            double bestScore,
            long testsPassed,
            long totalTests,
            int assignmentsSolved,
            int totalAssignments,
            int attempts,
            LocalDateTime achievedAt,
            LocalDateTime lastActiveAt) {}

    public record LeaderboardResponseDto(
            Long courseId,
            String courseCode,
            String courseName,
            Long assignmentId,
            String assignmentCode,
            int totalAssignments,
            long totalTests,
            List<LeaderboardEntryDto> entries) {}
}
