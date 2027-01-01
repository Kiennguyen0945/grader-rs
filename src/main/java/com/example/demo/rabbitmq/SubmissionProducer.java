package com.example.demo.rabbitmq;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import com.example.demo.submission.SubmissionService.SubmissionGradingMessage;



@Component 
public class SubmissionProducer {
    private final RabbitTemplate rabbitTemplate;
    public SubmissionProducer(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }
    public void send(Long submissionId, Long gradingRunId, String requestJson) {
     
        SubmissionGradingMessage message = new SubmissionGradingMessage(submissionId, gradingRunId, requestJson);
        rabbitTemplate.convertAndSend(
            "submission.exchange",
             "submission.key",
            message
        );
    }
}
