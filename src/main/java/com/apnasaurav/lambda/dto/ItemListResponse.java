package com.apnasaurav.lambda.dto;

import java.util.List;

/** Response body for the collection endpoint: a count plus the items. */
public class ItemListResponse {

    private final int count;
    private final List<ItemResponse> items;

    public ItemListResponse(List<ItemResponse> items) {
        this.items = items;
        this.count = items.size();
    }

    public int getCount() {
        return count;
    }

    public List<ItemResponse> getItems() {
        return items;
    }
}
