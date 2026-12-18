package com.example.runner.model;

public record SubmissionResponse(
    Long submissionId,
    String programmingLanguage,
    String status,
    Double submissionGrade,
    String errorString) {
}
