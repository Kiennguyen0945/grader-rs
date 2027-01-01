package com.example.demo.grading;

import java.time.LocalDateTime;

public record GradingRunResponse(
    Long gradingRunId,
    String status,
    Double gradingRunGrade,
    LocalDateTime startedAt,
    LocalDateTime finishedAt,
    String errorString
) {}
