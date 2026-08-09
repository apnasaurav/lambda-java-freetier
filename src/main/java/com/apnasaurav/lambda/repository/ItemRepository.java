package com.apnasaurav.lambda.repository;

import com.apnasaurav.lambda.model.Item;

import java.util.List;
import java.util.Optional;

/**
 * Persistence abstraction for {@link Item}.
 *
 * <p>Declared as an interface so the service layer depends on behaviour rather
 * than on DynamoDB, which keeps the service unit-testable and would let the
 * storage engine be swapped without touching business logic.</p>
 */
public interface ItemRepository {

    /** Persists a new item and returns it. */
    Item save(Item item);

    /** Looks up an item by id. */
    Optional<Item> findById(String id);

    /** Returns up to {@code limit} items. */
    List<Item> findAll(int limit);

    /** Updates an existing item; returns {@code false} if the id does not exist. */
    boolean update(Item item);

    /** Deletes an item; returns {@code false} if the id does not exist. */
    boolean deleteById(String id);
}
