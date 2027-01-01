package com.example.grader_worker.rabbitmq;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.example.grader_worker.grading.GradingException;
import com.example.grader_worker.grading.GradingService;

@Component
public class SubmissionConsumer {
    private final GradingService gradingService;
    private final GradingResultProducer gradingResultProducer;

    public SubmissionConsumer(
        GradingService gradingService,
        GradingResultProducer gradingResultProducer
    ) {
        this.gradingService = gradingService;
        this.gradingResultProducer = gradingResultProducer;
    }

    @RabbitListener(queues = "submission.queue")
    public void receiveMessage(SubmissionGradingMessage message) {
        try {
            gradingService.grade(
                message.submissionId(),
                message.gradingRunId(),
                message.requestJson()
            );
        } catch (GradingException e) {
            gradingResultProducer.sendStatus(
                message.submissionId(),
                message.gradingRunId(),
                e.getStatus(),
                "FAILED",
                null,
                e.getMessage()
            );
        } catch (Exception e) {
            // Let Spring AMQP retry (and RabbitMQ redeliver); DLQ handler notifies backend if retries exhaust.
            throw new IllegalStateException("Grading failed", e);
        }
    }

    @RabbitListener(queues = RabbitMQConfig.DLQ)
    public void handleDeadLetter(SubmissionGradingMessage message) {
        gradingResultProducer.sendStatus(
            message.submissionId(),
            message.gradingRunId(),
            "SYSTEM_ERROR",
            "FAILED",
            null,
            "Grading failed after retries."
        );
    }

    public record SubmissionGradingMessage(
        Long submissionId,
        Long gradingRunId,
        String requestJson
    ) {}
}
