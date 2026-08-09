package com.apnasaurav.lambda.exception;

/** Thrown when an item id does not exist. Mapped to HTTP 404. */
public class ItemNotFoundException extends RuntimeException {

    public ItemNotFoundException(String id) {
        super("No item found with id: " + id);
    }
}
