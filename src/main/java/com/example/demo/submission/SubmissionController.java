package com.example.demo.submission;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.assignment.Assignment;
import com.example.demo.user.CustomUserPrincipal;
import com.example.demo.user.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
@RequestMapping("/api")
public class SubmissionController {

    private final SubmissionService submissionService;


    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @PostMapping("/assignments/{assignmentId}/submissions")
    public SubmissionService.SubmissionResponseDto createSubmission(
            @PathVariable Long assignmentId,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            @Valid @RequestBody CreateSubmissionRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        return submissionService.createSubmissionByAssignmentIdAndUserId(
            assignmentId,
            principal.getId(),
            request.sourceCode(),
            request.programmingLanguage()
        );
    }

    @PostMapping("/assignments/{assignmentId}/test-runs")
    public SubmissionService.SubmissionResponseDto createTestRun(
            @PathVariable Long assignmentId,
            @AuthenticationPrincipal CustomUserPrincipal principal,
            @Valid @RequestBody CreateSubmissionRequest request
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        if (!principal.hasRole(User.Role.LECTURER) && !principal.hasRole(User.Role.ADMIN)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only lecturers or admins can run test submissions.");
        }
        return submissionService.createTestRunByAssignmentIdAndUserId(
            assignmentId,
            principal.getId(),
            request.sourceCode(),
            request.programmingLanguage()
        );
    }

    @GetMapping("/assignments/{assignmentId}/test-runs")
    public List<SubmissionService.SubmissionResponseDto> getTestRuns(
            @PathVariable Long assignmentId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        if (principal == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
        }
        if (!principal.hasRole(User.Role.LECTURER) && !principal.hasRole(User.Role.ADMIN)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only lecturers or admins can view test runs.");
        }
        return submissionService.getTestRunsByAssignmentId(assignmentId);
    }

    @GetMapping("/assignments/{assignmentId}/submissions")
    public List<SubmissionService.SubmissionResponseDto> getSubmissions(
            @PathVariable Long assignmentId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        boolean isStaff = principal != null
                && (principal.hasRole(User.Role.LECTURER) || principal.hasRole(User.Role.ADMIN));
        Long userId = principal != null ? principal.getId() : null;
        return submissionService.getSubmissionsByAssignmentId(
            assignmentId,
            userId,
            isStaff
        );
    }

    @GetMapping("/submissions/{submissionId}")
    public SubmissionService.SubmissionDetailResponseDto getSubmissionById(
            @PathVariable Long submissionId,
            @AuthenticationPrincipal CustomUserPrincipal principal
    ) {
        boolean isStaff = principal != null
                && (principal.hasRole(User.Role.LECTURER) || principal.hasRole(User.Role.ADMIN));
        Long userId = principal != null ? principal.getId() : null;
        return submissionService.getSubmissionDetail(submissionId, userId, isStaff);
    }

    public record CreateSubmissionRequest(
            @NotBlank String sourceCode,
            @NotNull Assignment.ProgrammingLanguage programmingLanguage
    ) {
    }
}
