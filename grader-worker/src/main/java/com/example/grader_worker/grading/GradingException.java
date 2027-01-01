package com.example.grader_worker.grading;

public class GradingException extends RuntimeException {
    private final String status;

    public GradingException(String status, String message) {
        super(message);
        this.status = status;
    }

    public String getStatus() {
        return status;
    }
}
