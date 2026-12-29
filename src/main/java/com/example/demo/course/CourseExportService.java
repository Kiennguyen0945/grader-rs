package com.example.demo.course;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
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
public class CourseExportService {

    private static final DateTimeFormatter FILE_DATE_FMT = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter TIMESTAMP_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final CourseRepository courseRepository;
    private final CourseUserRepository courseUserRepository;
    private final AssignmentRepository assignmentRepository;
    private final SubmissionRepository submissionRepository;
    private final GradingRunRepository gradingRunRepository;
    private final SubmissionTestRepository submissionTestRepository;
    private final TestRepository testRepository;

    public CourseExportService(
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

    /**
     * Exports all enrolled students' best scores across all non-DRAFT assignments in a course as CSV.
     */
    @Transactional(readOnly = true)
    public CsvExportResult exportCourseResultsCsv(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));

        List<User> students = findEnrolledStudents(courseId);
        List<Assignment> assignments = assignmentRepository
                .findByCourseIdAndAssignmentStatusNot(courseId, Assignment.AssignmentStatus.DRAFT)
                .stream()
                .sorted(Comparator.comparing(Assignment::getId))
                .toList();

        List<Long> assignmentIds = assignments.stream().map(Assignment::getId).toList();
        long totalTests = assignmentIds.isEmpty() ? 0L : sumTotalTests(assignmentIds);

        List<Submission> submissions = assignmentIds.isEmpty()
                ? List.of()
                : submissionRepository.findByAssignmentIdInAndIsTestRunFalse(assignmentIds);
        Map<Long, GradingRun> primaryRunBySubId = loadPrimaryRunsBySubmissionId(submissions);
        Map<Long, Long> passedTestsByRunId = loadPassedTestsByRunId(primaryRunBySubId.values().stream().toList());
        Map<Long, List<Submission>> subsByStudent = groupSubmissionsByStudent(submissions);

        List<CourseRow> rows = students.stream()
                .map(student -> buildCourseRow(
                        student,
                        assignments.size(),
                        subsByStudent.getOrDefault(student.getId(), List.of()),
                        primaryRunBySubId,
                        passedTestsByRunId
                ))
                .sorted(COURSE_ROW_COMPARATOR)
                .toList();

        StringBuilder csv = new StringBuilder("\uFEFF");
        List<String> header = new ArrayList<>();
        header.add("Rank");
        header.add("Student ID");
        header.add("Username");
        for (Assignment a : assignments) {
            header.add(a.getCode());
        }
        header.add("Average Score");
        header.add("Tests Passed");
        header.add("Total Tests");
        header.add("Attempts");
        header.add("Last Active");
        appendCsvRow(csv, header);

        for (int i = 0; i < rows.size(); i++) {
            CourseRow row = rows.get(i);
            List<String> cols = new ArrayList<>();
            cols.add(String.valueOf(i + 1));
            cols.add(String.valueOf(row.userId()));
            cols.add(row.username());
            for (Assignment a : assignments) {
                BestSub best = row.bestByAssignment().get(a.getId());
                cols.add(best != null ? formatScore(best.grade()) : "");
            }
            cols.add(formatScore(row.averageScore()));
            cols.add(String.valueOf(row.testsPassed()));
            cols.add(String.valueOf(totalTests));
            cols.add(String.valueOf(row.attempts()));
            cols.add(row.lastActiveAt() != null ? TIMESTAMP_FMT.format(row.lastActiveAt()) : "");
            appendCsvRow(csv, cols);
        }

        String filename = sanitizeFilename(course.getCode()) + "_results_" + FILE_DATE_FMT.format(LocalDate.now()) + ".csv";
        return new CsvExportResult(filename, csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Exports all enrolled students' best results for a single assignment as CSV.
     */
    @Transactional(readOnly = true)
    public CsvExportResult exportAssignmentResultsCsv(Long assignmentId) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found."));
        Course course = assignment.getCourse();

        List<User> students = findEnrolledStudents(course.getId());
        long totalTests = testRepository.countByAssignmentId(assignmentId);

        List<Submission> submissions = submissionRepository.findByAssignmentIdInAndIsTestRunFalse(List.of(assignmentId));
        Map<Long, GradingRun> primaryRunBySubId = loadPrimaryRunsBySubmissionId(submissions);
        Map<Long, Long> passedTestsByRunId = loadPassedTestsByRunId(primaryRunBySubId.values().stream().toList());
        Map<Long, List<Submission>> subsByStudent = groupSubmissionsByStudent(submissions);

        List<AssignmentRow> rows = students.stream()
                .map(student -> buildAssignmentRow(
                        student,
                        subsByStudent.getOrDefault(student.getId(), List.of()),
                        primaryRunBySubId,
                        passedTestsByRunId
                ))
                .sorted(ASSIGNMENT_ROW_COMPARATOR)
                .toList();

        StringBuilder csv = new StringBuilder("\uFEFF");
        appendCsvRow(csv, List.of(
                "Student ID",
                "Username",
                "Status",
                "Best Grade",
                "Tests Passed",
                "Total Tests",
                "Attempts",
                "Language",
                "Achieved At"
        ));

        for (AssignmentRow row : rows) {
            appendCsvRow(csv, List.of(
                    String.valueOf(row.userId()),
                    row.username(),
                    row.status(),
                    formatScore(row.bestGrade()),
                    String.valueOf(row.testsPassed()),
                    String.valueOf(totalTests),
                    String.valueOf(row.attempts()),
                    row.language(),
                    row.achievedAt() != null ? TIMESTAMP_FMT.format(row.achievedAt()) : ""
            ));
        }

        String filename = sanitizeFilename(course.getCode()) + "_"
                + sanitizeFilename(assignment.getCode()) + "_results_"
                + FILE_DATE_FMT.format(LocalDate.now()) + ".csv";
        return new CsvExportResult(filename, csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private List<User> findEnrolledStudents(Long courseId) {
        return courseUserRepository.findByCourseId(courseId).stream()
                .map(CourseUser::getUser)
                .filter(u -> u.getRole() == User.Role.STUDENT)
                .toList();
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
        Map<Long, GradingRun> bestRunBySub = new HashMap<>();
        for (GradingRun run : gradingRunRepository.findBySubmission_IdIn(submissionIds)) {
            Long submissionId = run.getSubmission().getId();
            bestRunBySub.merge(submissionId, run, this::preferPrimaryRun);
        }
        return bestRunBySub;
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
            passedMap.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }
        return passedMap;
    }

    private Map<Long, List<Submission>> groupSubmissionsByStudent(List<Submission> submissions) {
        Map<Long, List<Submission>> byStudent = new HashMap<>();
        for (Submission s : submissions) {
            byStudent.computeIfAbsent(s.getUser().getId(), k -> new ArrayList<>()).add(s);
        }
        return byStudent;
    }

    private CourseRow buildCourseRow(
            User student,
            int assignmentCount,
            List<Submission> studentSubs,
            Map<Long, GradingRun> primaryRunBySubId,
            Map<Long, Long> passedTestsByRunId) {

        int attempts = studentSubs.size();
        LocalDateTime lastActiveAt = null;
        Map<Long, BestSub> bestByAssignment = new HashMap<>();

        for (Submission s : studentSubs) {
            GradingRun run = primaryRunBySubId.get(s.getId());
            LocalDateTime ts = resolveRunTimestamp(run);
            if (ts != null && (lastActiveAt == null || ts.isAfter(lastActiveAt))) {
                lastActiveAt = ts;
            }
            if (s.getGrade() == null) {
                continue;
            }
            long passed = run != null ? passedTestsByRunId.getOrDefault(run.getId(), 0L) : 0L;
            BestSub candidate = new BestSub(s, s.getGrade(), ts, passed);
            bestByAssignment.merge(s.getAssignment().getId(), candidate, this::pickBetterSub);
        }

        double gradeSum = 0.0;
        long testsPassed = 0L;
        LocalDateTime achievedAt = null;
        for (BestSub best : bestByAssignment.values()) {
            gradeSum += best.grade();
            testsPassed += best.passedTests();
            if (best.achievedAt() != null && (achievedAt == null || best.achievedAt().isAfter(achievedAt))) {
                achievedAt = best.achievedAt();
            }
        }

        double averageScore = assignmentCount == 0
                ? 0.0
                : Math.round((gradeSum / assignmentCount) * 100.0) / 100.0;

        return new CourseRow(
                student.getId(),
                student.getUsername(),
                bestByAssignment,
                averageScore,
                testsPassed,
                attempts,
                achievedAt,
                lastActiveAt
        );
    }

    private AssignmentRow buildAssignmentRow(
            User student,
            List<Submission> studentSubs,
            Map<Long, GradingRun> primaryRunBySubId,
            Map<Long, Long> passedTestsByRunId) {

        if (studentSubs.isEmpty()) {
            return new AssignmentRow(
                    student.getId(),
                    student.getUsername(),
                    "NOT_SUBMITTED",
                    0.0,
                    0L,
                    0,
                    "",
                    null
            );
        }

        BestSub bestGraded = null;
        Submission latestSub = null;
        for (Submission s : studentSubs) {
            if (latestSub == null || s.getId() > latestSub.getId()) {
                latestSub = s;
            }
            if (s.getGrade() == null) {
                continue;
            }
            GradingRun run = primaryRunBySubId.get(s.getId());
            LocalDateTime ts = resolveRunTimestamp(run);
            long passed = run != null ? passedTestsByRunId.getOrDefault(run.getId(), 0L) : 0L;
            BestSub candidate = new BestSub(s, s.getGrade(), ts, passed);
            bestGraded = bestGraded == null ? candidate : pickBetterSub(bestGraded, candidate);
        }

        if (bestGraded != null) {
            Submission s = bestGraded.submission();
            return new AssignmentRow(
                    student.getId(),
                    student.getUsername(),
                    s.getStatus().name(),
                    bestGraded.grade(),
                    bestGraded.passedTests(),
                    studentSubs.size(),
                    s.getProgrammingLanguage() != null ? s.getProgrammingLanguage().name() : "",
                    bestGraded.achievedAt()
            );
        }

        GradingRun latestRun = primaryRunBySubId.get(latestSub.getId());
        return new AssignmentRow(
                student.getId(),
                student.getUsername(),
                latestSub.getStatus().name(),
                0.0,
                0L,
                studentSubs.size(),
                latestSub.getProgrammingLanguage() != null ? latestSub.getProgrammingLanguage().name() : "",
                resolveRunTimestamp(latestRun)
        );
    }

    private LocalDateTime resolveRunTimestamp(GradingRun run) {
        if (run == null) {
            return null;
        }
        return run.getFinishedAt() != null ? run.getFinishedAt() : run.getCreatedAt();
    }

    private BestSub pickBetterSub(BestSub current, BestSub candidate) {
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

    private static void appendCsvRow(StringBuilder sb, List<String> fields) {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(escapeCsvField(fields.get(i)));
        }
        sb.append("\r\n");
    }

    static String escapeCsvField(String raw) {
        if (raw == null) {
            return "";
        }
        String value = raw;
        if (!value.isEmpty()) {
            char first = value.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                value = "'" + value;
            }
        }
        if (value.indexOf(',') >= 0 || value.indexOf('"') >= 0
                || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            return '"' + value.replace("\"", "\"\"") + '"';
        }
        return value;
    }

    private static String formatScore(double score) {
        return String.format(Locale.ROOT, "%.1f", score);
    }

    private static String sanitizeFilename(String input) {
        if (input == null || input.isBlank()) {
            return "export";
        }
        return input.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static final Comparator<CourseRow> COURSE_ROW_COMPARATOR = (a, b) -> {
        int scoreCmp = Double.compare(b.averageScore(), a.averageScore());
        if (scoreCmp != 0) return scoreCmp;
        int timeCmp = compareNullableTimestampsAsc(a.achievedAt(), b.achievedAt());
        if (timeCmp != 0) return timeCmp;
        int attCmp = Integer.compare(a.attempts(), b.attempts());
        if (attCmp != 0) return attCmp;
        int nameCmp = String.CASE_INSENSITIVE_ORDER.compare(a.username(), b.username());
        return nameCmp != 0 ? nameCmp : Long.compare(a.userId(), b.userId());
    };

    private static final Comparator<AssignmentRow> ASSIGNMENT_ROW_COMPARATOR = (a, b) -> {
        int scoreCmp = Double.compare(b.bestGrade(), a.bestGrade());
        if (scoreCmp != 0) return scoreCmp;
        int timeCmp = compareNullableTimestampsAsc(a.achievedAt(), b.achievedAt());
        if (timeCmp != 0) return timeCmp;
        int attCmp = Integer.compare(a.attempts(), b.attempts());
        if (attCmp != 0) return attCmp;
        int nameCmp = String.CASE_INSENSITIVE_ORDER.compare(a.username(), b.username());
        return nameCmp != 0 ? nameCmp : Long.compare(a.userId(), b.userId());
    };

    private record BestSub(Submission submission, double grade, LocalDateTime achievedAt, long passedTests) {}

    private record CourseRow(
            Long userId,
            String username,
            Map<Long, BestSub> bestByAssignment,
            double averageScore,
            long testsPassed,
            int attempts,
            LocalDateTime achievedAt,
            LocalDateTime lastActiveAt) {}

    private record AssignmentRow(
            Long userId,
            String username,
            String status,
            double bestGrade,
            long testsPassed,
            int attempts,
            String language,
            LocalDateTime achievedAt) {}

    public record CsvExportResult(String filename, byte[] content) {}
}
