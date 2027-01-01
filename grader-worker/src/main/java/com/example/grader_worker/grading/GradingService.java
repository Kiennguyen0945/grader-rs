package com.example.grader_worker.grading;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;

import com.example.grader_worker.gradingrun.GradingRun;
import com.example.grader_worker.gradingrun.GradingRunRepository;
import com.example.grader_worker.submission.Submission;
import com.example.grader_worker.submission.SubmissionRepository;
import com.example.grader_worker.submissiontest.SubmissionTest;
import com.example.grader_worker.submissiontest.SubmissionTestRepository;
import com.example.grader_worker.test.Test;
import com.example.grader_worker.test.TestRepository;
import com.example.grader_worker.config.KubernetesJobService;
import com.example.grader_worker.model.GradingResultResponse;
import com.example.grader_worker.rabbitmq.SubmissionStatusProducer;
import com.example.grader_worker.model.SubmissionTestResponse;



@Service

public class GradingService {
    private final SubmissionTestRepository submissionTestRepository;
    private final SubmissionRepository submissionRepository;
    private final GradingRunRepository gradingRunRepository;
    private final TestRepository testRepository;
    private final KubernetesJobService kubernetesJobService;
    private final SubmissionStatusProducer submissionStatusProducer;

    public GradingService(
            SubmissionTestRepository submissionTestRepository, 
            SubmissionRepository submissionRepository, 
            GradingRunRepository gradingRunRepository,
            TestRepository testRepository, 
            KubernetesJobService kubernetesJobService, 
            SubmissionStatusProducer submissionStatusProducer) {
        this.submissionTestRepository = submissionTestRepository;
        this.submissionRepository = submissionRepository;
        this.gradingRunRepository = gradingRunRepository;
        this.testRepository = testRepository;
        this.kubernetesJobService = kubernetesJobService;
        this.submissionStatusProducer = submissionStatusProducer;
    }
   public void grade(Submission submission, GradingRun gradingRun, String requestJson) throws IOException {
        if (gradingRun.getStatus() == GradingRun.Status.COMPLETED
                || gradingRun.getStatus() == GradingRun.Status.FAILED) {
            return;
        }
        if (requestJson == null || requestJson.isBlank()) {
            submission.setStatus(Submission.Status.SYSTEM_ERROR);
            throw new IllegalStateException("Grading job request payload is missing.");
        }
        setSubmission(submission, Submission.Status.RUNNING, null);
        setGradingRun(gradingRun, GradingRun.Status.RUNNING, null, LocalDateTime.now(), null, null, null);

        submissionStatusProducer.send(
            submission.getId(),
            gradingRun.getId(),
            Submission.Status.RUNNING.name(),
            GradingRun.Status.RUNNING.name(),
            null
        );

        GradingResultResponse response = kubernetesJobService.createJob(submission.getId(), gradingRun.getId(), requestJson);

        setSubmission(submission, toSubmissionStatus(response.submission().status()), response.submission().submissionGrade());
        setGradingRun(gradingRun, toGradingRunStatus(response.gradingRun().status()), response.gradingRun().gradingRunGrade(), null, response.gradingRun().startedAt(), response.gradingRun().finishedAt(), response.gradingRun().errorString());
        List<SubmissionTestResponse> submissionTestResponses = response.submissionTestResponses();
        for(int i = 0; i < submissionTestResponses.size(); i++) {
            SubmissionTestResponse current = submissionTestResponses.get(i);
            Long testId = current.testId();
            Test test = testRepository.findById(testId)
            .orElseThrow(() -> new IllegalStateException("Test not found with id: " + testId));
            SubmissionTest submissionTest = new SubmissionTest(test, gradingRun, toSubmissionTestStatus(current.status()), current.actualOutput(), current.memoryUsedKib(), current.executionTimeMs());
            submissionTest.setStderr(current.stderr());
            submissionTestRepository.save(submissionTest);
        }

        submissionStatusProducer.send(
            submission.getId(),
            gradingRun.getId(),
            submission.getStatus().name(),
            gradingRun.getStatus().name(),
            submission.getGrade()
        );

   }

    private void setSubmission(Submission submission, Submission.Status status, Double submissionGrade) {
        if (submission == null) {
            return;
        }
        if (status != null) {
            submission.setStatus(status);
        }
        if (submissionGrade != null) {
            submission.setGrade(submissionGrade);
        }
        submissionRepository.save(submission);
    }

    private void setGradingRun(GradingRun gradingRun, GradingRun.Status status, Double gradingRunGrade, LocalDateTime createdAt, LocalDateTime startedAt, LocalDateTime finishedAt, String errorString) {
        if (gradingRun == null) {
            return;
        }
        if (status != null) {
            gradingRun.setStatus(status);
        }
        if (gradingRunGrade != null) {
            gradingRun.setGrade(gradingRunGrade);
        }
        if (createdAt != null) {
            gradingRun.setCreatedAt(createdAt);
        }
        if (startedAt != null) {
            gradingRun.setStartedAt(startedAt);
        }
        if (finishedAt != null) {
            gradingRun.setFinishedAt(finishedAt);
        }
        gradingRun.setErrorString(errorString);
        gradingRunRepository.save(gradingRun);
    }

    private Submission.Status toSubmissionStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }

        try {
            return Submission.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            // Fallback if the string doesn't match any enum constant
            System.out.print(e);
            return Submission.Status.SYSTEM_ERROR; // or return null;
        }
    }

    private GradingRun.Status toGradingRunStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }

        try {
            return GradingRun.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            // Fallback if the string doesn't match any enum constant
            System.out.print(e);
            return GradingRun.Status.FAILED; // or return null;
        }
    }

    private SubmissionTest.Status toSubmissionTestStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }

        try {
            return SubmissionTest.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            // Fallback if the string doesn't match any enum constant
            return SubmissionTest.Status.SYSTEM_ERROR; // or return null;
        }
    }
}
 

