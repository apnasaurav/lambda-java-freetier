package com.apnasaurav.lambda.repository;

import com.apnasaurav.lambda.model.Item;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemRequest;
import software.amazon.awssdk.services.dynamodb.model.GetItemResponse;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanRequest;
import software.amazon.awssdk.services.dynamodb.model.ScanResponse;
import software.amazon.awssdk.services.dynamodb.model.UpdateItemRequest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * DynamoDB-backed {@link ItemRepository}.
 *
 * <p>The arbitrary JSON payload is stored as a single string attribute, which
 * keeps the table schema-less while preserving the caller's exact document.
 * Update and delete use an {@code attribute_exists(id)} condition so a missing
 * id surfaces as a real "not found" instead of a silent no-op upsert.</p>
 */
@Repository
public class DynamoDbItemRepository implements ItemRepository {

    private static final String ATTR_ID = "id";
    private static final String ATTR_PAYLOAD = "payload";
    private static final String ATTR_CREATED_AT = "createdAt";
    private static final String ATTR_UPDATED_AT = "updatedAt";

    private final DynamoDbClient dynamoDbClient;
    private final ObjectMapper objectMapper;
    private final String tableName;

    public DynamoDbItemRepository(DynamoDbClient dynamoDbClient,
                                  ObjectMapper objectMapper,
                                  @Value("${app.dynamodb.table-name}") String tableName) {
        this.dynamoDbClient = dynamoDbClient;
        this.objectMapper = objectMapper;
        this.tableName = tableName;
    }

    @Override
    public Item save(Item item) {
        Map<String, AttributeValue> attributes = new HashMap<>();
        attributes.put(ATTR_ID, AttributeValue.fromS(item.getId()));
        attributes.put(ATTR_PAYLOAD, AttributeValue.fromS(writeJson(item.getPayload())));
        attributes.put(ATTR_CREATED_AT, AttributeValue.fromS(item.getCreatedAt()));

        dynamoDbClient.putItem(PutItemRequest.builder()
                .tableName(tableName)
                .item(attributes)
                .build());

        return item;
    }

    @Override
    public Optional<Item> findById(String id) {
        GetItemResponse response = dynamoDbClient.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(Map.of(ATTR_ID, AttributeValue.fromS(id)))
                .build());

        if (!response.hasItem() || response.item().isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(toItem(response.item()));
    }

    @Override
    public List<Item> findAll(int limit) {
        ScanResponse response = dynamoDbClient.scan(ScanRequest.builder()
                .tableName(tableName)
                .limit(limit)
                .build());

        List<Item> items = new ArrayList<>();
        for (Map<String, AttributeValue> attributes : response.items()) {
            items.add(toItem(attributes));
        }
        return items;
    }

    @Override
    public boolean update(Item item) {
        try {
            dynamoDbClient.updateItem(UpdateItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of(ATTR_ID, AttributeValue.fromS(item.getId())))
                    .conditionExpression("attribute_exists(" + ATTR_ID + ")")
                    .updateExpression("SET " + ATTR_PAYLOAD + " = :p, " + ATTR_UPDATED_AT + " = :u")
                    .expressionAttributeValues(Map.of(
                            ":p", AttributeValue.fromS(writeJson(item.getPayload())),
                            ":u", AttributeValue.fromS(item.getUpdatedAt())))
                    .build());
            return true;
        } catch (ConditionalCheckFailedException e) {
            return false;
        }
    }

    @Override
    public boolean deleteById(String id) {
        try {
            dynamoDbClient.deleteItem(DeleteItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of(ATTR_ID, AttributeValue.fromS(id)))
                    .conditionExpression("attribute_exists(" + ATTR_ID + ")")
                    .build());
            return true;
        } catch (ConditionalCheckFailedException e) {
            return false;
        }
    }

    private Item toItem(Map<String, AttributeValue> attributes) {
        Item item = new Item();
        item.setId(attributes.get(ATTR_ID).s());
        if (attributes.containsKey(ATTR_PAYLOAD)) {
            item.setPayload(readJson(attributes.get(ATTR_PAYLOAD).s()));
        }
        if (attributes.containsKey(ATTR_CREATED_AT)) {
            item.setCreatedAt(attributes.get(ATTR_CREATED_AT).s());
        }
        if (attributes.containsKey(ATTR_UPDATED_AT)) {
            item.setUpdatedAt(attributes.get(ATTR_UPDATED_AT).s());
        }
        return item;
    }

    private String writeJson(JsonNode payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize item payload", e);
        }
    }

    private JsonNode readJson(String raw) {
        try {
            return objectMapper.readTree(raw);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to deserialize stored item payload", e);
        }
    }
}
