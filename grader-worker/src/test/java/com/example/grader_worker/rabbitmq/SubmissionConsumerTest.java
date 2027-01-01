package com.example.grader_worker.rabbitmq;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.grader_worker.grading.GradingException;
import com.example.grader_worker.grading.GradingService;

class SubmissionConsumerTest {

    @Mock
    private GradingService gradingService;

    @Mock
    private GradingResultProducer gradingResultProducer;

    private SubmissionConsumer consumer;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        consumer = new SubmissionConsumer(gradingService, gradingResultProducer);
    }

    @Test
    void retryableException_rethrowsWithoutSendingTerminalStatus() {
        doThrow(new RuntimeException("Pod killed"))
            .when(gradingService).grade(1L, 10L, "{}");

        SubmissionConsumer.SubmissionGradingMessage msg =
            new SubmissionConsumer.SubmissionGradingMessage(1L, 10L, "{}");

        assertThrows(IllegalStateException.class, () -> consumer.receiveMessage(msg));
        verify(gradingResultProducer, never()).sendStatus(any(), any(), any(), any(), any(), any());
        verify(gradingResultProducer, never()).sendResult(any(), any(), any());
    }

    @Test
    void gradingException_sendsFailedStatusAndDoesNotRethrow() {
        doThrow(new GradingException("TIME_LIMIT_EXCEEDED", "TLE"))
            .when(gradingService).grade(1L, 10L, "{}");

        consumer.receiveMessage(new SubmissionConsumer.SubmissionGradingMessage(1L, 10L, "{}"));

        verify(gradingResultProducer).sendStatus(1L, 10L, "TIME_LIMIT_EXCEEDED", "FAILED", null, "TLE");
    }

    @Test
    void deadLetter_sendsSystemErrorFailedStatus() {
        consumer.handleDeadLetter(new SubmissionConsumer.SubmissionGradingMessage(1L, 10L, "{}"));

        verify(gradingResultProducer).sendStatus(
            1L, 10L, "SYSTEM_ERROR", "FAILED", null, "Grading failed after retries."
        );
    }
}
