package com.example.demo.courseUser;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CourseUserRepository extends JpaRepository<CourseUser, Long> {
    boolean existsByCourseIdAndUserId(Long courseId, Long userId);
    Optional<CourseUser> findByCourseIdAndUserId(Long courseId, Long userId);
    List<CourseUser> findByCourseId(Long courseId);
    long countByCourseId(Long courseId);

    @Query("SELECT cu.user.id, COUNT(cu) FROM CourseUser cu GROUP BY cu.user.id")
    List<Object[]> countCoursesByUser();

    @Query("SELECT cu FROM CourseUser cu JOIN FETCH cu.user JOIN FETCH cu.course")
    List<CourseUser> findAllWithUserAndCourse();
}

