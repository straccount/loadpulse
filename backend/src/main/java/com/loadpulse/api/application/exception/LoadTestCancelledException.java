package com.loadpulse.api.application.exception;

public class LoadTestCancelledException extends RuntimeException {

    public LoadTestCancelledException(String message) {
        super(message);
    }
}