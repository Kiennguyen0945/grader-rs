package com.example.grader_worker.rabbitmq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.grader_worker.assignment.Assignment;
import com.example.grader_worker.grading.GradingException;
import com.example.grader_worker.grading.GradingService;
import com.example.grader_worker.gradingrun.GradingRun;
import com.example.grader_worker.gradingrun.GradingRunRepository;
import com.example.grader_worker.submission.Submission;
import com.example.grader_worker.submission.SubmissionRepository;

class SubmissionConsumerTest {

    @Mock
    private SubmissionRepository submissionRepository;

    @Mock
    private GradingRunRepository gradingRunRepository;

    @Mock
    private GradingService gradingService;

    @Mock
    private SubmissionStatusProducer submissionStatusProducer;

    private SubmissionConsumer consumer;
    private Submission submission;
    private GradingRun gradingRun;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        consumer = new SubmissionConsumer(
            submissionRepository,
            gradingRunRepository,
            gradingService,
            submissionStatusProducer
        );

        Assignment assignment = new Assignment("A1", "Test", Assignment.AssignmentStatus.PUBLISHED);
        submission = new Submission(
            assignment,
            "public class Main {}",
            Submission.Status.QUEUED,
            Submission.ProgrammingLanguage.JAVA,
            null,
            1
        );
        gradingRun = new GradingRun(submission, "Initial");
        when(gradingRunRepository.findByIdWithSubmission(10L)).thenReturn(Optional.of(gradingRun));
    }

    @Test
    void retryableException_keepsGradingRunRunningAndRethrows() throws Exception {
        doAnswer(inv -> {
            submission.setStatus(Submission.Status.RUNNING);
            gradingRun.setStatus(GradingRun.Status.RUNNING);
            throw new RuntimeException("Pod killed");
        }).when(gradingService).grade(submission, gradingRun, "{}");

        setId(submission, 1L);
        SubmissionConsumer.SubmissionGradingMessage msg =
            new SubmissionConsumer.SubmissionGradingMessage(1L, 10L, "{}");

        assertThrows(IllegalStateException.class, () -> consumer.receiveMessage(msg));
        assertEquals(Submission.Status.RUNNING, submission.getStatus());
        assertEquals(GradingRun.Status.RUNNING, gradingRun.getStatus());
        verify(submissionStatusProducer, never()).send(any(), any(), any(), any(), any());
    }

    @Test
    void gradingException_marksTerminalAndDoesNotRethrow() throws Exception {
        setId(submission, 1L);
        setId(gradingRun, 10L);
        doAnswer(inv -> {
            throw new GradingException(Submission.Status.TIME_LIMIT_EXCEEDED, "TLE");
        }).when(gradingService).grade(submission, gradingRun, "{}");

        consumer.receiveMessage(new SubmissionConsumer.SubmissionGradingMessage(1L, 10L, "{}"));

        assertEquals(Submission.Status.TIME_LIMIT_EXCEEDED, submission.getStatus());
        assertEquals(GradingRun.Status.FAILED, gradingRun.getStatus());
        assertNotNull(gradingRun.getFinishedAt());
        verify(submissionStatusProducer).send(1L, 10L, "TIME_LIMIT_EXCEEDED", "FAILED", null);
    }

    @Test
    void deadLetter_marksSystemErrorAndFailed() throws Exception {
        setId(submission, 1L);
        setId(gradingRun, 10L);
        submission.setStatus(Submission.Status.RUNNING);
        gradingRun.setStatus(GradingRun.Status.RUNNING);

        consumer.handleDeadLetter(new SubmissionConsumer.SubmissionGradingMessage(1L, 10L, "{}"));

        assertEquals(Submission.Status.SYSTEM_ERROR, submission.getStatus());
        assertEquals(GradingRun.Status.FAILED, gradingRun.getStatus());
        assertNotNull(gradingRun.getFinishedAt());
        verify(submissionStatusProducer).send(1L, 10L, "SYSTEM_ERROR", "FAILED", null);
    }

    private static void setId(Object target, Long id) throws Exception {
        var field = target.getClass().getDeclaredField("id");
        field.setAccessible(true);
        field.set(target, id);
    }
}
