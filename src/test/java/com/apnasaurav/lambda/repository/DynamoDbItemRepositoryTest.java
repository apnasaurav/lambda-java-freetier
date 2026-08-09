package com.apnasaurav.lambda.repository;

import com.apnasaurav.lambda.model.Item;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Persistence tests against a mocked {@link DynamoDbClient}: they assert the
 * exact requests built and how DynamoDB responses map back to the domain model.
 */
@ExtendWith(MockitoExtension.class)
class DynamoDbItemRepositoryTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String TABLE = "test-table";

    @Mock
    private DynamoDbClient dynamoDbClient;

    private DynamoDbItemRepository repository;

    @BeforeEach
    void setUp() {
        repository = new DynamoDbItemRepository(dynamoDbClient, MAPPER, TABLE);
    }

    private static JsonNode json(String raw) throws Exception {
        return MAPPER.readTree(raw);
    }

    @Test
    void save_writesAllAttributesToConfiguredTable() throws Exception {
        Item item = new Item("id-1", json("{\"role\":\"admin\"}"), "2026-01-01T00:00:00Z", null);

        repository.save(item);

        ArgumentCaptor<PutItemRequest> captor = ArgumentCaptor.forClass(PutItemRequest.class);
        verify(dynamoDbClient).putItem(captor.capture());

        PutItemRequest request = captor.getValue();
        assertEquals(TABLE, request.tableName());
        assertEquals("id-1", request.item().get("id").s());
        assertEquals("2026-01-01T00:00:00Z", request.item().get("createdAt").s());
        assertEquals("{\"role\":\"admin\"}", request.item().get("payload").s());
    }

    @Test
    void findById_whenPresent_mapsStoredPayloadBackToJson() {
        when(dynamoDbClient.getItem(any(GetItemRequest.class))).thenReturn(
                GetItemResponse.builder().item(Map.of(
                        "id", AttributeValue.fromS("id-1"),
                        "payload", AttributeValue.fromS("{\"role\":\"admin\"}"),
                        "createdAt", AttributeValue.fromS("2026-01-01T00:00:00Z")
                )).build());

        Optional<Item> found = repository.findById("id-1");

        assertTrue(found.isPresent());
        assertEquals("admin", found.get().getPayload().get("role").asText());
        assertEquals("2026-01-01T00:00:00Z", found.get().getCreatedAt());
    }

    @Test
    void findById_whenAbsent_returnsEmpty() {
        when(dynamoDbClient.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        assertTrue(repository.findById("nope").isEmpty());
    }

    @Test
    void findAll_appliesLimitAndMapsItems() {
        when(dynamoDbClient.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                Map.of("id", AttributeValue.fromS("a"), "payload", AttributeValue.fromS("{\"n\":1}")),
                Map.of("id", AttributeValue.fromS("b"), "payload", AttributeValue.fromS("{\"n\":2}"))
        )).build());

        List<Item> items = repository.findAll(50);

        assertEquals(2, items.size());
        ArgumentCaptor<ScanRequest> captor = ArgumentCaptor.forClass(ScanRequest.class);
        verify(dynamoDbClient).scan(captor.capture());
        assertEquals(50, captor.getValue().limit());
    }

    @Test
    void update_whenItemExists_returnsTrue() throws Exception {
        boolean updated = repository.update(new Item("id-1", json("{\"role\":\"editor\"}"), null, "2026-01-02T00:00:00Z"));

        assertTrue(updated);
        ArgumentCaptor<UpdateItemRequest> captor = ArgumentCaptor.forClass(UpdateItemRequest.class);
        verify(dynamoDbClient).updateItem(captor.capture());
        assertEquals("attribute_exists(id)", captor.getValue().conditionExpression());
    }

    @Test
    void update_whenConditionFails_returnsFalse() throws Exception {
        when(dynamoDbClient.updateItem(any(UpdateItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.builder().build());

        assertFalse(repository.update(new Item("nope", json("{}"), null, "2026-01-02T00:00:00Z")));
    }

    @Test
    void deleteById_whenItemExists_returnsTrue() {
        assertTrue(repository.deleteById("id-1"));

        ArgumentCaptor<DeleteItemRequest> captor = ArgumentCaptor.forClass(DeleteItemRequest.class);
        verify(dynamoDbClient).deleteItem(captor.capture());
        assertEquals("attribute_exists(id)", captor.getValue().conditionExpression());
    }

    @Test
    void deleteById_whenConditionFails_returnsFalse() {
        when(dynamoDbClient.deleteItem(any(DeleteItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.builder().build());

        assertFalse(repository.deleteById("nope"));
    }
}
