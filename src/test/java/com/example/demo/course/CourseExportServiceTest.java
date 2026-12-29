package com.example.demo.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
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

@ExtendWith(MockitoExtension.class)
class CourseExportServiceTest {

    @Mock private CourseRepository courseRepository;
    @Mock private CourseUserRepository courseUserRepository;
    @Mock private AssignmentRepository assignmentRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private GradingRunRepository gradingRunRepository;
    @Mock private SubmissionTestRepository submissionTestRepository;
    @Mock private TestRepository testRepository;

    @InjectMocks
    private CourseExportService exportService;

    @Test
    void exportCourseResultsCsv_missingCourse_throwsNotFound() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> exportService.exportCourseResultsCsv(99L)
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void exportCourseResultsCsv_generatesBomHeadersAndStudentRows() {
        Course course = new Course("CS201", "Data Structures", "Desc");
        ReflectionTestUtils.setField(course, "id", 1L);

        User lecturer = createUser(1L, "dr.lan", User.Role.LECTURER);
        User alice = createUser(2L, "alice", User.Role.STUDENT);
        User bob = createUser(3L, "bob", User.Role.STUDENT);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(courseUserRepository.findByCourseId(1L)).thenReturn(List.of(
                new CourseUser(course, lecturer),
                new CourseUser(course, alice),
                new CourseUser(course, bob)
        ));

        Assignment lab1 = createAssignment(10L, course, lecturer, "LAB1", Assignment.AssignmentStatus.CLOSED);
        Assignment lab2 = createAssignment(11L, course, lecturer, "LAB2", Assignment.AssignmentStatus.PUBLISHED);
        when(assignmentRepository.findByCourseIdAndAssignmentStatusNot(1L, Assignment.AssignmentStatus.DRAFT))
                .thenReturn(List.of(lab1, lab2));

        when(testRepository.countTestsByAssignmentIds(List.of(10L, 11L))).thenReturn(List.<Object[]>of(
                new Object[] { 10L, 5L },
                new Object[] { 11L, 5L }
        ));

        LocalDateTime t1 = LocalDateTime.of(2026, 11, 20, 10, 0, 0);
        Submission a1 = createSubmission(101L, lab1, alice, Submission.Status.ACCEPTED, 10.0, 1);
        GradingRun rA1 = createRun(1001L, a1, t1);

        when(submissionRepository.findByAssignmentIdInAndIsTestRunFalse(List.of(10L, 11L))).thenReturn(List.of(a1));
        when(gradingRunRepository.findBySubmission_IdIn(List.of(101L))).thenReturn(List.of(rA1));
        when(submissionTestRepository.countPassedByGradingRunIds(List.of(1001L))).thenReturn(List.<Object[]>of(
                new Object[] { 1001L, 5L }
        ));

        CourseExportService.CsvExportResult result = exportService.exportCourseResultsCsv(1L);
        String csv = new String(result.content(), StandardCharsets.UTF_8);

        assertTrue(result.filename().startsWith("CS201_results_"));
        assertTrue(result.filename().endsWith(".csv"));
        assertTrue(csv.startsWith("\uFEFFRank,Student ID,Username,LAB1,LAB2,Average Score,Tests Passed,Total Tests,Attempts,Last Active\r\n"));
        assertTrue(csv.contains("1,2,alice,10.0,,5.0,5,10,1,2026-11-20 10:00:00\r\n"));
        assertTrue(csv.contains("2,3,bob,,,0.0,0,10,0,\r\n"));
    }

    @Test
    void exportAssignmentResultsCsv_includesNotSubmittedAndBestAttempt() {
        Course course = new Course("CS201", "Data Structures", "Desc");
        ReflectionTestUtils.setField(course, "id", 1L);

        User lecturer = createUser(1L, "dr.lan", User.Role.LECTURER);
        User alice = createUser(2L, "alice", User.Role.STUDENT);
        User bob = createUser(3L, "bob", User.Role.STUDENT);

        Assignment lab1 = createAssignment(10L, course, lecturer, "LAB1", Assignment.AssignmentStatus.PUBLISHED);
        when(assignmentRepository.findById(10L)).thenReturn(Optional.of(lab1));
        when(courseUserRepository.findByCourseId(1L)).thenReturn(List.of(
                new CourseUser(course, lecturer),
                new CourseUser(course, alice),
                new CourseUser(course, bob)
        ));
        when(testRepository.countByAssignmentId(10L)).thenReturn(5L);

        LocalDateTime t1 = LocalDateTime.of(2026, 11, 20, 10, 0, 0);
        Submission a1 = createSubmission(101L, lab1, alice, Submission.Status.WRONG_ANSWER, 4.0, 1);
        Submission a2 = createSubmission(102L, lab1, alice, Submission.Status.ACCEPTED, 10.0, 2);
        GradingRun r1 = createRun(1001L, a1, t1);
        GradingRun r2 = createRun(1002L, a2, t1.plusMinutes(5));

        when(submissionRepository.findByAssignmentIdInAndIsTestRunFalse(List.of(10L))).thenReturn(List.of(a1, a2));
        when(gradingRunRepository.findBySubmission_IdIn(anyList())).thenReturn(List.of(r1, r2));
        when(submissionTestRepository.countPassedByGradingRunIds(anyList())).thenReturn(List.<Object[]>of(
                new Object[] { 1001L, 2L },
                new Object[] { 1002L, 5L }
        ));

        CourseExportService.CsvExportResult result = exportService.exportAssignmentResultsCsv(10L);
        String csv = new String(result.content(), StandardCharsets.UTF_8);

        assertTrue(result.filename().startsWith("CS201_LAB1_results_"));
        assertTrue(csv.startsWith("\uFEFFStudent ID,Username,Status,Best Grade,Tests Passed,Total Tests,Attempts,Language,Achieved At\r\n"));
        assertTrue(csv.contains("2,alice,ACCEPTED,10.0,5,5,2,JAVA,2026-11-20 10:05:00\r\n"));
        assertTrue(csv.contains("3,bob,NOT_SUBMITTED,0.0,0,5,0,,\r\n"));
    }

    @Test
    void escapeCsvField_handlesCommasQuotesAndFormulas() {
        assertEquals("\"a,b\"", CourseExportService.escapeCsvField("a,b"));
        assertEquals("\"a\"\"b\"", CourseExportService.escapeCsvField("a\"b"));
        assertEquals("'=SUM(A1)", CourseExportService.escapeCsvField("=SUM(A1)"));
        assertEquals("'@cmd", CourseExportService.escapeCsvField("@cmd"));
    }

    private User createUser(Long id, String username, User.Role role) {
        User user = new User(username, role, User.Status.ACTIVE, "pw");
        ReflectionTestUtils.setField(user, "id", id);
        return user;
    }

    private Assignment createAssignment(
            Long id,
            Course course,
            User creator,
            String code,
            Assignment.AssignmentStatus status) {
        Assignment assignment = new Assignment(
                course, creator, code, code, status, "", null, null, null, Set.of(Assignment.ProgrammingLanguage.JAVA)
        );
        ReflectionTestUtils.setField(assignment, "id", id);
        return assignment;
    }

    private Submission createSubmission(
            Long id,
            Assignment assignment,
            User student,
            Submission.Status status,
            Double grade,
            int attemptNumber) {
        Submission submission = new Submission(
                assignment, student, "code", status, Assignment.ProgrammingLanguage.JAVA, grade, attemptNumber
        );
        ReflectionTestUtils.setField(submission, "id", id);
        return submission;
    }

    private GradingRun createRun(Long id, Submission submission, LocalDateTime finishedAt) {
        GradingRun run = new GradingRun(submission, null, "Initial");
        run.setStatus(GradingRun.Status.COMPLETED);
        run.setFinishedAt(finishedAt);
        ReflectionTestUtils.setField(run, "id", id);
        return run;
    }
}
