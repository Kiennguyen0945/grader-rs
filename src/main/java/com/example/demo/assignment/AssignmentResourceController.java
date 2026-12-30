package com.example.demo.assignment;

import java.time.LocalDateTime;
import java.util.Set;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.course.CourseExportService;
import com.example.demo.user.CustomUserPrincipal;
import com.example.demo.user.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentResourceController {

    private final AssignmentService assignmentService;
    private final CourseExportService courseExportService;

    public AssignmentResourceController(
            AssignmentService assignmentService,
            CourseExportService courseExportService) {
        this.assignmentService = assignmentService;
        this.courseExportService = courseExportService;
    }

    /** Preview the accepted float range for a sample expected value and tolerance pair. */
    @GetMapping("/float-tolerance/preview")
    public FloatToleranceHelper.AcceptedRange previewFloatTolerance(
            @RequestParam double expected,
            @RequestParam(required = false) Double absEps,
            @RequestParam(required = false) Double relEps) {
        try {
            return FloatToleranceHelper.acceptedRange(expected, absEps, relEps);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    @GetMapping("/{assignmentId}")
    public AssignmentService.AssignmentDetailResponseDto fetchSingleAssignment(
            @PathVariable Long assignmentId,
            @AuthenticationPrincipal CustomUserPrincipal principal) {
        boolean isStaff = principal != null
                && (principal.hasRole(User.Role.LECTURER) || principal.hasRole(User.Role.ADMIN));
        Long userId = principal != null ? principal.getId() : null;
        return assignmentService.fetchAssignmentWorkspaceDetail(assignmentId, userId, isStaff);
    }


    @PatchMapping("/{assignmentId}")
    public AssignmentService.AssignmentResponseDto partialUpdateAssignment(
            @PathVariable Long assignmentId,
            @Valid @RequestBody UpdateAssignmentRequest request) {

        return assignmentService.partialUpdateAssignment(
                assignmentId,
                request.code(),
                request.title(),
                request.assignmentStatus(),
                request.description(),
                request.submissionLimit(),
                request.openingTime(),
                request.closingTime(),
                request.allowedLanguages(),
                request.comparisonMode(),
                request.floatAbsEps(),
                request.floatRelEps(),
                request.clearFloatAbsEps(),
                request.clearFloatRelEps(),
                request.starterCode(),
                request.driverCode(),
                request.driverCodePublic()
        );
    }

    @DeleteMapping("/{assignmentId}")
    public void deleteAssignment(@PathVariable Long assignmentId) {
        assignmentService.deleteAssignment(assignmentId);
    }

    /** Lecturer/admin export: all enrolled students' best results for this assignment as CSV. */
    @GetMapping("/{assignmentId}/results/export")
    public ResponseEntity<byte[]> exportAssignmentResults(@PathVariable Long assignmentId) {
        CourseExportService.CsvExportResult export = courseExportService.exportAssignmentResultsCsv(assignmentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(export.filename()).build().toString())
                .body(export.content());
    }

    public record UpdateAssignmentRequest(
            @Size(max = 50)
            String code,

            @Size(max = 200)
            String title,

            Assignment.AssignmentStatus assignmentStatus,

            String description,

            Integer submissionLimit,

            LocalDateTime openingTime,

            LocalDateTime closingTime,

            Set<Assignment.ProgrammingLanguage> allowedLanguages,

            Assignment.ComparisonMode comparisonMode,

            Double floatAbsEps,

            Double floatRelEps,

            Boolean clearFloatAbsEps,

            Boolean clearFloatRelEps,

            String starterCode,

            String driverCode,

            Boolean driverCodePublic
    ) {
        public UpdateAssignmentRequest(
                String code, String title, Assignment.AssignmentStatus assignmentStatus,
                String description, Integer submissionLimit, LocalDateTime openingTime,
                LocalDateTime closingTime, Set<Assignment.ProgrammingLanguage> allowedLanguages,
                Assignment.ComparisonMode comparisonMode, Double floatAbsEps, Double floatRelEps,
                Boolean clearFloatAbsEps, Boolean clearFloatRelEps, String starterCode,
                String driverCode) {
            this(code, title, assignmentStatus, description, submissionLimit, openingTime,
                    closingTime, allowedLanguages, comparisonMode, floatAbsEps, floatRelEps,
                    clearFloatAbsEps, clearFloatRelEps, starterCode, driverCode, null);
        }
    }
}