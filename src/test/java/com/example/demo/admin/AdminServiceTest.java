package com.example.demo.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.demo.assignment.Assignment;
import com.example.demo.assignment.AssignmentRepository;
import com.example.demo.course.Course;
import com.example.demo.course.CourseRepository;
import com.example.demo.courseUser.CourseUser;
import com.example.demo.courseUser.CourseUserRepository;
import com.example.demo.gradingrun.GradingRunRepository;
import com.example.demo.submission.Submission;
import com.example.demo.submission.SubmissionRepository;
import com.example.demo.user.User;
import com.example.demo.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private CourseRepository courseRepository;
    @Mock private CourseUserRepository courseUserRepository;
    @Mock private AssignmentRepository assignmentRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private GradingRunRepository gradingRunRepository;
    @Mock private ConnectionFactory rabbitConnectionFactory;

    @InjectMocks
    private AdminService adminService;

    @Test
    void getOverview_returnsAggregatedStatsAndHealth() {
        when(userRepository.count()).thenReturn(20L);
        when(userRepository.countByStatus(User.Status.ACTIVE)).thenReturn(18L);
        when(userRepository.countByStatus(User.Status.LOCKED)).thenReturn(2L);
        when(courseRepository.count()).thenReturn(3L);
        when(assignmentRepository.count()).thenReturn(9L);
        when(submissionRepository.countByIsTestRunFalse()).thenReturn(140L);
        when(submissionRepository.countByStatusAndIsTestRunFalse(Submission.Status.QUEUED)).thenReturn(1L);
        when(submissionRepository.countByStatusAndIsTestRunFalse(Submission.Status.RUNNING)).thenReturn(2L);
        when(submissionRepository.countByStatusAndIsTestRunFalse(Submission.Status.SYSTEM_ERROR)).thenReturn(4L);

        Course course = new Course("CS201", "Data Structures", "");
        ReflectionTestUtils.setField(course, "id", 1L);
        User student = new User("dante", User.Role.STUDENT, User.Status.ACTIVE, "pw");
        ReflectionTestUtils.setField(student, "id", 2L);
        Assignment asg = new Assignment(
                course, student, "LAB1", "Lab 1", Assignment.AssignmentStatus.PUBLISHED,
                "", 5, null, null, Set.of(Assignment.ProgrammingLanguage.JAVA)
        );
        ReflectionTestUtils.setField(asg, "id", 10L);
        Submission queued = new Submission(
                asg, student, "code", Submission.Status.QUEUED, Assignment.ProgrammingLanguage.JAVA, null, 1
        );
        ReflectionTestUtils.setField(queued, "id", 100L);

        when(submissionRepository.findByStatusInWithDetails(anyList(), any(Pageable.class)))
                .thenReturn(List.of(queued));
        when(submissionRepository.findRecentWithDetails(any(Pageable.class)))
                .thenReturn(List.of(queued));
        when(gradingRunRepository.findBySubmission_IdIn(List.of(100L))).thenReturn(List.of());

        Connection conn = mock(Connection.class);
        when(conn.isOpen()).thenReturn(true);
        when(rabbitConnectionFactory.createConnection()).thenReturn(conn);

        AdminService.AdminOverviewDto dto = adminService.getOverview();

        assertEquals(20L, dto.totalUsers());
        assertEquals(18L, dto.activeUsers());
        assertEquals(2L, dto.lockedUsers());
        assertEquals(3L, dto.totalCourses());
        assertEquals(9L, dto.totalAssignments());
        assertEquals(140L, dto.totalSubmissions());
        assertEquals(1L, dto.queuedSubmissions());
        assertEquals(2L, dto.runningSubmissions());
        assertEquals(4L, dto.systemErrorSubmissions());
        assertTrue(dto.databaseUp());
        assertTrue(dto.rabbitMqUp());
        assertEquals(1, dto.activeQueue().size());
        assertEquals("CS201", dto.activeQueue().get(0).courseCode());
    }

    @Test
    void getOverview_whenRabbitThrows_reportsRabbitDownGracefully() {
        when(submissionRepository.findByStatusInWithDetails(anyList(), any(Pageable.class))).thenReturn(List.of());
        when(submissionRepository.findRecentWithDetails(any(Pageable.class))).thenReturn(List.of());
        when(rabbitConnectionFactory.createConnection()).thenThrow(new RuntimeException("broker offline"));

        AdminService.AdminOverviewDto dto = adminService.getOverview();
        assertTrue(dto.databaseUp());
        assertFalse(dto.rabbitMqUp());
    }

    @Test
    void getAllCoursesWithStats_aggregatesLecturersAndCounts() {
        Course course = new Course("CS201", "Data Structures", "Desc");
        ReflectionTestUtils.setField(course, "id", 1L);
        User lecturer = new User("lady", User.Role.LECTURER, User.Status.ACTIVE, "pw");
        User student = new User("dante", User.Role.STUDENT, User.Status.ACTIVE, "pw");

        when(courseRepository.findAll()).thenReturn(List.of(course));
        when(assignmentRepository.countAssignmentsByCourse()).thenReturn(List.<Object[]>of(new Object[] { 1L, 4L }));
        when(courseUserRepository.findAllWithUserAndCourse()).thenReturn(List.of(
                new CourseUser(course, lecturer),
                new CourseUser(course, student)
        ));

        List<AdminService.AdminCourseSummaryDto> rows = adminService.getAllCoursesWithStats();

        assertEquals(1, rows.size());
        assertEquals("CS201", rows.get(0).code());
        assertEquals(List.of("lady"), rows.get(0).lecturers());
        assertEquals(4L, rows.get(0).assignmentCount());
        assertEquals(2L, rows.get(0).memberCount());
        assertEquals(1L, rows.get(0).studentCount());
    }
}
