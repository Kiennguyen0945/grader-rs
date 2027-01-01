package com.example.demo.submission;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.assignment.Assignment;
import com.example.demo.assignment.AssignmentRepository;
import com.example.demo.course.Course;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.gradingrun.GradingRun;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.rabbitmq.SubmissionProducer;
import com.example.demo.submissiontest.SubmissionTestRepository;
import com.example.demo.test.TestRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

class SubmissionServiceTest {

    private SubmissionRepository submissionRepository;
    private AssignmentRepository assignmentRepository;
    private UserRepository userRepository;
    private CourseUserRepository courseUserRepository;
    private GradingRunRepository gradingRunRepository;
    private SubmissionTestRepository submissionTestRepository;
    private TestRepository testRepository;
    private SubmissionProducer producer;
    private SubmissionService submissionService;

    private Course course;
    private User lecturer;
    private User student;
    private Assignment draftAssignment;

    @BeforeEach
    void setUp() {
        submissionRepository = mock(SubmissionRepository.class);
        assignmentRepository = mock(AssignmentRepository.class);
        userRepository = mock(UserRepository.class);
        courseUserRepository = mock(CourseUserRepository.class);
        gradingRunRepository = mock(GradingRunRepository.class);
        submissionTestRepository = mock(SubmissionTestRepository.class);
        testRepository = mock(TestRepository.class);
        producer = mock(SubmissionProducer.class);

        submissionService = new SubmissionService(
            submissionRepository,
            assignmentRepository,
            userRepository,
            courseUserRepository,
            gradingRunRepository,
            submissionTestRepository,
            testRepository,
            producer
        );

        course = mock(Course.class);
        when(course.getId()).thenReturn(1L);

        lecturer = new User("prof", User.Role.LECTURER, User.Status.ACTIVE, "pw");
        ReflectionTestUtils.setField(lecturer, "id", 10L);

        student = new User("stu", User.Role.STUDENT, User.Status.ACTIVE, "pw");
        ReflectionTestUtils.setField(student, "id", 20L);

        draftAssignment = new Assignment(
            course,
            lecturer,
            "HW1",
            "Homework 1",
            Assignment.AssignmentStatus.DRAFT,
            "desc",
            3,
            null,
            null,
            Set.of(Assignment.ProgrammingLanguage.JAVA)
        );
        ReflectionTestUtils.setField(draftAssignment, "id", 100L);
    }

    @Test
    void lecturerCanCreateTestRunOnDraftAssignmentBypassingAttemptLimit() {
        com.example.demo.test.Test t1 = new com.example.demo.test.Test(
            draftAssignment, "T1", "1\n", "2\n", true, 1, 1000L, 65536L
        );
        ReflectionTestUtils.setField(t1, "id", 1L);
        draftAssignment.setComparisonMode(Assignment.ComparisonMode.EXACT);
        draftAssignment.setDriverCode("driver");

        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(draftAssignment));
        when(userRepository.findById(10L)).thenReturn(Optional.of(lecturer));
        when(testRepository.countByAssignmentId(100L)).thenReturn(2L);
        when(testRepository.findByAssignmentId(100L)).thenReturn(List.of(t1));
        when(submissionRepository.countByAssignmentIdAndUserIdAndIsTestRunTrue(100L, 10L)).thenReturn(5L);
        when(submissionRepository.save(any(Submission.class))).thenAnswer(inv -> {
            Submission s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 500L);
            return s;
        });
        when(gradingRunRepository.save(any(GradingRun.class))).thenAnswer(inv -> {
            GradingRun run = inv.getArgument(0);
            ReflectionTestUtils.setField(run, "id", 600L);
            ReflectionTestUtils.setField(run, "createdAt", LocalDateTime.now());
            return run;
        });

        SubmissionService.SubmissionResponseDto dto = submissionService.createTestRunByAssignmentIdAndUserId(
            100L, 10L, "class Main {}", Assignment.ProgrammingLanguage.JAVA
        );

        assertEquals(500L, dto.submissionId());
        assertTrue(dto.isTestRun());
        assertEquals(6, dto.attemptNumber());
        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(producer).send(eq(500L), eq(600L), jsonCaptor.capture());
        String json = jsonCaptor.getValue();
        assertTrue(json.contains("\"submissionId\":500"));
        assertTrue(json.contains("\"gradingRunId\":600"));
        assertTrue(json.contains("\"comparisonMode\":\"EXACT\""));
        assertTrue(json.contains("\"driverCode\":\"driver\""));
        assertTrue(json.contains("\"testId\":1"));
    }

    @Test
    void testRunRejectedWhenAssignmentHasNoTests() {
        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(draftAssignment));
        when(userRepository.findById(10L)).thenReturn(Optional.of(lecturer));
        when(testRepository.countByAssignmentId(100L)).thenReturn(0L);

        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> submissionService.createTestRunByAssignmentIdAndUserId(
                100L, 10L, "class Main {}", Assignment.ProgrammingLanguage.JAVA
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(producer, never()).send(any(), any(), any());
    }

    @Test
    void studentCannotCreateTestRun() {
        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(draftAssignment));
        when(userRepository.findById(20L)).thenReturn(Optional.of(student));

        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> submissionService.createTestRunByAssignmentIdAndUserId(
                100L, 20L, "class Main {}", Assignment.ProgrammingLanguage.JAVA
            )
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(producer, never()).send(any(), any(), any());
    }

    @Test
    void studentStillHitsAttemptLimitOnNormalSubmission() {
        Assignment published = new Assignment(
            course,
            lecturer,
            "HW2",
            "Homework 2",
            Assignment.AssignmentStatus.PUBLISHED,
            "desc",
            3,
            null,
            null,
            Set.of(Assignment.ProgrammingLanguage.JAVA)
        );
        ReflectionTestUtils.setField(published, "id", 101L);

        when(assignmentRepository.findById(101L)).thenReturn(Optional.of(published));
        when(userRepository.findById(20L)).thenReturn(Optional.of(student));
        when(courseUserRepository.existsByCourseIdAndUserId(1L, 20L)).thenReturn(true);
        when(submissionRepository.countByAssignmentIdAndUserIdAndIsTestRunFalse(101L, 20L)).thenReturn(3L);

        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> submissionService.createSubmissionByAssignmentIdAndUserId(
                101L, 20L, "class Main {}", Assignment.ProgrammingLanguage.JAVA
            )
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(producer, never()).send(any(), any(), any());
    }

    @Test
    void getSubmissionDetailDeniesStudentAccessToTestRun() {
        Submission testRun = new Submission(
            draftAssignment, lecturer, "class Main {}", Submission.Status.ACCEPTED,
            Assignment.ProgrammingLanguage.JAVA, 100.0, 1, true
        );
        ReflectionTestUtils.setField(testRun, "id", 700L);
        when(submissionRepository.findById(700L)).thenReturn(Optional.of(testRun));

        ResponseStatusException ex = assertThrows(
            ResponseStatusException.class,
            () -> submissionService.getSubmissionDetail(700L, 20L, false)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void getSubmissionDetailReturnsTestRunFlagForLecturer() {
        Submission testRun = new Submission(
            draftAssignment, lecturer, "class Main {}", Submission.Status.ACCEPTED,
            Assignment.ProgrammingLanguage.JAVA, 100.0, 1, true
        );
        ReflectionTestUtils.setField(testRun, "id", 700L);
        when(submissionRepository.findById(700L)).thenReturn(Optional.of(testRun));
        when(gradingRunRepository.findTopBySubmission_IdOrderByIdDesc(700L)).thenReturn(Optional.empty());
        when(testRepository.countByAssignmentId(100L)).thenReturn(0L);

        SubmissionService.SubmissionDetailResponseDto detail =
            submissionService.getSubmissionDetail(700L, 10L, true);

        assertTrue(detail.isTestRun());
        assertEquals(List.of(), detail.testResults());
    }

    @Test
    void normalSubmissionDefaultsIsTestRunFalse() {
        Submission normal = new Submission(
            draftAssignment, student, "class Main {}", Submission.Status.QUEUED,
            Assignment.ProgrammingLanguage.JAVA, null, 1
        );
        assertFalse(normal.isTestRun());
    }

    @Test
    void getTestRunsByAssignmentIdReturnsOnlyTestRuns() {
        Submission testRun = new Submission(
            draftAssignment, lecturer, "class Main {}", Submission.Status.ACCEPTED,
            Assignment.ProgrammingLanguage.JAVA, 100.0, 1, true
        );
        ReflectionTestUtils.setField(testRun, "id", 701L);
        when(assignmentRepository.existsById(100L)).thenReturn(true);
        when(submissionRepository.findByAssignmentIdAndIsTestRunTrueOrderByIdDesc(100L))
            .thenReturn(List.of(testRun));
        when(gradingRunRepository.findBySubmission_Assignment_Id(100L)).thenReturn(List.of());

        List<SubmissionService.SubmissionResponseDto> results = submissionService.getTestRunsByAssignmentId(100L);

        assertEquals(1, results.size());
        assertTrue(results.get(0).isTestRun());
        assertEquals(701L, results.get(0).submissionId());
    }

    @Test
    void getSubmissionsByAssignmentIdExcludesTestRuns() {
        Submission normal = new Submission(
            draftAssignment, student, "class Main {}", Submission.Status.ACCEPTED,
            Assignment.ProgrammingLanguage.JAVA, 100.0, 1, false
        );
        ReflectionTestUtils.setField(normal, "id", 801L);
        when(submissionRepository.findByAssignmentIdAndIsTestRunFalseOrderByIdDesc(100L))
            .thenReturn(List.of(normal));
        when(gradingRunRepository.findBySubmission_Assignment_Id(100L)).thenReturn(List.of());

        List<SubmissionService.SubmissionResponseDto> results =
            submissionService.getSubmissionsByAssignmentId(100L, 10L, true);

        assertEquals(1, results.size());
        assertFalse(results.get(0).isTestRun());
        assertEquals(801L, results.get(0).submissionId());
    }
}
