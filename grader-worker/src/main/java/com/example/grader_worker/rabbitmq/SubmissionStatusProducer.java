package com.example.grader_worker.rabbitmq;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component 
public class SubmissionStatusProducer {
    private final RabbitTemplate rabbitTemplate;
    public SubmissionStatusProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }
    public void send(
        Long submissionId,
        Long gradingRunId,
        String submissionStatus,
        String gradingRunStatus,
        Double grade
    ) {
        SubmissionStatusMessage message = new SubmissionStatusMessage(
            submissionId,
            gradingRunId,
            submissionStatus,
            gradingRunStatus,
            grade
        );
        rabbitTemplate.convertAndSend(RabbitMQConfig.SUBMISSION_STATUS_EXCHANGE, RabbitMQConfig.SUBMISSION_STATUS_KEY, message);
    }

    public record SubmissionStatusMessage(
        Long submissionId,
        Long gradingRunId,
        String submissionStatus,
        String gradingRunStatus,
        Double grade
    ) {}

    
}
