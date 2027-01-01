package com.example.demo.grading;

public record SubmissionResponse(
    Long submissionId,
    String programmingLanguage,
    String status,
    Double submissionGrade
) {}
