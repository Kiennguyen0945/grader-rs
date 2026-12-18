package com.example.grader_worker.model;

public record SubmissionResponse(
    Long submissionId,
    String programmingLanguage,
    String status,
    Double submissionGrade,
    String errorString
) {}
