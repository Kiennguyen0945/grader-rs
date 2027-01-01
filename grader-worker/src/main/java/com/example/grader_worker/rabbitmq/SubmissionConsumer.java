package com.example.grader_worker.rabbitmq;


import java.time.LocalDateTime;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import com.example.grader_worker.grading.GradingException;
import com.example.grader_worker.grading.GradingService;
import com.example.grader_worker.gradingrun.GradingRun;
import com.example.grader_worker.gradingrun.GradingRunRepository;
import com.example.grader_worker.submission.Submission;
import com.example.grader_worker.submission.SubmissionRepository;


@Component
public class SubmissionConsumer {
    private final SubmissionRepository submissionRepository;
    private final GradingRunRepository gradingRunRepository;
    private final GradingService gradingService;
    private final SubmissionStatusProducer submissionStatusProducer;

    public SubmissionConsumer(
        SubmissionRepository submissionRepository,
        GradingRunRepository gradingRunRepository,
        GradingService gradingService,
        SubmissionStatusProducer submissionStatusProducer) {
            this.submissionRepository = submissionRepository;
            this.gradingRunRepository = gradingRunRepository;
            this.gradingService = gradingService;
            this.submissionStatusProducer = submissionStatusProducer;
    }
    @RabbitListener(queues = "submission.queue")
    public void receiveMessage(SubmissionGradingMessage message) {
        GradingRun gradingRun = gradingRunRepository.findByIdWithSubmission(message.gradingRunId())
        .orElseThrow(() -> new IllegalStateException("GradingRun not found: " + message.gradingRunId()));
        Submission submission = gradingRun.getSubmission();
        if (!submission.getId().equals(message.submissionId())) {
            throw new IllegalStateException(
                "GradingRun does not belong to Submission"
            );
        }
        try {
            gradingService.grade(submission, gradingRun, message.requestJson());
            submissionRepository.save(submission);
            gradingRunRepository.save(gradingRun);
        }  catch (GradingException e) {
            submission.setStatus(e.getStatus());
            gradingRun.setStatus(GradingRun.Status.FAILED);
            gradingRun.setFinishedAt(LocalDateTime.now());
            submissionRepository.save(submission);
            gradingRunRepository.save(gradingRun);
            submissionStatusProducer.send(
                submission.getId(),
                gradingRun.getId(),
                submission.getStatus().name(),
                gradingRun.getStatus().name(),
                submission.getGrade()
            );
        }
        catch (Exception e) {
            // Keep GradingRun in RUNNING so Spring AMQP retries (and RabbitMQ redelivery)
            // can spawn a replacement K8s job; DLQ handler marks SYSTEM_ERROR if retries exhaust.
            throw new IllegalStateException("Grading failed", e);
        }
            
    }

    @RabbitListener(queues = RabbitMQConfig.DLQ)
    public void handleDeadLetter(SubmissionGradingMessage message) {
        GradingRun gradingRun = gradingRunRepository.findByIdWithSubmission(message.gradingRunId())
                .orElse(null);
        if (gradingRun == null) {
            return;
        }
        if (gradingRun.getStatus() == GradingRun.Status.COMPLETED
                || gradingRun.getStatus() == GradingRun.Status.FAILED) {
            return;
        }
        Submission submission = gradingRun.getSubmission();
        submission.setStatus(Submission.Status.SYSTEM_ERROR);
        gradingRun.setStatus(GradingRun.Status.FAILED);
        gradingRun.setFinishedAt(LocalDateTime.now());
        submissionRepository.save(submission);
        gradingRunRepository.save(gradingRun);
        submissionStatusProducer.send(
            submission.getId(),
            gradingRun.getId(),
            submission.getStatus().name(),
            gradingRun.getStatus().name(),
            submission.getGrade()
        );
    }
    public record SubmissionGradingMessage (
        Long submissionId,
        Long gradingRunId,
        String requestJson
    ) {}
}
