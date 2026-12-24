package com.example.demo.assignment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.demo.assignment.Assignment.AssignmentStatus;
import com.example.demo.assignment.Assignment.ComparisonMode;
import com.example.demo.assignment.Assignment.ProgrammingLanguage;
import com.example.demo.course.Course;
import com.example.demo.course.CourseRepository;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.test.TestRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AssignmentServiceTest {

    @Mock
    private AssignmentRepository assignmentRepository;

    @Mock
    private CourseRepository courseRepository;

    @Mock
    private CourseUserRepository courseUserRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TestRepository testRepository;

    @Mock
    private SubmissionRepository submissionRepository;

    @InjectMocks
    private AssignmentService assignmentService;

    private Course course;
    private User lecturer;
    private Assignment existing;

    @BeforeEach
    void setUp() {
        course = new Course("CS201", "Data Structures", "");
        ReflectionTestUtils.setField(course, "id", 1L);

        lecturer = new User("dr.lan", User.Role.LECTURER, User.Status.ACTIVE, "hash");
        ReflectionTestUtils.setField(lecturer, "id", 10L);

        existing = new Assignment(
                course,
                lecturer,
                "LAB1",
                "Linked List",
                AssignmentStatus.DRAFT,
                "desc",
                3,
                null,
                null,
                Set.of(ProgrammingLanguage.PYTHON));
        ReflectionTestUtils.setField(existing, "id", 100L);
        existing.setStarterCode("def solve():\n    pass\n");
        existing.setDriverCode("import solution\nprint(solution.solve())\n");
    }

    @Test
    void partialUpdate_whenCodeFieldsAreNull_leavesExistingValuesUntouched() {
        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(inv -> inv.getArgument(0));

        assignmentService.partialUpdateAssignment(
                100L, null, "Updated Title", null, null, null, null, null, null, null, null, null, null, null, null, null);

        assertEquals("Updated Title", existing.getTitle());
        assertEquals("def solve():\n    pass\n", existing.getStarterCode());
        assertEquals("import solution\nprint(solution.solve())\n", existing.getDriverCode());
    }

    @Test
    void partialUpdate_whenCodeFieldsAreEmpty_clearsToNull() {
        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(inv -> inv.getArgument(0));

        assignmentService.partialUpdateAssignment(
                100L, null, null, null, null, null, null, null, null, null, null, null, null, null, "", "");

        assertNull(existing.getStarterCode());
        assertNull(existing.getDriverCode());
    }

    @Test
    void partialUpdate_whenCodeFieldsAreWhitespaceOnly_clearsToNull() {
        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(inv -> inv.getArgument(0));

        assignmentService.partialUpdateAssignment(
                100L, null, null, null, null, null, null, null, null, null, null, null, null, null, "   \n\t  ", "\r\n  ");

        assertNull(existing.getStarterCode());
        assertNull(existing.getDriverCode());
    }

    @Test
    void partialUpdate_whenCodeFieldsContainRealCode_preservesWhitespaceAndIndentation() {
        String indentedStarter = "  def helper():\n      return 42\n\n";
        String indentedDriver = "    import solution\n    print(solution.helper())\n";

        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(inv -> inv.getArgument(0));

        assignmentService.partialUpdateAssignment(
                100L, null, null, null, null, null, null, null, null,
                ComparisonMode.TOKEN_FLOAT, null, null, null, null, indentedStarter, indentedDriver);

        assertEquals(ComparisonMode.TOKEN_FLOAT, existing.getComparisonMode());
        assertEquals(indentedStarter, existing.getStarterCode());
        assertEquals(indentedDriver, existing.getDriverCode());
    }

    @Test
    void partialUpdate_whenClearFloatFlagsAreTrue_resetsTolerancesToNull() {
        existing.setFloatAbsEps(0.01);
        existing.setFloatRelEps(0.001);
        when(assignmentRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(assignmentRepository.save(any(Assignment.class))).thenAnswer(inv -> inv.getArgument(0));

        assignmentService.partialUpdateAssignment(
                100L, null, null, null, null, null, null, null, null,
                ComparisonMode.TOKEN_FLOAT, null, null, true, true, null, null);

        assertNull(existing.getFloatAbsEps());
        assertNull(existing.getFloatRelEps());
    }

    @Test
    void createAssignment_normalizesBlankCodeToNullAndPreservesRealCode() {
        String pythonCode = "  def f():\n      return 1\n";
        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(userRepository.findById(10L)).thenReturn(Optional.of(lecturer));
        when(assignmentRepository.existsByCourseIdAndCode(1L, "LAB2")).thenReturn(false);
        ArgumentCaptor<Assignment> captor = ArgumentCaptor.forClass(Assignment.class);
        when(assignmentRepository.save(captor.capture())).thenAnswer(inv -> {
            Assignment saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 101L);
            return saved;
        });

        AssignmentService.AssignmentResponseDto result = assignmentService.createAssignment(
                1L, 10L, "LAB2", "Oil Pouring", AssignmentStatus.DRAFT,
                "desc", 5, null, null, Set.of(ProgrammingLanguage.PYTHON),
                ComparisonMode.NORMALIZED_LINES, null, null, pythonCode, "   \n  ");

        assertEquals(pythonCode, result.starterCode());
        assertEquals(pythonCode, captor.getValue().getStarterCode());
        assertNull(captor.getValue().getDriverCode());
    }
}
