package com.example.demo.submission;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {
    long countByAssignmentIdAndUserId(Long assignmentId, Long userId);
    long countByAssignmentIdAndUserIdAndIsTestRunFalse(Long assignmentId, Long userId);
    long countByAssignmentIdAndUserIdAndIsTestRunTrue(Long assignmentId, Long userId);
    long countByAssignmentId(Long assignmentId);
    long countByStatus(Submission.Status status);
    List<Submission> findByAssignmentIdAndUserId(Long assignmentId, Long userId);
    /** Lecturer view: every submission for the assignment, newest first. */
    List<Submission> findByAssignmentIdOrderByIdDesc(Long assignmentId);
    List<Submission> findByAssignmentIdIn(List<Long> assignmentIds);

    @Query("""
        SELECT s
        FROM Submission s
        JOIN FETCH s.user
        JOIN FETCH s.assignment a
        JOIN FETCH a.course
        WHERE s.status IN :statuses
        ORDER BY s.id DESC
        """)
    List<Submission> findByStatusInWithDetails(@Param("statuses") List<Submission.Status> statuses, Pageable pageable);

    @Query("""
        SELECT s
        FROM Submission s
        JOIN FETCH s.user
        JOIN FETCH s.assignment a
        JOIN FETCH a.course
        ORDER BY s.id DESC
        """)
    List<Submission> findRecentWithDetails(Pageable pageable);
}
