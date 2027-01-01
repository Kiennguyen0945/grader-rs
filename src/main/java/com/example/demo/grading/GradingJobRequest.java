package com.example.demo.grading;

import java.util.List;

public record GradingJobRequest(
    SubmissionRequest submission,
    GradingRunRequest gradingRun,
    List<TestRequest> tests,
    String comparisonMode,
    Double floatAbsEps,
    Double floatRelEps,
    String driverCode
) {}
