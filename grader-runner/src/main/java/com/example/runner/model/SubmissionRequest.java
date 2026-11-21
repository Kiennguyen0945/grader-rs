package com.example.runner.model;

public record SubmissionRequest(
    Long submissionId,
    String sourceCode,
    String programmingLanguage,
    String status,
    Double submissionGrade
) {}
