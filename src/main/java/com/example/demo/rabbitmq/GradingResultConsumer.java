package com.example.demo.rabbitmq;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.grading.GradingResultResponse;
import com.example.demo.grading.SubmissionTestResponse;
import com.example.demo.gradingrun.GradingRun;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.submission.Submission;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.submissiontest.SubmissionTest;
import com.example.demo.submissiontest.SubmissionTestRepository;
import com.example.demo.test.Test;
import com.example.demo.test.TestRepository;

import tools.jackson.databind.ObjectMapper;

@Component
public class GradingResultConsumer {

    private final GradingRunRepository gradingRunRepository;
    private final SubmissionRepository submissionRepository;
    private final SubmissionTestRepository submissionTestRepository;
    private final TestRepository testRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GradingResultConsumer(
        GradingRunRepository gradingRunRepository,
        SubmissionRepository submissionRepository,
        SubmissionTestRepository submissionTestRepository,
        TestRepository testRepository,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.gradingRunRepository = gradingRunRepository;
        this.submissionRepository = submissionRepository;
        this.submissionTestRepository = submissionTestRepository;
        this.testRepository = testRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @RabbitListener(queues = RabbitMQConfig.SUBMISSION_RESULT_QUEUE)
    @Transactional
    public void receiveResult(GradingResultMessage message) {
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
        if (!submission.getId().equals(message.submissionId())) {
            throw new IllegalStateException("GradingRun does not belong to Submission");
        }

        if (message.resultJson() != null && !message.resultJson().isBlank()) {
            applyRunnerResult(submission, gradingRun, message.resultJson());
        } else {
            applyStatusUpdate(submission, gradingRun, message);
        }

        submissionRepository.save(submission);
        gradingRunRepository.save(gradingRun);

        messagingTemplate.convertAndSend(
            "/topic/submissions/" + submission.getId(),
            new SubmissionStatusConsumer.SubmissionStatusMessage(
                submission.getId(),
                gradingRun.getId(),
                submission.getStatus().name(),
                gradingRun.getStatus().name(),
                submission.getGrade()
            )
        );
    }

    private void applyRunnerResult(Submission submission, GradingRun gradingRun, String resultJson) {
        GradingResultResponse response = objectMapper.readValue(resultJson, GradingResultResponse.class);

        Submission.Status submissionStatus = toSubmissionStatus(response.submission().status());
        if (submissionStatus != null) {
            submission.setStatus(submissionStatus);
        }
        if (response.submission().submissionGrade() != null) {
            submission.setGrade(response.submission().submissionGrade());
        }

        GradingRun.Status runStatus = toGradingRunStatus(response.gradingRun().status());
        if (runStatus != null) {
            gradingRun.setStatus(runStatus);
        }
        if (response.gradingRun().gradingRunGrade() != null) {
            gradingRun.setGrade(response.gradingRun().gradingRunGrade());
        }
        if (response.gradingRun().startedAt() != null) {
            gradingRun.setStartedAt(response.gradingRun().startedAt());
        }
        if (response.gradingRun().finishedAt() != null) {
            gradingRun.setFinishedAt(response.gradingRun().finishedAt());
        }
        gradingRun.setErrorString(response.gradingRun().errorString());

        List<SubmissionTestResponse> testResponses = response.submissionTestResponses();
        if (testResponses != null) {
            for (SubmissionTestResponse current : testResponses) {
                Long testId = current.testId();
                Test test = testRepository.findById(testId)
                    .orElseThrow(() -> new IllegalStateException("Test not found with id: " + testId));
                SubmissionTest submissionTest = new SubmissionTest(
                    test,
                    gradingRun,
                    toSubmissionTestStatus(current.status()),
                    current.actualOutput(),
                    current.memoryUsedKib(),
                    current.executionTimeMs()
                );
                submissionTest.setStderr(current.stderr());
                submissionTestRepository.save(submissionTest);
            }
        }
    }

    private void applyStatusUpdate(Submission submission, GradingRun gradingRun, GradingResultMessage message) {
        Submission.Status submissionStatus = toSubmissionStatus(message.submissionStatus());
        if (submissionStatus != null) {
            submission.setStatus(submissionStatus);
        }
        if (message.grade() != null) {
            submission.setGrade(message.grade());
        }

        GradingRun.Status runStatus = toGradingRunStatus(message.gradingRunStatus());
        if (runStatus != null) {
            gradingRun.setStatus(runStatus);
            if (runStatus == GradingRun.Status.RUNNING && gradingRun.getStartedAt() == null) {
                gradingRun.setStartedAt(LocalDateTime.now());
            } else if (runStatus == GradingRun.Status.FAILED) {
                gradingRun.setFinishedAt(LocalDateTime.now());
            }
        }
        if (message.errorMessage() != null) {
            gradingRun.setErrorString(message.errorMessage());
        }
    }

    private Submission.Status toSubmissionStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return Submission.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return Submission.Status.SYSTEM_ERROR;
        }
    }

    private GradingRun.Status toGradingRunStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return GradingRun.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return GradingRun.Status.FAILED;
        }
    }

    private SubmissionTest.Status toSubmissionTestStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return SubmissionTest.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return SubmissionTest.Status.SYSTEM_ERROR;
        }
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
