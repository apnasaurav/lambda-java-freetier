package com.apnasaurav.lambda.service;

import com.apnasaurav.lambda.dto.ItemListResponse;
import com.apnasaurav.lambda.dto.ItemResponse;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Business operations for items.
 *
 * <p>Implementations own id/timestamp generation and translate "missing item"
 * into a domain exception, so controllers stay thin.</p>
 */
public interface ItemService {

    ItemResponse create(JsonNode payload);

    ItemResponse findById(String id);

    ItemListResponse findAll();

    ItemResponse update(String id, JsonNode payload);

    String delete(String id);
}
