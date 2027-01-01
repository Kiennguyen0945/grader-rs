package com.example.demo.submission;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.assignment.Assignment;
import com.example.demo.assignment.AssignmentRepository;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.grading.GradingJobRequest;
import com.example.demo.grading.GradingRunRequest;
import com.example.demo.grading.SubmissionRequest;
import com.example.demo.grading.TestRequest;
import com.example.demo.gradingrun.GradingRun;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.rabbitmq.SubmissionProducer;
import com.example.demo.submissiontest.SubmissionTest;
import com.example.demo.submissiontest.SubmissionTestRepository;
import com.example.demo.test.Test;
import com.example.demo.test.TestRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import jakarta.transaction.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;



@Service 
public class SubmissionService {

    private final SubmissionProducer producer;
    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final CourseUserRepository courseUserRepository;
    private final GradingRunRepository gradingRunRepository;
    private final SubmissionTestRepository submissionTestRepository;
    private final TestRepository testRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();
    public SubmissionService(
        SubmissionRepository submissionRepository,
        AssignmentRepository assignmentRepository,
        UserRepository userRepository,
        CourseUserRepository courseUserRepository,
        GradingRunRepository gradingRunRepository,
        SubmissionTestRepository submissionTestRepository,
        TestRepository testRepository,
        SubmissionProducer producer
    ) {
        this.submissionRepository = submissionRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.courseUserRepository = courseUserRepository;
        this.gradingRunRepository = gradingRunRepository;
        this.submissionTestRepository = submissionTestRepository;
        this.testRepository = testRepository;
        this.producer = producer;
    }

    @Transactional
    public SubmissionResponseDto createSubmissionByAssignmentIdAndUserId(
            Long assignmentId,
            Long userId,
            String sourceCode,
            Assignment.ProgrammingLanguage programmingLanguage
    ) {
        return createSubmissionInternal(assignmentId, userId, sourceCode, programmingLanguage, false);
    }

    @Transactional
    public SubmissionResponseDto createTestRunByAssignmentIdAndUserId(
            Long assignmentId,
            Long userId,
            String sourceCode,
            Assignment.ProgrammingLanguage programmingLanguage
    ) {
        return createSubmissionInternal(assignmentId, userId, sourceCode, programmingLanguage, true);
    }

    private SubmissionResponseDto createSubmissionInternal(
            Long assignmentId,
            Long userId,
            String sourceCode,
            Assignment.ProgrammingLanguage programmingLanguage,
            boolean isTestRun
    ) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Assignment Not Found."
            ));

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User Not Found."
            ));

        if (isTestRun) {
            if (user.getRole() != User.Role.LECTURER && user.getRole() != User.Role.ADMIN) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only lecturers or admins can run test submissions.");
            }
            if (testRepository.countByAssignmentId(assignmentId) == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignment has no test cases.");
            }
        } else if (user.getRole() == User.Role.STUDENT) {
            boolean isEnrolled = courseUserRepository.existsByCourseIdAndUserId(assignment.getCourse().getId(), userId);
            if (!isEnrolled) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not enrolled in this course.");
            }

            if (assignment.getAssignmentStatus() != Assignment.AssignmentStatus.PUBLISHED) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignment is not open for submission.");
            }

            LocalDateTime now = LocalDateTime.now();
            if (assignment.getOpeningTime() != null && now.isBefore(assignment.getOpeningTime())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignment submission period has not started yet.");
            }
            if (assignment.getClosingTime() != null && now.isAfter(assignment.getClosingTime())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignment deadline has passed.");
            }
        }

        if (sourceCode == null || sourceCode.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Source code is required."
            );
        }

        if (programmingLanguage == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Programming language is required."
            );
        }

        if (!assignment.getAllowedLanguages().contains(programmingLanguage)) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Programming language " + programmingLanguage + " is not allowed for this assignment."
            );
        }

        long previousAttempts = isTestRun
            ? submissionRepository.countByAssignmentIdAndUserIdAndIsTestRunTrue(assignmentId, userId)
            : submissionRepository.countByAssignmentIdAndUserIdAndIsTestRunFalse(assignmentId, userId);

        if (!isTestRun && user.getRole() == User.Role.STUDENT) {
            int maxLimit = assignment.getSubmissionLimit() != null ? assignment.getSubmissionLimit() : 3;
            if (previousAttempts >= maxLimit) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Submission attempt limit of " + maxLimit + " exceeded."
                );
            }
        }

        int attemptNumber = (int) previousAttempts + 1;

        List<Test> tests = testRepository.findByAssignmentId(assignmentId);
        if (tests.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Assignment has no test cases.");
        }

        Submission submission = new Submission(
            assignment,
            user,
            sourceCode,
            Submission.Status.QUEUED,
            programmingLanguage,
            null,
            attemptNumber,
            isTestRun
        );
        Submission savedSubmission = submissionRepository.save(submission);
        GradingRun gradingRun = new GradingRun(savedSubmission, null, null);
        GradingRun savedGradingRun = gradingRunRepository.save(gradingRun);
        String requestJson = buildGradingJobRequestJson(assignment, savedSubmission, savedGradingRun, tests);
        producer.send(savedSubmission.getId(), savedGradingRun.getId(), requestJson);
        return SubmissionResponseDto.fromEntity(
            savedSubmission, savedGradingRun.getCreatedAt()
        );
    }

    private String buildGradingJobRequestJson(
            Assignment assignment,
            Submission submission,
            GradingRun gradingRun,
            List<Test> tests
    ) {
        SubmissionRequest submissionRequest = new SubmissionRequest(
            submission.getId(),
            submission.getSourceCode(),
            submission.getProgrammingLanguage().name(),
            Submission.Status.RUNNING.name(),
            null
        );
        GradingRunRequest gradingRunRequest = new GradingRunRequest(
            gradingRun.getId(),
            GradingRun.Status.RUNNING.name(),
            null,
            gradingRun.getCreatedAt() != null ? gradingRun.getCreatedAt() : LocalDateTime.now(),
            null,
            null
        );
        List<TestRequest> testRequests = tests.stream()
            .map(test -> new TestRequest(
                test.getId(),
                test.getInput(),
                test.getExpectedOutput(),
                test.getTimeLimitMs(),
                test.getMemoryLimitKib()
            ))
            .toList();
        String comparisonMode = assignment.getComparisonMode() != null
            ? assignment.getComparisonMode().name()
            : Assignment.ComparisonMode.NORMALIZED_LINES.name();

        GradingJobRequest jobRequest = new GradingJobRequest(
            submissionRequest,
            gradingRunRequest,
            testRequests,
            comparisonMode,
            assignment.getFloatAbsEps(),
            assignment.getFloatRelEps(),
            assignment.getDriverCode()
        );
        return objectMapper.writeValueAsString(jobRequest);
    }

    public List<SubmissionResponseDto> getSubmissionsByAssignmentId(
        Long assignmentId,
        Long userId,
        boolean isLecturer
    ) {
        List<Submission> submissions = isLecturer
            ? submissionRepository.findByAssignmentIdAndIsTestRunFalseOrderByIdDesc(assignmentId)
            : submissionRepository.findByAssignmentIdAndUserIdAndIsTestRunFalse(assignmentId, userId);

        return toSubmissionResponseDtos(assignmentId, submissions);
    }

    public List<SubmissionResponseDto> getTestRunsByAssignmentId(Long assignmentId) {
        if (!assignmentRepository.existsById(assignmentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment Not Found.");
        }
        List<Submission> testRuns = submissionRepository.findByAssignmentIdAndIsTestRunTrueOrderByIdDesc(assignmentId);
        return toSubmissionResponseDtos(assignmentId, testRuns);
    }

    private List<SubmissionResponseDto> toSubmissionResponseDtos(Long assignmentId, List<Submission> submissions) {
        // Submission has no timestamp of its own; the first grading run created for it
        // marks when the code was received.
        Map<Long, LocalDateTime> submittedAt = new HashMap<>();
        for (GradingRun run : gradingRunRepository.findBySubmission_Assignment_Id(assignmentId)) {
            LocalDateTime createdAt = run.getCreatedAt();
            if (createdAt == null) {
                continue;
            }
            submittedAt.merge(run.getSubmission().getId(), createdAt,
                (existing, candidate) -> candidate.isBefore(existing) ? candidate : existing);
        }

        return submissions
            .stream()
            .map(submission -> SubmissionResponseDto.fromEntity(
                submission, submittedAt.get(submission.getId())))
            .toList();
    }

    public SubmissionDetailResponseDto getSubmissionDetail(Long submissionId, Long userId, boolean isLecturer) {
        Submission submission = submissionRepository.findById(submissionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission Not Found."));

        if (!isLecturer && (submission.isTestRun() || (userId != null && !submission.getUser().getId().equals(userId)))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to submission.");
        }

        GradingRun latestRun = gradingRunRepository.findTopBySubmission_IdOrderByIdDesc(submissionId).orElse(null);
        Long latestGradingRunId = latestRun != null ? latestRun.getId() : null;

        List<SubmissionTest> runTests = latestGradingRunId != null
            ? submissionTestRepository.findByGradingRun_Submission_IdAndGradingRun_Id(submissionId, latestGradingRunId)
            : List.of();

        int totalTests = (int) testRepository.countByAssignmentId(submission.getAssignment().getId());
        int passedTests = 0;
        for (SubmissionTest st : runTests) {
            if (st.getStatus() == SubmissionTest.Status.PASSED) {
                passedTests++;
            }
        }

        List<SubmissionTestResultDto> testResults = runTests.stream()
            .filter(st -> isLecturer || st.getTest().isPublic())
            .map(SubmissionTestResultDto::fromEntity)
            .toList();

        // Students only ever see the public sample tests; lecturers get the full run.
        List<SubmissionTestResultDto> sampleTestResults = runTests.stream()
            .filter(st -> st.getTest().isPublic())
            .map(SubmissionTestResultDto::fromEntity)
            .toList();

        LocalDateTime submittedAt = latestRun != null ? latestRun.getCreatedAt() : null;
        String errorString = latestRun != null ? latestRun.getErrorString() : null;

        return new SubmissionDetailResponseDto(
            submission.getId(),
            submission.getAssignment().getId(),
            submission.getUser().getId(),
            submission.getUser().getUsername(),
            submission.getSourceCode(),
            submission.getProgrammingLanguage(),
            submission.getStatus(),
            submission.getGrade(),
            submission.getAttemptNumber(),
            submission.isTestRun(),
            submittedAt,
            passedTests,
            totalTests,
            errorString,
            sampleTestResults,
            testResults
        );
    }

    public record SubmissionTestResultDto(
        Long testId,
        String testName,
        int displayOrder,
        SubmissionTest.Status status,
        String input,
        String expectedOutput,
        String actualOutput,
        Long executionTimeMs,
        Long memoryUsedKib,
        String stderr
    ) {
        public static SubmissionTestResultDto fromEntity(SubmissionTest st) {
            Test t = st.getTest();
            return new SubmissionTestResultDto(
                t.getId(),
                t.getName(),
                t.getDisplayOrder(),
                st.getStatus(),
                t.getInput(),
                t.getExpectedOutput(),
                st.getActualOutput(),
                st.getExecutionTimeMs(),
                st.getMemoryUsedKib(),
                st.getStderr()
            );
        }
    }

    public record SubmissionDetailResponseDto(
        Long submissionId,
        Long assignmentId,
        Long userId,
        String username,
        String sourceCode,
        Assignment.ProgrammingLanguage programmingLanguage,
        Submission.Status status,
        Double grade,
        Integer attemptNumber,
        boolean isTestRun,
        LocalDateTime submittedAt,
        int passedTests,
        int totalTests,
        String errorString,
        List<SubmissionTestResultDto> sampleTestResults,
        List<SubmissionTestResultDto> testResults
    ) {}

    public record SubmissionGradingMessage(Long submissionId, Long gradingRunId, String requestJson) {
    }

    public record SubmissionResponseDto(
        Long submissionId, 
        Long assignmentId, 
        Long userId,
        String username,
        String sourceCode, 
        Assignment.ProgrammingLanguage programmingLanguage,
        Submission.Status status,
        Double grade,
        Integer attemptNumber,
        boolean isTestRun,
        LocalDateTime submittedAt
    ) {
        public static SubmissionResponseDto fromEntity(Submission submission, LocalDateTime submittedAt) {
            return new SubmissionResponseDto(
                submission.getId(),
                submission.getAssignment().getId(),
                submission.getUser().getId(),
                submission.getUser().getUsername(),
                submission.getSourceCode(),
                submission.getProgrammingLanguage(),
                submission.getStatus(),
                submission.getGrade(),
                submission.getAttemptNumber(),
                submission.isTestRun(),
                submittedAt
            );
        }
    }
}

