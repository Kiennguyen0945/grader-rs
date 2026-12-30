package com.example.demo.assignment;

import com.example.demo.assignment.Assignment.AssignmentStatus;
import com.example.demo.assignment.Assignment.ComparisonMode;
import com.example.demo.assignment.Assignment.ProgrammingLanguage;
import com.example.demo.course.Course;
import com.example.demo.course.CourseRepository;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.test.Test;
import com.example.demo.test.TestRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class AssignmentService {

    private final AssignmentRepository assignmentRepository;
    private final CourseRepository courseRepository;
    private final CourseUserRepository courseUserRepository;
    private final UserRepository userRepository;
    private final TestRepository testRepository;
    private final SubmissionRepository submissionRepository;

    public AssignmentService(
            AssignmentRepository assignmentRepository,
            CourseRepository courseRepository,
            CourseUserRepository courseUserRepository,
            UserRepository userRepository,
            TestRepository testRepository,
            SubmissionRepository submissionRepository) {
        this.assignmentRepository = assignmentRepository;
        this.courseRepository = courseRepository;
        this.courseUserRepository = courseUserRepository;
        this.userRepository = userRepository;
        this.testRepository = testRepository;
        this.submissionRepository = submissionRepository;
    }

    @Transactional
    public AssignmentResponseDto createAssignment(
        Long courseId,
        Long userId,
        String code,
        String title,
        AssignmentStatus assignmentStatus,
        String description,
        Integer submissionLimit,
        LocalDateTime openingTime,
        LocalDateTime closingTime,
        Set<ProgrammingLanguage> allowedLanguages,
        ComparisonMode comparisonMode,
        Double floatAbsEps,
        Double floatRelEps,
        String starterCode,
        String driverCode
    ) {
        return createAssignment(
            courseId, userId, code, title, assignmentStatus, description,
            submissionLimit, openingTime, closingTime, allowedLanguages,
            comparisonMode, floatAbsEps, floatRelEps, starterCode, driverCode, false);
    }

    @Transactional
    public AssignmentResponseDto createAssignment(
        Long courseId,
        Long userId,
        String code,
        String title,
        AssignmentStatus assignmentStatus,
        String description,
        Integer submissionLimit,
        LocalDateTime openingTime,
        LocalDateTime closingTime,
        Set<ProgrammingLanguage> allowedLanguages,
        ComparisonMode comparisonMode,
        Double floatAbsEps,
        Double floatRelEps,
        String starterCode,
        String driverCode,
        Boolean driverCodePublic
    ) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course Not Found."));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User Not Found."));

        if (assignmentRepository.existsByCourseIdAndCode(course.getId(), code)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assignment with code " + code + " already exists in this course.");
        }

        Assignment assignment = new Assignment(
            course,
            user,
            code,
            title,
            assignmentStatus,
            description,
            submissionLimit,
            openingTime,
            closingTime,
            allowedLanguages
        );
        assignment.setComparisonMode(comparisonMode);
        assignment.setFloatAbsEps(floatAbsEps);
        assignment.setFloatRelEps(floatRelEps);
        assignment.setStarterCode(normalizeCode(starterCode));
        assignment.setDriverCode(normalizeCode(driverCode));
        assignment.setDriverCodePublic(Boolean.TRUE.equals(driverCodePublic));
        return toDto(assignmentRepository.save(assignment));
    }

    public List<AssignmentResponseDto> getAssignmentsByCourseIdAndUserId(Long courseId, Long userId) {
        return assignmentRepository.findByCourseIdAndUserId(courseId, userId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    public List<AssignmentResponseDto> getAssignmentsForCourse(Long courseId, Long userId, boolean isLecturer) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Course Not Found.");
        }

        if (!isLecturer) {
            boolean isEnrolled = courseUserRepository.existsByCourseIdAndUserId(courseId, userId);
            if (!isEnrolled) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not enrolled in this course.");
            }
            return assignmentRepository.findByCourseIdAndAssignmentStatus(courseId, AssignmentStatus.PUBLISHED)
                    .stream()
                    .map(this::toDto)
                    .toList();
        }

        return assignmentRepository.findByCourseId(courseId)
                .stream()
                .map(this::toDto)
                .toList();
    }

    public AssignmentResponseDto fetchSingleAssignment(Long id) {
        return assignmentRepository.findById(id)
                .map(this::toDto)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment Not Found."));
    }

    /** Adds the two aggregates the lecturer course page and dashboard show as columns. */
    private AssignmentResponseDto toDto(Assignment assignment) {
        return AssignmentResponseDto.fromEntity(
                assignment,
                (int) testRepository.countByAssignmentId(assignment.getId()),
                submissionRepository.countByAssignmentIdAndIsTestRunFalse(assignment.getId()));
    }

    public AssignmentDetailResponseDto fetchAssignmentWorkspaceDetail(Long id, Long userId, boolean isLecturer) {
        Assignment assignment = assignmentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment Not Found."));

        if (!isLecturer) {
            boolean isEnrolled = courseUserRepository.existsByCourseIdAndUserId(assignment.getCourse().getId(), userId);
            if (!isEnrolled) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User is not enrolled in this course.");
            }
            if (assignment.getAssignmentStatus() != AssignmentStatus.PUBLISHED) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment is not published.");
            }
        }

        List<SampleTestCaseDto> sampleTests = testRepository
                .findByAssignmentIdAndIsPublicTrueOrderByDisplayOrderAsc(id)
                .stream()
                .map(SampleTestCaseDto::fromEntity)
                .toList();

        return AssignmentDetailResponseDto.fromEntity(
                assignment,
                sampleTests,
                isLecturer || assignment.isDriverCodePublic());
    }


    @Transactional
    public AssignmentResponseDto partialUpdateAssignment(
            Long assignmentId,
            String code,
            String title,
            AssignmentStatus assignmentStatus,
            String description,
            Integer submissionLimit,
            LocalDateTime openingTime,
            LocalDateTime closingTime,
            Set<ProgrammingLanguage> allowedLanguages,
            ComparisonMode comparisonMode,
            Double floatAbsEps,
            Double floatRelEps,
            Boolean clearFloatAbsEps,
            Boolean clearFloatRelEps,
            String starterCode,
            String driverCode
    ) {
        return partialUpdateAssignment(
            assignmentId, code, title, assignmentStatus, description,
            submissionLimit, openingTime, closingTime, allowedLanguages,
            comparisonMode, floatAbsEps, floatRelEps, clearFloatAbsEps,
            clearFloatRelEps, starterCode, driverCode, null);
    }

    @Transactional
    public AssignmentResponseDto partialUpdateAssignment(
            Long assignmentId,
            String code,
            String title,
            AssignmentStatus assignmentStatus,
            String description,
            Integer submissionLimit,
            LocalDateTime openingTime,
            LocalDateTime closingTime,
            Set<ProgrammingLanguage> allowedLanguages,
            ComparisonMode comparisonMode,
            Double floatAbsEps,
            Double floatRelEps,
            Boolean clearFloatAbsEps,
            Boolean clearFloatRelEps,
            String starterCode,
            String driverCode,
            Boolean driverCodePublic
    ) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assignment Not Found."
                ));

        if (code != null && !code.equals(assignment.getCode())) {
            if (assignmentRepository.existsByCourseIdAndCode(
                    assignment.getCourse().getId(), code)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Assignment with code " + code
                                + " already exists in this course."
                );
            }

            assignment.setCode(code);
        }

        if (title != null) {
            assignment.setTitle(title);
        }

        if (assignmentStatus != null) {
            assignment.setAssignmentStatus(assignmentStatus);
        }

        if (description != null) {
            assignment.setDescription(description);
        }

        if (submissionLimit != null) {
            assignment.setSubmissionLimit(submissionLimit);
        }

        if (allowedLanguages != null) {
            assignment.setAllowedLanguages(allowedLanguages);
        }

        if (comparisonMode != null) {
            assignment.setComparisonMode(comparisonMode);
        }

        if (Boolean.TRUE.equals(clearFloatAbsEps)) {
            assignment.setFloatAbsEps(null);
        } else if (floatAbsEps != null) {
            assignment.setFloatAbsEps(floatAbsEps);
        }

        if (Boolean.TRUE.equals(clearFloatRelEps)) {
            assignment.setFloatRelEps(null);
        } else if (floatRelEps != null) {
            assignment.setFloatRelEps(floatRelEps);
        }

        if (starterCode != null) {
            assignment.setStarterCode(normalizeCode(starterCode));
        }

        if (driverCode != null) {
            assignment.setDriverCode(normalizeCode(driverCode));
        }

        if (driverCodePublic != null) {
            assignment.setDriverCodePublic(driverCodePublic);
        }

        if (openingTime != null || closingTime != null) {
            LocalDateTime newOpeningTime =
                    openingTime != null
                            ? openingTime
                            : assignment.getOpeningTime();

            LocalDateTime newClosingTime =
                    closingTime != null
                            ? closingTime
                            : assignment.getClosingTime();

            assignment.updateSchedule(newOpeningTime, newClosingTime);
        }
        return toDto(
                assignmentRepository.save(assignment)
        );
    }
    private static String normalizeCode(String code) {
        return (code == null || code.isBlank()) ? null : code;
    }

    @Transactional
    public void deleteAssignment(Long id) {
        if (!assignmentRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment Not Found");
        }
        assignmentRepository.deleteById(id);
    }

    public record SampleTestCaseDto(
            Long id,
            String name,
            String input,
            String expectedOutput,
            int displayOrder
    ) {
        public static SampleTestCaseDto fromEntity(Test test) {
            if (test == null) {
                return null;
            }
            return new SampleTestCaseDto(
                    test.getId(),
                    test.getName(),
                    test.getInput(),
                    test.getExpectedOutput(),
                    test.getDisplayOrder()
            );
        }
    }

    public record AssignmentDetailResponseDto(
            Long id,
            Long courseId,
            Long userId,
            String code,
            String title,
            AssignmentStatus assignmentStatus,
            String description,
            Integer submissionLimit,
            LocalDateTime openingTime,
            LocalDateTime closingTime,
            Set<ProgrammingLanguage> allowedLanguages,
            ComparisonMode comparisonMode,
            Double floatAbsEps,
            Double floatRelEps,
            String starterCode,
            String driverCode,
            boolean driverCodePublic,
            List<SampleTestCaseDto> sampleTestCases
    ) {
        public AssignmentDetailResponseDto(
                Long id, Long courseId, Long userId, String code, String title,
                AssignmentStatus assignmentStatus, String description, Integer submissionLimit,
                LocalDateTime openingTime, LocalDateTime closingTime,
                Set<ProgrammingLanguage> allowedLanguages, ComparisonMode comparisonMode,
                Double floatAbsEps, Double floatRelEps, String starterCode, String driverCode,
                List<SampleTestCaseDto> sampleTestCases) {
            this(id, courseId, userId, code, title, assignmentStatus, description,
                    submissionLimit, openingTime, closingTime, allowedLanguages,
                    comparisonMode, floatAbsEps, floatRelEps, starterCode, driverCode,
                    false, sampleTestCases);
        }

        public static AssignmentDetailResponseDto fromEntity(
                Assignment assignment,
                List<SampleTestCaseDto> sampleTestCases,
                boolean includeDriverCode) {
            if (assignment == null) {
                return null;
            }
            return new AssignmentDetailResponseDto(
                    assignment.getId(),
                    assignment.getCourse() != null ? assignment.getCourse().getId() : null,
                    assignment.getUser() != null ? assignment.getUser().getId() : null,
                    assignment.getCode(),
                    assignment.getTitle(),
                    assignment.getAssignmentStatus(),
                    assignment.getDescription(),
                    assignment.getSubmissionLimit(),
                    assignment.getOpeningTime(),
                    assignment.getClosingTime(),
                    assignment.getAllowedLanguages() != null ? Set.copyOf(assignment.getAllowedLanguages()) : Set.of(),
                    assignment.getComparisonMode(),
                    assignment.getFloatAbsEps(),
                    assignment.getFloatRelEps(),
                    assignment.getStarterCode(),
                    includeDriverCode ? assignment.getDriverCode() : null,
                    assignment.isDriverCodePublic(),
                    sampleTestCases != null ? sampleTestCases : List.of()
            );
        }
    }

    public record AssignmentResponseDto(
        Long id,
        Long courseId,
        Long userId,
        String code,
        String title,
        AssignmentStatus assignmentStatus,
        String description,
        Integer submissionLimit,
        LocalDateTime openingTime,
        LocalDateTime closingTime,
        Set<ProgrammingLanguage> allowedLanguages,
        ComparisonMode comparisonMode,
        Double floatAbsEps,
        Double floatRelEps,
        String starterCode,
        boolean driverCodePublic,
        int testCount,
        long submissionCount
    ) {
        public AssignmentResponseDto(
                Long id, Long courseId, Long userId, String code, String title,
                AssignmentStatus assignmentStatus, String description, Integer submissionLimit,
                LocalDateTime openingTime, LocalDateTime closingTime,
                Set<ProgrammingLanguage> allowedLanguages, ComparisonMode comparisonMode,
                Double floatAbsEps, Double floatRelEps, String starterCode,
                int testCount, long submissionCount) {
            this(id, courseId, userId, code, title, assignmentStatus, description,
                    submissionLimit, openingTime, closingTime, allowedLanguages,
                    comparisonMode, floatAbsEps, floatRelEps, starterCode, false,
                    testCount, submissionCount);
        }

        public static AssignmentResponseDto fromEntity(Assignment assignment, int testCount, long submissionCount) {
            if (assignment == null) {
                return null;
            }

            return new AssignmentResponseDto(
                    assignment.getId(),
                    assignment.getCourse() != null ? assignment.getCourse().getId() : null,
                    assignment.getUser() != null ? assignment.getUser().getId() : null,
                    assignment.getCode(),
                    assignment.getTitle(),
                    assignment.getAssignmentStatus(),
                    assignment.getDescription(),
                    assignment.getSubmissionLimit(),
                    assignment.getOpeningTime(),
                    assignment.getClosingTime(),
                    assignment.getAllowedLanguages() != null ? Set.copyOf(assignment.getAllowedLanguages()) : Set.of(),
                    assignment.getComparisonMode(),
                    assignment.getFloatAbsEps(),
                    assignment.getFloatRelEps(),
                    assignment.getStarterCode(),
                    assignment.isDriverCodePublic(),
                    testCount,
                    submissionCount
            );
        }
    }
}