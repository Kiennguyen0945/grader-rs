package com.example.demo.grading;

public record SubmissionTestResponse(
    Long gradingRunId,
    Long testId,
    String status,
    String actualOutput,
    Long memoryUsedKib,
    Long executionTimeMs,
    String stderr
) {}
