package com.example.demo.grading;

public record SubmissionRequest(
    Long submissionId,
    String sourceCode,
    String programmingLanguage,
    String status,
    Double submissionGrade
) {}
