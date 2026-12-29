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
    long countByAssignmentIdAndIsTestRunFalse(Long assignmentId);
    long countByIsTestRunFalse();
    long countByStatus(Submission.Status status);
    long countByStatusAndIsTestRunFalse(Submission.Status status);
    List<Submission> findByAssignmentIdAndUserId(Long assignmentId, Long userId);
    List<Submission> findByAssignmentIdAndUserIdAndIsTestRunFalse(Long assignmentId, Long userId);
    /** Lecturer view: every submission for the assignment, newest first. */
    List<Submission> findByAssignmentIdOrderByIdDesc(Long assignmentId);
    /** Lecturer view: student submissions (excluding test runs), newest first. */
    List<Submission> findByAssignmentIdAndIsTestRunFalseOrderByIdDesc(Long assignmentId);
    /** Lecturer view: teacher dry-run submissions, newest first. */
    List<Submission> findByAssignmentIdAndIsTestRunTrueOrderByIdDesc(Long assignmentId);
    List<Submission> findByAssignmentIdIn(List<Long> assignmentIds);
    List<Submission> findByAssignmentIdInAndIsTestRunFalse(List<Long> assignmentIds);

    @Query("""
        SELECT s
        FROM Submission s
        JOIN FETCH s.user
        JOIN FETCH s.assignment a
        JOIN FETCH a.course
        WHERE s.isTestRun = false
          AND s.status IN :statuses
        ORDER BY s.id DESC
        """)
    List<Submission> findByStatusInWithDetails(@Param("statuses") List<Submission.Status> statuses, Pageable pageable);

    @Query("""
        SELECT s
        FROM Submission s
        JOIN FETCH s.user
        JOIN FETCH s.assignment a
        JOIN FETCH a.course
        WHERE s.isTestRun = false
        ORDER BY s.id DESC
        """)
    List<Submission> findRecentWithDetails(Pageable pageable);
}
