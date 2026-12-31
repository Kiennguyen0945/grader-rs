package com.example.grader_worker.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.grader_worker.assignment.Assignment;
import com.example.grader_worker.assignment.AssignmentRepository;
import com.example.grader_worker.config.KubernetesJobService;
import com.example.grader_worker.gradingrun.GradingRun;
import com.example.grader_worker.gradingrun.GradingRunRepository;
import com.example.grader_worker.model.GradingResultResponse;
import com.example.grader_worker.model.GradingRunResponse;
import com.example.grader_worker.model.SubmissionResponse;
import com.example.grader_worker.model.SubmissionTestResponse;
import com.example.grader_worker.rabbitmq.SubmissionStatusProducer;
import com.example.grader_worker.submission.Submission;
import com.example.grader_worker.submission.Submission.ProgrammingLanguage;
import com.example.grader_worker.submission.SubmissionRepository;
import com.example.grader_worker.submissiontest.SubmissionTest;
import com.example.grader_worker.submissiontest.SubmissionTestRepository;
import com.example.grader_worker.test.TestRepository;

class GradingServiceTest {

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private SubmissionTestRepository submissionTestRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private GradingRunRepository gradingRunRepository;

    @Mock
    private KubernetesJobService kubernetesJobService;

    @Mock
    private TestRepository testRepository;

    @Mock
    private SubmissionStatusProducer submissionStatusProducer;

    private GradingService gradingService;
    private Assignment assignment;
    private com.example.grader_worker.test.Test test;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        gradingService = new GradingService(
            assignmentRepository,
            submissionTestRepository,
            submissionRepository,
            gradingRunRepository,
            testRepository,
            kubernetesJobService,
            submissionStatusProducer
        );

        assignment = new Assignment(
            "A001",
            "Hello World",
            Assignment.AssignmentStatus.PUBLISHED
        );

        test = new com.example.grader_worker.test.Test(
            assignment, "Hello World", "", "Hello World", true, 1, 4000L, 256L * 1024
        );
        assignment.addTest(test);

        when(assignmentRepository.findByIdWithTests(nullable(Long.class)))
            .thenReturn(Optional.of(assignment));
    }

    @Test
    void grade_persistsRunnerResultAndPublishesStatusUpdates() throws IOException {
        Submission submission = new Submission(
            assignment,
            "public class Main {}",
            Submission.Status.QUEUED,
            ProgrammingLanguage.JAVA,
            null,
            1
        );
        GradingRun gradingRun = new GradingRun(submission, "test");
        LocalDateTime startedAt = LocalDateTime.now().minusSeconds(1);
        LocalDateTime finishedAt = LocalDateTime.now();

        GradingResultResponse response = new GradingResultResponse(
            new SubmissionResponse(null, ProgrammingLanguage.JAVA.name(), Submission.Status.ACCEPTED.name(), 10.0),
            new GradingRunResponse(null, GradingRun.Status.COMPLETED.name(), 10.0, startedAt, finishedAt, null),
            List.of(new SubmissionTestResponse(null, test.getId(), SubmissionTest.Status.PASSED.name(), "Hello World", 2048L, 15L, "warn"))
        );

        when(kubernetesJobService.createJob(nullable(Long.class), nullable(Long.class), any(String.class)))
            .thenReturn(response);
        when(testRepository.findById(nullable(Long.class)))
            .thenReturn(Optional.of(test));

        gradingService.grade(submission, gradingRun);

        assertEquals(Submission.Status.ACCEPTED, submission.getStatus());
        assertEquals(10.0, submission.getGrade());
        assertEquals(GradingRun.Status.COMPLETED, gradingRun.getStatus());
        assertEquals(10.0, gradingRun.getGrade());
        assertEquals(startedAt, gradingRun.getStartedAt());
        assertEquals(finishedAt, gradingRun.getFinishedAt());

        ArgumentCaptor<SubmissionTest> savedTestCaptor = ArgumentCaptor.forClass(SubmissionTest.class);
        verify(submissionTestRepository).save(savedTestCaptor.capture());
        SubmissionTest savedTest = savedTestCaptor.getValue();
        assertEquals(SubmissionTest.Status.PASSED, savedTest.getStatus());
        assertEquals("Hello World", savedTest.getActualOutput());
        assertEquals(2048L, savedTest.getMemoryUsedKib());
        assertEquals(15L, savedTest.getExecutionTimeMs());
        assertEquals("warn", savedTest.getStderr());

        InOrder order = inOrder(submissionStatusProducer);
        order.verify(submissionStatusProducer).send(
            nullable(Long.class), nullable(Long.class),
            eq(Submission.Status.RUNNING.name()), eq(GradingRun.Status.RUNNING.name()), eq(null)
        );
        order.verify(submissionStatusProducer).send(
            nullable(Long.class), nullable(Long.class),
            eq(Submission.Status.ACCEPTED.name()), eq(GradingRun.Status.COMPLETED.name()), eq(10.0)
        );
    }

    @Test
    void grade_whenAlreadyCompleted_skipsExecution() throws IOException {
        Submission submission = new Submission(
            assignment, "public class Main {}", Submission.Status.ACCEPTED, ProgrammingLanguage.JAVA, 10.0, 1
        );
        GradingRun gradingRun = new GradingRun(submission, "test");
        gradingRun.setStatus(GradingRun.Status.COMPLETED);

        gradingService.grade(submission, gradingRun);

        verifyNoInteractions(kubernetesJobService, submissionStatusProducer, submissionTestRepository);
    }

    @Test
    void grade_whenAlreadyFailed_skipsExecution() throws IOException {
        Submission submission = new Submission(
            assignment, "public class Main {}", Submission.Status.SYSTEM_ERROR, ProgrammingLanguage.JAVA, null, 1
        );
        GradingRun gradingRun = new GradingRun(submission, "test");
        gradingRun.setStatus(GradingRun.Status.FAILED);

        gradingService.grade(submission, gradingRun);

        verifyNoInteractions(kubernetesJobService, submissionStatusProducer, submissionTestRepository);
    }

    @Test
    void assignmentHasNoTestCase_returnsIllegalStateException() {
        Assignment assignmentWithoutTests = new Assignment(
            "A002",
            "Empty assignment",
            Assignment.AssignmentStatus.PUBLISHED
        );
        when(assignmentRepository.findByIdWithTests(null))
            .thenReturn(Optional.of(assignmentWithoutTests));

        Submission submission = new Submission(
            assignmentWithoutTests,
            "public class Main {}",
            Submission.Status.QUEUED,
            ProgrammingLanguage.JAVA,
            null,
            1
        );
        GradingRun gradingRun = new GradingRun(submission, "test");

        IllegalStateException exception = assertThrows(
            IllegalStateException.class,
            () -> gradingService.grade(submission, gradingRun)
        );

        assertEquals("Assignment has no test cases.", exception.getMessage());
        assertEquals(Submission.Status.SYSTEM_ERROR, submission.getStatus());
        verifyNoInteractions(kubernetesJobService);
    }
}
