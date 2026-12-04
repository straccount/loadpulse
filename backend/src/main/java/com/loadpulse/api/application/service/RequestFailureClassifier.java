package com.loadpulse.api.application.service;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;

import org.springframework.stereotype.Component;

@Component
public class RequestFailureClassifier {

    public String classify(int statusCode) {

        if (statusCode == 429) {
            return "RATE_LIMIT";
        }

        if (statusCode >= 500) {
            return "SERVER_ERROR";
        }

        if (statusCode >= 400) {
            return "CLIENT_ERROR";
        }

        return "NONE";
    }

    public String classify(Throwable exception) {

        Throwable current = exception;

        while (current != null) {

            if (current instanceof HttpTimeoutException) {
                return "TIMEOUT";
            }

            if (current instanceof ConnectException) {
                return "CONNECTION_ERROR";
            }

            current = current.getCause();
        }

        return "UNEXPECTED_ERROR";
    }
}