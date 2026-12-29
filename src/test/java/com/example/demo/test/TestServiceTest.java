package com.example.demo.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.assignment.Assignment;
import com.example.demo.assignment.AssignmentRepository;
import com.example.demo.submission.SubmissionRepository;

class TestServiceTest {

    private TestRepository testRepository;
    private AssignmentRepository assignmentRepository;
    private SubmissionRepository submissionRepository;
    private TestService testService;

    private Assignment assignment;
    private Test existingTest;

    @BeforeEach
    void setUp() {
        testRepository = mock(TestRepository.class);
        assignmentRepository = mock(AssignmentRepository.class);
        submissionRepository = mock(SubmissionRepository.class);
        testService = new TestService(testRepository, assignmentRepository, submissionRepository);

        assignment = mock(Assignment.class);
        when(assignment.getId()).thenReturn(10L);

        existingTest = new Test(assignment, "Sample 1", "1 2\n", "3\n", false, 1, 2000L, 262144L);
        ReflectionTestUtils.setField(existingTest, "id", 100L);
    }

    @org.junit.jupiter.api.Test
    void allowsTogglingVisibilityAndRenamingAfterStudentSubmissions() {
        when(testRepository.findByIdAndAssignmentId(100L, 10L)).thenReturn(Optional.of(existingTest));
        when(submissionRepository.countByAssignmentIdAndIsTestRunFalse(10L)).thenReturn(5L);
        when(testRepository.findByAssignmentId(10L)).thenReturn(List.of(existingTest));
        when(testRepository.save(any(Test.class))).thenAnswer(inv -> inv.getArgument(0));

        // Even when full form sends unchanged input/expected/limits, updating name + isPublic succeeds.
        TestService.TestResponseDto updated = testService.updateTest(
                10L, 100L, "Revealed Sample 1", "1 2\n", "3\n", true, 2000L, 262144L);

        assertEquals("Revealed Sample 1", updated.name());
        assertTrue(updated.isPublic());
    }

    @org.junit.jupiter.api.Test
    void blocksChangingInputOrExpectedOutputAfterStudentSubmissions() {
        when(testRepository.findByIdAndAssignmentId(100L, 10L)).thenReturn(Optional.of(existingTest));
        when(submissionRepository.countByAssignmentIdAndIsTestRunFalse(10L)).thenReturn(2L);

        ResponseStatusException inputEx = assertThrows(
                ResponseStatusException.class,
                () -> testService.updateTest(10L, 100L, null, "9 9\n", null, null, null, null));
        assertEquals(HttpStatus.CONFLICT, inputEx.getStatusCode());

        ResponseStatusException outputEx = assertThrows(
                ResponseStatusException.class,
                () -> testService.updateTest(10L, 100L, null, null, "18\n", null, null, null));
        assertEquals(HttpStatus.CONFLICT, outputEx.getStatusCode());

        ResponseStatusException timeEx = assertThrows(
                ResponseStatusException.class,
                () -> testService.updateTest(10L, 100L, null, null, null, null, 5000L, null));
        assertEquals(HttpStatus.CONFLICT, timeEx.getStatusCode());

        verify(testRepository, never()).save(any());
    }

    @org.junit.jupiter.api.Test
    void blocksCreatingTestAfterStudentSubmissions() {
        when(assignmentRepository.findById(10L)).thenReturn(Optional.of(assignment));
        when(submissionRepository.countByAssignmentIdAndIsTestRunFalse(10L)).thenReturn(1L);

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> testService.createTestByAssignmentId(10L, "New Test", "1", "1", false, 2000L, 262144L));

        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(testRepository, never()).save(any());
    }

    @org.junit.jupiter.api.Test
    void allowsCreatingAndEditingWhenOnlyTeacherTestRunsExist() {
        when(assignmentRepository.findById(10L)).thenReturn(Optional.of(assignment));
        when(submissionRepository.countByAssignmentIdAndIsTestRunFalse(10L)).thenReturn(0L);
        when(testRepository.findByAssignmentId(10L)).thenReturn(List.of());
        when(testRepository.findMaxDisplayOrder(10L)).thenReturn(1);
        when(testRepository.save(any(Test.class))).thenAnswer(inv -> inv.getArgument(0));

        TestService.TestResponseDto created = testService.createTestByAssignmentId(
                10L, "Test 2", "5", "25", false, 2000L, 262144L);

        assertEquals("Test 2", created.name());
        assertEquals(2, created.displayOrder());
    }
}
