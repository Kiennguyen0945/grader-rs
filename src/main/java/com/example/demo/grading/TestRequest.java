package com.example.demo.grading;

public record TestRequest(
    Long testId,
    String input,
    String expectedOutput,
    Long timeLimitMs,
    Long memoryLimitKib
) {}
