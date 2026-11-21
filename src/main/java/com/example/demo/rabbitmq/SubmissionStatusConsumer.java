package com.example.demo.rabbitmq;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
public class SubmissionStatusConsumer {

    private final SimpMessagingTemplate messagingTemplate;

    public SubmissionStatusConsumer(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @RabbitListener(queues = RabbitMQConfig.SUBMISSION_STATUS_QUEUE)
    public void receiveMessage(SubmissionStatusMessage message) {
        messagingTemplate.convertAndSend(
            "/topic/submissions/" + message.submissionId(),
            message
        );
    }

    public record SubmissionStatusMessage(
        Long submissionId,
        Long gradingRunId,
        String submissionStatus,
        String gradingRunStatus,
        Double grade
    ) {}
}
