package com.example.demo.assignment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.*;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {
    boolean existsByCourseIdAndCode(Long courseId, String code);
    List<Assignment> findByCourseIdAndUserId(Long courseId, Long userId);
    List<Assignment> findByCourseId(Long courseId);
    List<Assignment> findByCourseIdAndAssignmentStatus(Long courseId, Assignment.AssignmentStatus status);
    List<Assignment> findByCourseIdAndAssignmentStatusNot(Long courseId, Assignment.AssignmentStatus status);

    @Query("SELECT a.course.id, COUNT(a) FROM Assignment a GROUP BY a.course.id")
    List<Object[]> countAssignmentsByCourse();
}
 
