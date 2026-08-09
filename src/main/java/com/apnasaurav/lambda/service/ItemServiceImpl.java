package com.apnasaurav.lambda.service;

import com.apnasaurav.lambda.dto.ItemListResponse;
import com.apnasaurav.lambda.dto.ItemResponse;
import com.apnasaurav.lambda.exception.InvalidPayloadException;
import com.apnasaurav.lambda.exception.ItemNotFoundException;
import com.apnasaurav.lambda.model.Item;
import com.apnasaurav.lambda.repository.ItemRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Default {@link ItemService} implementation.
 *
 * <p>The id and clock suppliers are injectable so tests can assert on
 * deterministic values instead of random UUIDs and wall-clock timestamps.</p>
 */
@Service
public class ItemServiceImpl implements ItemService {

    /** DynamoDB scan page size for the list endpoint. */
    static final int LIST_LIMIT = 50;

    private final ItemRepository itemRepository;
    private final Supplier<String> idGenerator;
    private final Clock clock;

    /**
     * Constructor used by Spring. Explicitly annotated because the class also
     * exposes a package-private constructor for tests, and with more than one
     * candidate Spring will not guess which to autowire.
     */
    @Autowired
    public ItemServiceImpl(ItemRepository itemRepository) {
        this(itemRepository, () -> UUID.randomUUID().toString(), Clock.systemUTC());
    }

    ItemServiceImpl(ItemRepository itemRepository, Supplier<String> idGenerator, Clock clock) {
        this.itemRepository = itemRepository;
        this.idGenerator = idGenerator;
        this.clock = clock;
    }

    @Override
    public ItemResponse create(JsonNode payload) {
        requirePayload(payload);

        Item item = new Item(idGenerator.get(), payload, now(), null);
        itemRepository.save(item);

        return ItemResponse.from(item);
    }

    @Override
    public ItemResponse findById(String id) {
        return itemRepository.findById(id)
                .map(ItemResponse::from)
                .orElseThrow(() -> new ItemNotFoundException(id));
    }

    @Override
    public ItemListResponse findAll() {
        List<ItemResponse> items = itemRepository.findAll(LIST_LIMIT).stream()
                .map(ItemResponse::from)
                .toList();
        return new ItemListResponse(items);
    }

    @Override
    public ItemResponse update(String id, JsonNode payload) {
        requirePayload(payload);

        Item item = new Item(id, payload, null, now());
        if (!itemRepository.update(item)) {
            throw new ItemNotFoundException(id);
        }
        return ItemResponse.from(item);
    }

    @Override
    public String delete(String id) {
        if (!itemRepository.deleteById(id)) {
            throw new ItemNotFoundException(id);
        }
        return id;
    }

    private void requirePayload(JsonNode payload) {
        if (payload == null || payload.isNull()) {
            throw new InvalidPayloadException("Request body is required (JSON)");
        }
    }

    private String now() {
        return Instant.now(clock).toString();
    }
}
