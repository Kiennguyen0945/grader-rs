package com.example.grader_worker.rabbitmq;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
public class GradingResultProducer {
    private final RabbitTemplate rabbitTemplate;

    public GradingResultProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void sendStatus(
        Long submissionId,
        Long gradingRunId,
        String submissionStatus,
        String gradingRunStatus,
        Double grade,
        String errorMessage
    ) {
        send(new GradingResultMessage(
            submissionId,
            gradingRunId,
            submissionStatus,
            gradingRunStatus,
            grade,
            errorMessage,
            null
        ));
    }

    public void sendResult(Long submissionId, Long gradingRunId, String resultJson) {
        send(new GradingResultMessage(
            submissionId,
            gradingRunId,
            null,
            null,
            null,
            null,
            resultJson
        ));
    }

    private void send(GradingResultMessage message) {
        rabbitTemplate.convertAndSend(
            RabbitMQConfig.SUBMISSION_RESULT_EXCHANGE,
            RabbitMQConfig.SUBMISSION_RESULT_KEY,
            message
        );
    }

    public record GradingResultMessage(
        Long submissionId,
        Long gradingRunId,
        String submissionStatus,
        String gradingRunStatus,
        Double grade,
        String errorMessage,
        String resultJson
    ) {}
}
