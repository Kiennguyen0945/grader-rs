package com.example.demo.rabbitmq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.demo.assignment.Assignment;
import com.example.demo.grading.GradingResultResponse;
import com.example.demo.grading.GradingRunResponse;
import com.example.demo.grading.SubmissionResponse;
import com.example.demo.grading.SubmissionTestResponse;
import com.example.demo.gradingrun.GradingRun;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.submission.Submission;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.submissiontest.SubmissionTest;
import com.example.demo.submissiontest.SubmissionTestRepository;
import com.example.demo.test.TestRepository;
import com.example.demo.user.User;

import tools.jackson.databind.ObjectMapper;

class GradingResultConsumerTest {

    private GradingRunRepository gradingRunRepository;
    private SubmissionRepository submissionRepository;
    private SubmissionTestRepository submissionTestRepository;
    private TestRepository testRepository;
    private SimpMessagingTemplate messagingTemplate;
    private GradingResultConsumer consumer;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private Submission submission;
    private GradingRun gradingRun;
    private com.example.demo.test.Test testCase;

    @BeforeEach
    void setUp() {
        gradingRunRepository = mock(GradingRunRepository.class);
        submissionRepository = mock(SubmissionRepository.class);
        submissionTestRepository = mock(SubmissionTestRepository.class);
        testRepository = mock(TestRepository.class);
        messagingTemplate = mock(SimpMessagingTemplate.class);

        consumer = new GradingResultConsumer(
            gradingRunRepository,
            submissionRepository,
            submissionTestRepository,
            testRepository,
            messagingTemplate
        );

        submission = new Submission(
            mock(Assignment.class),
            mock(User.class),
            "class Main {}",
            Submission.Status.QUEUED,
            Assignment.ProgrammingLanguage.JAVA,
            null,
            1
        );
        ReflectionTestUtils.setField(submission, "id", 1L);

        gradingRun = new GradingRun(submission, null, null);
        ReflectionTestUtils.setField(gradingRun, "id", 10L);

        testCase = new com.example.demo.test.Test(
            mock(Assignment.class), "T1", "", "ok", true, 1, 1000L, 65536L
        );
        ReflectionTestUtils.setField(testCase, "id", 100L);

        when(gradingRunRepository.findByIdWithSubmission(10L)).thenReturn(Optional.of(gradingRun));
        when(testRepository.findById(100L)).thenReturn(Optional.of(testCase));
    }

    @Test
    void receiveResult_persistsRunnerResultAndBroadcastsStatus() {
        LocalDateTime startedAt = LocalDateTime.now().minusSeconds(1);
        LocalDateTime finishedAt = LocalDateTime.now();
        GradingResultResponse runnerResult = new GradingResultResponse(
            new SubmissionResponse(1L, "JAVA", "ACCEPTED", 10.0),
            new GradingRunResponse(10L, "COMPLETED", 10.0, startedAt, finishedAt, null),
            List.of(new SubmissionTestResponse(10L, 100L, "PASSED", "ok", 2048L, 15L, "warn"))
        );
        String resultJson = objectMapper.writeValueAsString(runnerResult);

        consumer.receiveResult(new GradingResultConsumer.GradingResultMessage(
            1L, 10L, null, null, null, null, resultJson
        ));

        assertEquals(Submission.Status.ACCEPTED, submission.getStatus());
        assertEquals(10.0, submission.getGrade());
        assertEquals(GradingRun.Status.COMPLETED, gradingRun.getStatus());
        assertEquals(10.0, gradingRun.getGrade());

        ArgumentCaptor<SubmissionTest> testCaptor = ArgumentCaptor.forClass(SubmissionTest.class);
        verify(submissionTestRepository).save(testCaptor.capture());
        assertEquals(SubmissionTest.Status.PASSED, testCaptor.getValue().getStatus());
        assertEquals("ok", testCaptor.getValue().getActualOutput());
        assertEquals("warn", testCaptor.getValue().getStderr());

        verify(submissionRepository).save(submission);
        verify(gradingRunRepository).save(gradingRun);
        verify(messagingTemplate).convertAndSend(
            eq("/topic/submissions/1"),
            any(SubmissionStatusConsumer.SubmissionStatusMessage.class)
        );
    }

    @Test
    void receiveResult_appliesStatusOnlyUpdateForSystemError() {
        consumer.receiveResult(new GradingResultConsumer.GradingResultMessage(
            1L, 10L, "SYSTEM_ERROR", "FAILED", null, "Grading failed after retries.", null
        ));

        assertEquals(Submission.Status.SYSTEM_ERROR, submission.getStatus());
        assertEquals(GradingRun.Status.FAILED, gradingRun.getStatus());
        assertEquals("Grading failed after retries.", gradingRun.getErrorString());
        verify(submissionRepository).save(submission);
        verify(gradingRunRepository).save(gradingRun);
        verify(messagingTemplate).convertAndSend(
            eq("/topic/submissions/1"),
            any(SubmissionStatusConsumer.SubmissionStatusMessage.class)
        );
    }

    @Test
    void receiveResult_ignoresAlreadyCompletedRun() {
        gradingRun.setStatus(GradingRun.Status.COMPLETED);

        consumer.receiveResult(new GradingResultConsumer.GradingResultMessage(
            1L, 10L, "SYSTEM_ERROR", "FAILED", null, "late error", null
        ));

        verifyNoInteractions(submissionRepository, submissionTestRepository, messagingTemplate);
    }
}
