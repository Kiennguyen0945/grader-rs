package com.example.grader_worker.grading;

import com.example.grader_worker.submission.Submission;


public class GradingException extends RuntimeException {
    private final Submission.Status status;

    public GradingException(Submission.Status status, String message) {
        super(message);
        this.status = status;
    }

    public Submission.Status getStatus() {
        return status;
    }
}
