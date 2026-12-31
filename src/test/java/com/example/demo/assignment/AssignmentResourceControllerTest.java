package com.example.demo.assignment;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.demo.TestSecurityArgumentResolverConfig;

import tools.jackson.databind.ObjectMapper;

import java.util.List;


@WebMvcTest(AssignmentResourceController.class)
@Import(TestSecurityArgumentResolverConfig.class)
public class AssignmentResourceControllerTest {
    @Autowired
    private MockMvc mockMvc;
    @MockitoBean 
    private AssignmentService assignmentService;
    @MockitoBean
    private com.example.demo.course.CourseExportService courseExportService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    
    @Test
    void fetchSingleAssignment_returnsAssignment() throws Exception {
        Long courseId = 1L;
        Long assignmentId = 1L;
        AssignmentService.AssignmentDetailResponseDto assignmentDetailResponseDto = 
            new AssignmentService.AssignmentDetailResponseDto(
                assignmentId,
                courseId,
                1L,
                "B001",
                "Print skibidi", 
                Assignment.AssignmentStatus.PUBLISHED,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                List.of()
            );
        when(assignmentService.fetchAssignmentWorkspaceDetail(eq(assignmentId), any(), any(Boolean.class)))
                .thenReturn(assignmentDetailResponseDto);
        mockMvc.perform(get("/api/assignments/" + assignmentId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("B001"));
    }

    @Test
    void partialUpdateAssignmentById_returnsAssignment() throws Exception {
        Long assignmentId = 1L;
        AssignmentService.AssignmentResponseDto assignmentResponseDto = 
            new AssignmentService.AssignmentResponseDto(
                assignmentId,
                1L,
                1L,
                "B001",
                "Print skibidi", 
                Assignment.AssignmentStatus.DRAFT,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                0,
                0L
            );
        when(assignmentService.partialUpdateAssignment(eq(assignmentId), eq("B001"), anyString(), eq(Assignment.AssignmentStatus.DRAFT), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
        .thenReturn(assignmentResponseDto);
        mockMvc.perform(patch("/api/assignments/" + assignmentId)
        .contentType(MediaType.APPLICATION_JSON)
        .content(objectMapper.writeValueAsString(assignmentResponseDto)))
        .andDo(print())
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.code").value("B001"));
    }

    @Test
    void deleteAssignmentById_returnNoContent() throws Exception {
        Long assignmentId = 1L;
        mockMvc.perform(delete("/api/assignments/" + assignmentId))
        .andExpect(status().isOk());
    }
    
        @Test
    void fetchSingleAssignment_whenNotFound_returnsNotFound() throws Exception {
        Long assignmentId = 999L;
        when(assignmentService.fetchAssignmentWorkspaceDetail(eq(assignmentId), any(), any(Boolean.class)))
            .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));

        mockMvc.perform(get("/api/assignments/" + assignmentId))
            .andExpect(status().isNotFound());
    }

    @Test
    void partialUpdateAssignmentById_withInvalidCodeLength_returnsBadRequest() throws Exception {
        Long assignmentId = 1L;
        // Code exceeds max 50 characters limit defined by @Size(max = 50)
        String tooLongCode = "A".repeat(51);

        AssignmentResourceController.UpdateAssignmentRequest invalidRequest =
            new AssignmentResourceController.UpdateAssignmentRequest(
                tooLongCode,
                "Valid Title",
                Assignment.AssignmentStatus.DRAFT,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
            );

        mockMvc.perform(patch("/api/assignments/" + assignmentId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(invalidRequest)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void partialUpdateAssignmentById_updatesMultipleFields() throws Exception {
        Long assignmentId = 1L;
        AssignmentResourceController.UpdateAssignmentRequest updateRequest =
            new AssignmentResourceController.UpdateAssignmentRequest(
                "B002",
                "New Title",
                Assignment.AssignmentStatus.PUBLISHED,
                "Updated description",
                5,
                null,
                null,
                java.util.Set.of(Assignment.ProgrammingLanguage.JAVA),
                null,
                null,
                null,
                null,
                null,
                null,
                null
            );

        AssignmentService.AssignmentResponseDto responseDto =
            new AssignmentService.AssignmentResponseDto(
                assignmentId,
                1L,
                1L,
                "B002",
                "New Title",
                Assignment.AssignmentStatus.PUBLISHED,
                "Updated description",
                5,
                null,
                null,
                java.util.Set.of(Assignment.ProgrammingLanguage.JAVA),
                null,
                null,
                null,
                null,
                0,
                0L
            );

        when(assignmentService.partialUpdateAssignment(
                eq(assignmentId),
                eq("B002"),
                eq("New Title"),
                eq(Assignment.AssignmentStatus.PUBLISHED),
                eq("Updated description"),
                eq(5),
                nullable(java.time.LocalDateTime.class),
                nullable(java.time.LocalDateTime.class),
                eq(java.util.Set.of(Assignment.ProgrammingLanguage.JAVA)),
                nullable(Assignment.ComparisonMode.class),
                nullable(Double.class),
                nullable(Double.class),
                nullable(Boolean.class),
                nullable(Boolean.class),
                nullable(String.class),
                nullable(String.class),
                nullable(Boolean.class)
        )).thenReturn(responseDto);

        mockMvc.perform(patch("/api/assignments/" + assignmentId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(updateRequest)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("B002"))
            .andExpect(jsonPath("$.title").value("New Title"))
            .andExpect(jsonPath("$.assignmentStatus").value("PUBLISHED"))
            .andExpect(jsonPath("$.submissionLimit").value(5));
    }

    @Test
    void previewFloatTolerance_returnsAcceptedRange() throws Exception {
        mockMvc.perform(get("/api/assignments/float-tolerance/preview")
                        .param("expected", "3.14")
                        .param("absEps", "0.01")
                        .param("relEps", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expected").value(3.14))
                .andExpect(jsonPath("$.effectiveTolerance").value(0.01))
                .andExpect(jsonPath("$.min").value(org.hamcrest.Matchers.closeTo(3.13, 1e-12)))
                .andExpect(jsonPath("$.max").value(org.hamcrest.Matchers.closeTo(3.15, 1e-12)));
    }

    @Test
    void previewFloatTolerance_negativeTolerance_returnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/assignments/float-tolerance/preview")
                        .param("expected", "3.14")
                        .param("absEps", "-0.01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportAssignmentResults_returnsCsvAttachment() throws Exception {
        Long assignmentId = 10L;
        com.example.demo.course.CourseExportService.CsvExportResult result =
                new com.example.demo.course.CourseExportService.CsvExportResult(
                        "CS201_LAB1_results_2026-11-22.csv",
                        "\uFEFFStudent ID,Username\r\n2,alice\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)
                );
        when(courseExportService.exportAssignmentResultsCsv(assignmentId)).thenReturn(result);

        mockMvc.perform(get("/api/assignments/" + assignmentId + "/results/export"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.containsString("CS201_LAB1_results_2026-11-22.csv")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .contentType("text/csv;charset=UTF-8"));
    }

}
