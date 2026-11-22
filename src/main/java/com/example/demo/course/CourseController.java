package com.example.demo.course;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.user.CustomUserPrincipal;
import com.example.demo.user.User;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;


@RestController
@RequestMapping("/api/courses")
public class CourseController {
    private final CourseService courseService;
    private final CourseLeaderboardService courseLeaderboardService;
    private final CourseExportService courseExportService;
    public CourseController(
            CourseService courseService,
            CourseLeaderboardService courseLeaderboardService,
            CourseExportService courseExportService){
        this.courseService = courseService;
        this.courseLeaderboardService = courseLeaderboardService;
        this.courseExportService = courseExportService;
    }
    @GetMapping
    public List<CourseService.CourseResponseDto> getCourses(@AuthenticationPrincipal CustomUserPrincipal principal) {
        if (principal == null || principal.hasRole(User.Role.ADMIN)) {
            return courseService.getAllCourses();
        }
        boolean isLecturer = principal.hasRole(User.Role.LECTURER);
        return courseService.getCoursesForUser(principal.getId(), isLecturer);
    }
    @GetMapping("/{id}")
    public CourseService.CourseResponseDto getCourseById(@PathVariable Long id) {
        return courseService.getCourseById(id); 
    }

    /** Everyone linked to the course: the lecturer plus enrolled students. */
    @GetMapping("/{id}/members")
    public List<CourseService.MemberResponseDto> getCourseMembers(@PathVariable Long id) {
        return courseService.getMembers(id);
    }

    /** Live course leaderboard across all non-DRAFT assignments, or filtered to one assignment. */
    @GetMapping("/{courseId}/leaderboard")
    public CourseLeaderboardService.LeaderboardResponseDto getCourseLeaderboard(
            @PathVariable Long courseId,
            @RequestParam(required = false) Long assignmentId) {
        return courseLeaderboardService.getCourseLeaderboard(courseId, assignmentId);
    }

    /** Lecturer/admin export: all enrolled students' best scores across non-DRAFT assignments as CSV. */
    @GetMapping("/{courseId}/results/export")
    public ResponseEntity<byte[]> exportCourseResults(@PathVariable Long courseId) {
        CourseExportService.CsvExportResult export = courseExportService.exportCourseResultsCsv(courseId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(export.filename()).build().toString())
                .body(export.content());
    }

    /** Adds a student to the course; returns the updated member list. */
    @PostMapping("/{id}/members")
    public List<CourseService.MemberResponseDto> addCourseMember(
            @PathVariable Long id,
            @RequestBody AddMemberRequest request) {
        return courseService.enrollUser(id, request.userId());
    }

    /** Bulk-enrolls students from a CSV roster (username[,password]), auto-creating missing STUDENT accounts. */
    @PostMapping(value = "/{courseId}/members/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CourseService.ImportMembersResponseDto importCourseMembers(
            @PathVariable Long courseId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "defaultPassword", required = false) String defaultPassword) {
        return courseService.importMembersCsv(courseId, file, defaultPassword);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCourseById(@PathVariable Long id) {
        courseService.deleteCourse(id);
    }

    @PatchMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public CourseService.CourseResponseDto partialUpdateCourse(@PathVariable Long id, @Valid @RequestBody UpdateCourseRequest request)
    {
        return courseService.partialUpdateCourse(id, request.courseName(), request.description());
    }

    @PostMapping
    public CourseService.CourseResponseDto createCourse (@RequestBody CreateCourseRequest request) {
        return courseService.createCourse(
            request.userId(),
            request.code(),
            request.courseName(),
            request.description()
        );
    }

    public record CreateCourseRequest (@NotNull Long userId, @NotBlank String code, @NotBlank String courseName, String description) {
    }
    public record UpdateCourseRequest (String courseName, String description){
    }
    public record AddMemberRequest (@NotNull Long userId) {
    }
}


