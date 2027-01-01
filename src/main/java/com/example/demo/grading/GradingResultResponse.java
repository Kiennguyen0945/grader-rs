package com.example.demo.grading;

import java.util.List;

public record GradingResultResponse(
    SubmissionResponse submission,
    GradingRunResponse gradingRun,
    List<SubmissionTestResponse> submissionTestResponses
) {}
