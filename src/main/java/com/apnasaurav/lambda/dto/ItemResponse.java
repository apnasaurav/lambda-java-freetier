package com.apnasaurav.lambda.dto;

import com.apnasaurav.lambda.model.Item;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Response body for a single item.
 *
 * <p>Null fields are omitted, so a create response carries {@code createdAt}
 * while an update response carries {@code updatedAt}.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ItemResponse {

    private final String id;
    private final JsonNode payload;
    private final String createdAt;
    private final String updatedAt;

    public ItemResponse(String id, JsonNode payload, String createdAt, String updatedAt) {
        this.id = id;
        this.payload = payload;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static ItemResponse from(Item item) {
        return new ItemResponse(item.getId(), item.getPayload(), item.getCreatedAt(), item.getUpdatedAt());
    }

    public String getId() {
        return id;
    }

    public JsonNode getPayload() {
        return payload;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }
}
