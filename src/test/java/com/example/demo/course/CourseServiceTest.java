package com.example.demo.course;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any; // Added missing import
import static org.mockito.Mockito.*;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import com.example.demo.user.User;
import com.example.demo.user.UserRepository;



@ExtendWith(MockitoExtension.class)
class CourseServiceTest {
    @Mock
    private CourseRepository courseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private com.example.demo.courseUser.CourseUserRepository courseUserRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private CourseService courseService;


    @Test
    void createCourse_saveNewCourse() {
        Long userId = 1L;
        User user = new User(
            "Fors",
            User.Role.STUDENT,
            User.Status.ACTIVE,
            "strong-password"
        );
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(courseRepository.existsByCode("CS505")).thenReturn(false);
        Course savedCourse = new Course("CS505", "Harvard Course", "");
        when(courseRepository.save(any(Course.class))).thenReturn(savedCourse);
        CourseService.CourseResponseDto result = courseService.createCourse(userId, "CS505", "Harvard Course", "");
        assertEquals("CS505", result.code());
        assertEquals("Harvard Course", result.courseName());
        verify(courseRepository).save(any(Course.class));
    }
    
    @Test
    void getAllCourses_returnCourseList() {
        List<Course> mockCourses = List.of(
            new Course("CS505", "Harvard", "")
        );
        when(courseRepository.findAll()).thenReturn(mockCourses);
        List<CourseService.CourseResponseDto> result = courseService.getAllCourses();
        assertEquals(1, result.size());
        assertEquals("CS505", result.get(0).code());
        
    }

    @Test
    void importMembersCsv_handlesNewExistingAlreadyEnrolledAndNonStudents() {
        Course course = new Course("CS201", "Data Structures", "");
        ReflectionTestUtils.setField(course, "id", 1L);

        User existingStudent = new User("minh.tran", User.Role.STUDENT, User.Status.ACTIVE, "old-hash");
        ReflectionTestUtils.setField(existingStudent, "id", 10L);

        User alreadyEnrolled = new User("an.nguyen", User.Role.STUDENT, User.Status.ACTIVE, "old-hash");
        ReflectionTestUtils.setField(alreadyEnrolled, "id", 11L);

        User lecturer = new User("lady", User.Role.LECTURER, User.Status.ACTIVE, "lec-hash");
        ReflectionTestUtils.setField(lecturer, "id", 12L);

        when(courseRepository.findById(1L)).thenReturn(Optional.of(course));
        when(userRepository.findByUsername("minh.tran")).thenReturn(Optional.of(existingStudent));
        when(userRepository.findByUsername("an.nguyen")).thenReturn(Optional.of(alreadyEnrolled));
        when(userRepository.findByUsername("lady")).thenReturn(Optional.of(lecturer));
        when(userRepository.findByUsername("new.stu1")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("new.stu2")).thenReturn(Optional.empty());

        when(passwordEncoder.encode("CustomPass!")).thenReturn("encoded-custom");
        when(passwordEncoder.encode("InitPass123")).thenReturn("encoded-default");

        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            ReflectionTestUtils.setField(u, "id", "new.stu1".equals(u.getUsername()) ? 20L : 21L);
            return u;
        });

        when(courseUserRepository.existsByCourseIdAndUserId(1L, 10L)).thenReturn(false);
        when(courseUserRepository.existsByCourseIdAndUserId(1L, 11L)).thenReturn(true);
        when(courseUserRepository.existsByCourseIdAndUserId(1L, 20L)).thenReturn(false);
        when(courseUserRepository.existsByCourseIdAndUserId(1L, 21L)).thenReturn(false);
        when(courseUserRepository.findByCourseId(1L)).thenReturn(List.of());

        String csvContent = "\uFEFFusername,password\r\n"
                + "minh.tran,\r\n"
                + "an.nguyen,\r\n"
                + "new.stu1,CustomPass!\r\n"
                + "new.stu2,\r\n"
                + "lady,ignored\r\n"
                + "\r\n";

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "roster.csv",
                "text/csv",
                csvContent.getBytes(StandardCharsets.UTF_8)
        );

        CourseService.ImportMembersResponseDto result = courseService.importMembersCsv(1L, file, "InitPass123");

        assertEquals(2, result.createdCount());
        assertEquals(3, result.enrolledCount());
        assertEquals(1, result.alreadyEnrolledCount());
        assertEquals(1, result.errors().size());
        assertTrue(result.errors().get(0).contains("lady"));
        verify(passwordEncoder).encode("CustomPass!");
        verify(passwordEncoder).encode("InitPass123");
        verify(courseRepository).save(course);
    }
}
