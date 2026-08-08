package com.apnasaurav.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiHandlerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String TABLE = "test-table";

    @Mock
    private DynamoDbClient ddb;

    @Mock
    private Context context;

    private ApiHandler handler;

    @BeforeEach
    void setUp() {
        handler = new ApiHandler(ddb, TABLE);
    }

    // ---- helpers -----------------------------------------------------------

    private static APIGatewayV2HTTPEvent event(String method, String path, String body) {
        APIGatewayV2HTTPEvent.RequestContext.Http http =
                APIGatewayV2HTTPEvent.RequestContext.Http.builder().withMethod(method).build();
        APIGatewayV2HTTPEvent.RequestContext ctx =
                APIGatewayV2HTTPEvent.RequestContext.builder().withHttp(http).build();
        return APIGatewayV2HTTPEvent.builder()
                .withRawPath(path)
                .withRequestContext(ctx)
                .withBody(body)
                .withIsBase64Encoded(false)
                .build();
    }

    private JsonNode bodyOf(APIGatewayV2HTTPResponse resp) throws Exception {
        return MAPPER.readTree(resp.getBody());
    }

    // ---- info --------------------------------------------------------------

    @Test
    void info_returns200WithUsage() throws Exception {
        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("GET", "/", null), context);
        assertEquals(200, resp.getStatusCode());
        assertEquals("Items API", bodyOf(resp).get("message").asText());
    }

    // ---- create ------------------------------------------------------------

    @Test
    void createItem_returns201AndPersists() throws Exception {
        APIGatewayV2HTTPResponse resp =
                handler.handleRequest(event("POST", "/items", "{\"role\":\"admin\"}"), context);

        assertEquals(201, resp.getStatusCode());
        JsonNode b = bodyOf(resp);
        assertNotNull(b.get("id").asText());
        assertEquals("admin", b.get("payload").get("role").asText());
        assertNotNull(b.get("createdAt").asText());

        ArgumentCaptor<PutItemRequest> captor = ArgumentCaptor.forClass(PutItemRequest.class);
        verify(ddb).putItem(captor.capture());
        assertEquals(TABLE, captor.getValue().tableName());
        assertTrue(captor.getValue().item().containsKey("payload"));
    }

    @Test
    void createItem_missingBody_returns400() throws Exception {
        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("POST", "/items", null), context);
        assertEquals(400, resp.getStatusCode());
        verify(ddb, never()).putItem(any(PutItemRequest.class));
    }

    @Test
    void createItem_invalidJson_returns400() throws Exception {
        APIGatewayV2HTTPResponse resp =
                handler.handleRequest(event("POST", "/items", "not-json"), context);
        assertEquals(400, resp.getStatusCode());
        assertTrue(bodyOf(resp).get("error").asText().contains("valid JSON"));
        verify(ddb, never()).putItem(any(PutItemRequest.class));
    }

    // ---- read --------------------------------------------------------------

    @Test
    void getItem_found_returns200() throws Exception {
        when(ddb.getItem(any(GetItemRequest.class))).thenReturn(
                GetItemResponse.builder().item(Map.of(
                        "id", AttributeValue.fromS("abc"),
                        "payload", AttributeValue.fromS("{\"role\":\"admin\"}"),
                        "createdAt", AttributeValue.fromS("2026-01-01T00:00:00Z")
                )).build());

        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("GET", "/items/abc", null), context);
        assertEquals(200, resp.getStatusCode());
        assertEquals("admin", bodyOf(resp).get("payload").get("role").asText());
    }

    @Test
    void getItem_missing_returns404() throws Exception {
        when(ddb.getItem(any(GetItemRequest.class)))
                .thenReturn(GetItemResponse.builder().build());

        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("GET", "/items/nope", null), context);
        assertEquals(404, resp.getStatusCode());
        assertTrue(bodyOf(resp).get("error").asText().contains("No item found"));
    }

    // ---- update ------------------------------------------------------------

    @Test
    void updateItem_existing_returns200() throws Exception {
        APIGatewayV2HTTPResponse resp =
                handler.handleRequest(event("PUT", "/items/abc", "{\"role\":\"editor\"}"), context);

        assertEquals(200, resp.getStatusCode());
        JsonNode b = bodyOf(resp);
        assertEquals("editor", b.get("payload").get("role").asText());
        assertNotNull(b.get("updatedAt").asText());
        verify(ddb).updateItem(any(UpdateItemRequest.class));
    }

    @Test
    void updateItem_missing_returns404() throws Exception {
        when(ddb.updateItem(any(UpdateItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.builder().build());

        APIGatewayV2HTTPResponse resp =
                handler.handleRequest(event("PUT", "/items/nope", "{\"role\":\"editor\"}"), context);
        assertEquals(404, resp.getStatusCode());
    }

    // ---- delete ------------------------------------------------------------

    @Test
    void deleteItem_existing_returns200() throws Exception {
        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("DELETE", "/items/abc", null), context);
        assertEquals(200, resp.getStatusCode());
        assertEquals("abc", bodyOf(resp).get("deleted").asText());
        verify(ddb).deleteItem(any(DeleteItemRequest.class));
    }

    @Test
    void deleteItem_missing_returns404() throws Exception {
        when(ddb.deleteItem(any(DeleteItemRequest.class)))
                .thenThrow(ConditionalCheckFailedException.builder().build());

        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("DELETE", "/items/nope", null), context);
        assertEquals(404, resp.getStatusCode());
    }

    // ---- list --------------------------------------------------------------

    @Test
    void listItems_returnsCountAndItems() throws Exception {
        when(ddb.scan(any(ScanRequest.class))).thenReturn(ScanResponse.builder().items(List.of(
                Map.of("id", AttributeValue.fromS("a"), "payload", AttributeValue.fromS("{\"n\":1}")),
                Map.of("id", AttributeValue.fromS("b"), "payload", AttributeValue.fromS("{\"n\":2}"))
        )).build());

        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("GET", "/items", null), context);
        assertEquals(200, resp.getStatusCode());
        JsonNode b = bodyOf(resp);
        assertEquals(2, b.get("count").asInt());
        assertEquals(2, b.get("items").size());
    }

    // ---- routing edge cases ------------------------------------------------

    @Test
    void unknownPath_returns404() throws Exception {
        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("GET", "/unknown", null), context);
        assertEquals(404, resp.getStatusCode());
    }

    @Test
    void wrongMethodOnCollection_returns405() throws Exception {
        APIGatewayV2HTTPResponse resp = handler.handleRequest(event("DELETE", "/items", null), context);
        assertEquals(405, resp.getStatusCode());
    }
}
