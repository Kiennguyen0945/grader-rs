package com.example.demo.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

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
class CourseLeaderboardServiceTest {

    @Mock private CourseRepository courseRepository;
    @Mock private CourseUserRepository courseUserRepository;
    @Mock private AssignmentRepository assignmentRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private GradingRunRepository gradingRunRepository;
    @Mock private SubmissionTestRepository submissionTestRepository;
    @Mock private TestRepository testRepository;

    @InjectMocks
    private CourseLeaderboardService leaderboardService;

    @Test
    void getCourseLeaderboard_missingCourse_throwsNotFound() {
        when(courseRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> leaderboardService.getCourseLeaderboard(99L)
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void getCourseLeaderboard_ranksStudentsWithTieBreakersAndIncludesZeroSubmissionStudents() {
        Course course = new Course("CS201", "Data Structures", "Desc");
        ReflectionTestUtils.setField(course, "id", 1L);

        User lecturer = createUser(1L, "dr.lan", User.Role.LECTURER);
        User alice = createUser(2L, "alice", User.Role.STUDENT);
        User bob = createUser(3L, "bob", User.Role.STUDENT);
        User charlie = createUser(4L, "charlie", User.Role.STUDENT);
        User dave = createUser(5L, "dave", User.Role.STUDENT); // 0 submissions

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(courseUserRepository.findByCourseId(1L)).thenReturn(List.of(
                new CourseUser(course, lecturer),
                new CourseUser(course, alice),
                new CourseUser(course, bob),
                new CourseUser(course, charlie),
                new CourseUser(course, dave)
        ));

        Assignment lab1 = createAssignment(10L, course, lecturer, "LAB1", Assignment.AssignmentStatus.CLOSED);
        Assignment lab2 = createAssignment(11L, course, lecturer, "LAB2", Assignment.AssignmentStatus.PUBLISHED);
        when(assignmentRepository.findByCourseIdAndAssignmentStatusNot(1L, Assignment.AssignmentStatus.DRAFT))
                .thenReturn(List.of(lab1, lab2));

        when(testRepository.countTestsByAssignmentIds(List.of(10L, 11L))).thenReturn(List.of(
                new Object[] { 10L, 5L },
                new Object[] { 11L, 5L }
        ));

        LocalDateTime t1 = LocalDateTime.of(2026, 11, 20, 10, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 11, 20, 11, 0);
        LocalDateTime t3 = LocalDateTime.of(2026, 11, 20, 12, 0);

        // Alice: lab1 = 10.0 (t1), lab2 = 8.0 (t2) => avg 9.0, achievedAt = t2, attempts = 2
        Submission a1 = createSubmission(101L, lab1, alice, Submission.Status.ACCEPTED, 10.0, 1);
        Submission a2 = createSubmission(102L, lab2, alice, Submission.Status.WRONG_ANSWER, 8.0, 1);

        // Bob: lab1 = 10.0 (t1), lab2 = 8.0 (t3, later than Alice) => avg 9.0, achievedAt = t3, attempts = 2
        Submission b1 = createSubmission(201L, lab1, bob, Submission.Status.ACCEPTED, 10.0, 1);
        Submission b2 = createSubmission(202L, lab2, bob, Submission.Status.WRONG_ANSWER, 8.0, 1);

        // Charlie: lab1 = 10.0 (t1), lab2 = 8.0 (t2, same as Alice) but 3 attempts (extra 5.0 attempt)
        Submission c1 = createSubmission(301L, lab1, charlie, Submission.Status.ACCEPTED, 10.0, 1);
        Submission c2 = createSubmission(302L, lab2, charlie, Submission.Status.WRONG_ANSWER, 5.0, 1);
        Submission c3 = createSubmission(303L, lab2, charlie, Submission.Status.WRONG_ANSWER, 8.0, 2);

        when(submissionRepository.findByAssignmentIdInAndIsTestRunFalse(List.of(10L, 11L)))
                .thenReturn(List.of(a1, a2, b1, b2, c1, c2, c3));

        GradingRun rA1 = createRun(1001L, a1, t1);
        GradingRun rA2 = createRun(1002L, a2, t2);
        GradingRun rB1 = createRun(2001L, b1, t1);
        GradingRun rB2 = createRun(2002L, b2, t3);
        GradingRun rC1 = createRun(3001L, c1, t1);
        GradingRun rC2 = createRun(3002L, c2, t1);
        GradingRun rC3 = createRun(3003L, c3, t2);

        when(gradingRunRepository.findBySubmission_IdIn(anyList()))
                .thenReturn(List.of(rA1, rA2, rB1, rB2, rC1, rC2, rC3));

        when(submissionTestRepository.countPassedByGradingRunIds(anyList())).thenReturn(List.of(
                new Object[] { 1001L, 5L },
                new Object[] { 1002L, 4L },
                new Object[] { 2001L, 5L },
                new Object[] { 2002L, 4L },
                new Object[] { 3001L, 5L },
                new Object[] { 3002L, 2L },
                new Object[] { 3003L, 4L }
        ));

        CourseLeaderboardService.LeaderboardResponseDto result = leaderboardService.getCourseLeaderboard(1L);

        assertEquals(2, result.totalAssignments());
        assertEquals(10L, result.totalTests());
        assertEquals(4, result.entries().size()); // lecturer excluded, dave included

        // Rank 1: Alice (9.0, achievedAt t2, 2 attempts)
        assertEquals("alice", result.entries().get(0).username());
        assertEquals(1, result.entries().get(0).rank());
        assertEquals(9.0, result.entries().get(0).bestScore());
        assertEquals(9L, result.entries().get(0).testsPassed());
        assertEquals(2, result.entries().get(0).attempts());

        // Rank 2: Charlie (9.0, achievedAt t2, 3 attempts — loses to Alice on attempts)
        assertEquals("charlie", result.entries().get(1).username());
        assertEquals(2, result.entries().get(1).rank());
        assertEquals(3, result.entries().get(1).attempts());

        // Rank 3: Bob (9.0, achievedAt t3 — loses to Alice & Charlie on achievedAt)
        assertEquals("bob", result.entries().get(2).username());
        assertEquals(3, result.entries().get(2).rank());

        // Rank 4: Dave (0 submissions -> 0.0)
        assertEquals("dave", result.entries().get(3).username());
        assertEquals(4, result.entries().get(3).rank());
        assertEquals(0.0, result.entries().get(3).bestScore());
        assertEquals(0, result.entries().get(3).attempts());
        assertNull(result.entries().get(3).lastActiveAt());
    }

    @Test
    void getCourseLeaderboard_filteredBySingleAssignment_returnsOnlyThatAssignment() {
        Course course = new Course("CS201", "Data Structures", "Desc");
        ReflectionTestUtils.setField(course, "id", 1L);

        User lecturer = createUser(1L, "dr.lan", User.Role.LECTURER);
        User alice = createUser(2L, "alice", User.Role.STUDENT);
        Assignment lab1 = createAssignment(10L, course, lecturer, "LAB1", Assignment.AssignmentStatus.PUBLISHED);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(courseUserRepository.findByCourseId(1L)).thenReturn(List.of(new CourseUser(course, alice)));
        when(assignmentRepository.findById(10L)).thenReturn(Optional.of(lab1));
        when(testRepository.countTestsByAssignmentIds(List.of(10L))).thenReturn(List.<Object[]>of(
                new Object[] { 10L, 5L }
        ));

        LocalDateTime t1 = LocalDateTime.of(2026, 11, 20, 10, 0);
        Submission a1 = createSubmission(101L, lab1, alice, Submission.Status.ACCEPTED, 10.0, 1);
        GradingRun rA1 = createRun(1001L, a1, t1);

        when(submissionRepository.findByAssignmentIdInAndIsTestRunFalse(List.of(10L))).thenReturn(List.of(a1));
        when(gradingRunRepository.findBySubmission_IdIn(List.of(101L))).thenReturn(List.of(rA1));
        when(submissionTestRepository.countPassedByGradingRunIds(List.of(1001L))).thenReturn(List.<Object[]>of(
                new Object[] { 1001L, 5L }
        ));

        CourseLeaderboardService.LeaderboardResponseDto result = leaderboardService.getCourseLeaderboard(1L, 10L);

        assertEquals(10L, result.assignmentId());
        assertEquals("LAB1", result.assignmentCode());
        assertEquals(1, result.totalAssignments());
        assertEquals(5L, result.totalTests());
        assertEquals(10.0, result.entries().get(0).bestScore());
    }

    @Test
    void getCourseLeaderboard_filteredByDraftAssignment_throwsNotFound() {
        Course course = new Course("CS201", "Data Structures", "Desc");
        ReflectionTestUtils.setField(course, "id", 1L);

        User lecturer = createUser(1L, "dr.lan", User.Role.LECTURER);
        Assignment draft = createAssignment(12L, course, lecturer, "DRAFT1", Assignment.AssignmentStatus.DRAFT);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(courseUserRepository.findByCourseId(1L)).thenReturn(List.of());
        when(assignmentRepository.findById(12L)).thenReturn(Optional.of(draft));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> leaderboardService.getCourseLeaderboard(1L, 12L)
        );
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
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
