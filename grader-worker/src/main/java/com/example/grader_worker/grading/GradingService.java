package com.example.grader_worker.grading;

import org.springframework.stereotype.Service;

import com.example.grader_worker.config.KubernetesJobService;
import com.example.grader_worker.rabbitmq.GradingResultProducer;

@Service
public class GradingService {
    private final KubernetesJobService kubernetesJobService;
    private final GradingResultProducer gradingResultProducer;

    public GradingService(
        KubernetesJobService kubernetesJobService,
        GradingResultProducer gradingResultProducer
    ) {
        this.kubernetesJobService = kubernetesJobService;
        this.gradingResultProducer = gradingResultProducer;
    }

    public void grade(Long submissionId, Long gradingRunId, String requestJson) {
        if (requestJson == null || requestJson.isBlank()) {
            throw new GradingException("SYSTEM_ERROR", "Grading job request payload is missing.");
        }

        gradingResultProducer.sendStatus(
            submissionId,
            gradingRunId,
            "RUNNING",
            "RUNNING",
            null,
            null
        );

        String resultJson = kubernetesJobService.createJob(submissionId, gradingRunId, requestJson);
        gradingResultProducer.sendResult(submissionId, gradingRunId, resultJson);
    }
}
