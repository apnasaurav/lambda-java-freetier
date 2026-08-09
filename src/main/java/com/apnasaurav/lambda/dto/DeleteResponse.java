package com.apnasaurav.lambda.dto;

/** Response body returned after a successful delete. */
public class DeleteResponse {

    private final String deleted;

    public DeleteResponse(String deleted) {
        this.deleted = deleted;
    }

    public String getDeleted() {
        return deleted;
    }
}
