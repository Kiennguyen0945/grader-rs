package com.example.grader_worker.grading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import com.example.grader_worker.config.KubernetesJobService;
import com.example.grader_worker.rabbitmq.GradingResultProducer;

class GradingServiceTest {

    @Mock
    private KubernetesJobService kubernetesJobService;

    @Mock
    private GradingResultProducer gradingResultProducer;

    private GradingService gradingService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        gradingService = new GradingService(kubernetesJobService, gradingResultProducer);
    }

    @Test
    void grade_sendsRunningThenRawRunnerResult() {
        String requestJson = "{\"submission\":{\"submissionId\":1}}";
        String resultJson = "{\"submission\":{\"status\":\"ACCEPTED\"}}";
        when(kubernetesJobService.createJob(1L, 10L, requestJson)).thenReturn(resultJson);

        gradingService.grade(1L, 10L, requestJson);

        InOrder order = inOrder(gradingResultProducer, kubernetesJobService);
        order.verify(gradingResultProducer).sendStatus(1L, 10L, "RUNNING", "RUNNING", null, null);
        order.verify(kubernetesJobService).createJob(1L, 10L, requestJson);
        order.verify(gradingResultProducer).sendResult(1L, 10L, resultJson);
    }

    @Test
    void grade_whenRequestJsonMissing_throwsGradingException() {
        GradingException exception = assertThrows(
            GradingException.class,
            () -> gradingService.grade(1L, 10L, "  ")
        );

        assertEquals("SYSTEM_ERROR", exception.getStatus());
        verifyNoInteractions(kubernetesJobService, gradingResultProducer);
    }
}
