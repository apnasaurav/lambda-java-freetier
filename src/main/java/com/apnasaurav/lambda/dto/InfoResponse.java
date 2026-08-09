package com.apnasaurav.lambda.dto;

/** Response body for the root endpoint describing how to use the API. */
public class InfoResponse {

    private final String message;
    private final String usage;
    private final String method;

    public InfoResponse(String message, String usage, String method) {
        this.message = message;
        this.usage = usage;
        this.method = method;
    }

    public String getMessage() {
        return message;
    }

    public String getUsage() {
        return usage;
    }

    public String getMethod() {
        return method;
    }
}
