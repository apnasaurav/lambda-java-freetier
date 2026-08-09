package com.apnasaurav.lambda.model;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Domain model for a stored item.
 *
 * <p>{@code payload} is arbitrary caller-supplied JSON, kept as a {@link JsonNode}
 * so the API stays schema-flexible while still being validated as real JSON.</p>
 */
public class Item {

    private String id;
    private JsonNode payload;
    private String createdAt;
    private String updatedAt;

    public Item() {
    }

    public Item(String id, JsonNode payload, String createdAt, String updatedAt) {
        this.id = id;
        this.payload = payload;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public JsonNode getPayload() {
        return payload;
    }

    public void setPayload(JsonNode payload) {
        this.payload = payload;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(String createdAt) {
        this.createdAt = createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(String updatedAt) {
        this.updatedAt = updatedAt;
    }
}
