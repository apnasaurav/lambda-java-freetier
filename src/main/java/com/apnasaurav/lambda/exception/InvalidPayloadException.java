package com.apnasaurav.lambda.exception;

/** Thrown when the request body is missing or is not valid JSON. Mapped to HTTP 400. */
public class InvalidPayloadException extends RuntimeException {

    public InvalidPayloadException(String message) {
        super(message);
    }
}
