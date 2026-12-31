package com.example.demo.course;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.TestSecurityArgumentResolverConfig;
import com.example.demo.user.UserRepository;

import tools.jackson.databind.ObjectMapper;

@WebMvcTest(CourseController.class)
@Import(TestSecurityArgumentResolverConfig.class)
class CourseControllerTest {
    @Autowired 
    private MockMvc mockMvc;
    @MockitoBean
    private CourseService courseService;

    @MockitoBean
    private CourseLeaderboardService courseLeaderboardService;

    @MockitoBean
    private CourseExportService courseExportService;

    @MockitoBean
    private UserRepository UserRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    @Test 
    void  getCourses_returnsCourses() throws Exception {
        CourseService.CourseResponseDto course = new CourseService.CourseResponseDto(1L, "CS505", "Harvard", "");
        when(courseService.getAllCourses()).thenReturn(List.of(course));
        mockMvc.perform(get("/api/courses")).andExpect(status().isOk()).
        andExpect(jsonPath("$[0].code").value("CS505")).
        andExpect(jsonPath("$[0].courseName").value("Harvard"));
    }
    @Test
    void createCourse_saveNewCourse() throws Exception {
        Long userId = 1L;
        CourseController.CreateCourseRequest createCourseRequest = 
        new CourseController.CreateCourseRequest(userId, "CS505", "Harvard", "");
        CourseService.CourseResponseDto course = new CourseService.CourseResponseDto(1L, "CS505", "Harvard", "");
        when(courseService.createCourse(userId, "CS505", "Harvard", "")).thenReturn(course);
        mockMvc.perform(
            post("/api/courses")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(createCourseRequest)))   
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("CS505"));
    }
    @Test
    void getCourseById_returnCourse() throws Exception {
        Long id = 1L;
        CourseService.CourseResponseDto course = new CourseService.CourseResponseDto(1L, "CS505", "Harvard", "");
        when(courseService.getCourseById(eq(id))).thenReturn(course);
        mockMvc.perform(
            get("/api/courses/" + id))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("CS505"));
    }
    
    @Test 
    void partialUpdateCourseById_returnsCourse() throws Exception {
        Long id = 1L;
        CourseService.CourseResponseDto course = new CourseService.CourseResponseDto(1L, "CS505", "Yale", null);
        when(courseService.partialUpdateCourse(eq(id), anyString(), any())).thenReturn(course);
        mockMvc.perform(
        patch("/api/courses/" + id)
        .contentType(MediaType.APPLICATION_JSON)
        .content(objectMapper.writeValueAsString(course)))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("CS505"))
        .andExpect(jsonPath("$.courseName").value("Yale"));
    }

    @Test
    void deleteCourse_returnNoContent() throws Exception {
        Long id = 1L;
        mockMvc.perform(delete("/api/courses/" + id))
        .andExpect(status().isNoContent());
    }

    @Test
    void getCourseDoesNotExist_returnNotFound() throws Exception {
        Long id = 999L;
        when(courseService.getCourseById(id)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        mockMvc.perform(get("/api/courses/" + id))
        .andExpect(status().isNotFound());
    }

    @Test
    void getCourseLeaderboard_returnsEntries() throws Exception {
        Long courseId = 1L;
        CourseLeaderboardService.LeaderboardEntryDto entry = new CourseLeaderboardService.LeaderboardEntryDto(
                1, 10L, "minh.tran", 9.6, 21L, 23L, 2, 2, 4, null, null
        );
        CourseLeaderboardService.LeaderboardResponseDto response = new CourseLeaderboardService.LeaderboardResponseDto(
                courseId, "CS201", "Data Structures", null, null, 2, 23L, List.of(entry)
        );
        when(courseLeaderboardService.getCourseLeaderboard(courseId, null)).thenReturn(response);

        mockMvc.perform(get("/api/courses/" + courseId + "/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseCode").value("CS201"))
                .andExpect(jsonPath("$.entries[0].rank").value(1))
                .andExpect(jsonPath("$.entries[0].username").value("minh.tran"))
                .andExpect(jsonPath("$.entries[0].bestScore").value(9.6));
    }

    @Test
    void getCourseLeaderboard_withAssignmentId_passesFilter() throws Exception {
        Long courseId = 1L;
        Long assignmentId = 10L;
        CourseLeaderboardService.LeaderboardEntryDto entry = new CourseLeaderboardService.LeaderboardEntryDto(
                1, 10L, "minh.tran", 10.0, 5L, 5L, 1, 1, 1, null, null
        );
        CourseLeaderboardService.LeaderboardResponseDto response = new CourseLeaderboardService.LeaderboardResponseDto(
                courseId, "CS201", "Data Structures", assignmentId, "LAB1", 1, 5L, List.of(entry)
        );
        when(courseLeaderboardService.getCourseLeaderboard(courseId, assignmentId)).thenReturn(response);

        mockMvc.perform(get("/api/courses/" + courseId + "/leaderboard").param("assignmentId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value(10))
                .andExpect(jsonPath("$.assignmentCode").value("LAB1"))
                .andExpect(jsonPath("$.entries[0].bestScore").value(10.0));
    }

    @Test
    void getCourseLeaderboard_missingCourse_returnsNotFound() throws Exception {
        Long courseId = 999L;
        when(courseLeaderboardService.getCourseLeaderboard(courseId, null))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found."));

        mockMvc.perform(get("/api/courses/" + courseId + "/leaderboard"))
                .andExpect(status().isNotFound());
    }

    @Test
    void exportCourseResults_returnsCsvAttachment() throws Exception {
        Long courseId = 1L;
        CourseExportService.CsvExportResult result = new CourseExportService.CsvExportResult(
                "CS201_results_2026-11-22.csv",
                "\uFEFFRank,Username\r\n1,alice\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );
        when(courseExportService.exportCourseResultsCsv(courseId)).thenReturn(result);

        mockMvc.perform(get("/api/courses/" + courseId + "/results/export"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.containsString("CS201_results_2026-11-22.csv")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .contentType("text/csv;charset=UTF-8"));
    }

    @Test
    void importCourseMembers_returnsSummary() throws Exception {
        Long courseId = 1L;
        org.springframework.mock.web.MockMultipartFile file = new org.springframework.mock.web.MockMultipartFile(
                "file",
                "roster.csv",
                "text/csv",
                "username,password\nstudent1,Pass123\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );
        CourseService.ImportMembersResponseDto response = new CourseService.ImportMembersResponseDto(
                1, 1, 0, List.of(), List.of()
        );
        when(courseService.importMembersCsv(eq(courseId), any(), eq("Init123"))).thenReturn(response);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/courses/" + courseId + "/members/import")
                        .file(file)
                        .param("defaultPassword", "Init123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdCount").value(1))
                .andExpect(jsonPath("$.enrolledCount").value(1))
                .andExpect(jsonPath("$.alreadyEnrolledCount").value(0));
    }


}
