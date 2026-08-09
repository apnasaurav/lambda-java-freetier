package com.apnasaurav.lambda.dto;

/** Uniform error body: {@code {"error": "..."}}. */
public class ErrorResponse {

    private final String error;

    public ErrorResponse(String error) {
        this.error = error;
    }

    public String getError() {
        return error;
    }
}
