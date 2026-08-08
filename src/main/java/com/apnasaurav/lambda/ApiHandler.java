package com.apnasaurav.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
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

import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Native AWS Lambda handler (Function URL v2) backed by DynamoDB.
 *
 * <p>Routes:</p>
 * <ul>
 *   <li>POST   /items        - create an item from the JSON request body</li>
 *   <li>GET    /items/{id}   - fetch a single item by id</li>
 *   <li>PUT    /items/{id}   - replace an existing item's payload</li>
 *   <li>DELETE /items/{id}   - delete an item by id</li>
 *   <li>GET    /items        - list items (up to 50)</li>
 *   <li>GET    /             - usage info</li>
 * </ul>
 *
 * <p>No framework is used to keep memory and cold starts low. The DynamoDB
 * client uses the lightweight URL-connection HTTP client.</p>
 */
public class ApiHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final DynamoDbClient ddb;
    private final String tableName;

    /** Production constructor used by the Lambda runtime. */
    public ApiHandler() {
        this(defaultClient(), System.getenv("TABLE_NAME"));
    }

    /** Injectable constructor for unit tests. */
    ApiHandler(DynamoDbClient ddb, String tableName) {
        this.ddb = ddb;
        this.tableName = tableName;
    }

    private static DynamoDbClient defaultClient() {
        // Built once and reused across warm invocations.
        return DynamoDbClient.builder()
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }

    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context context) {
        try {
            String method = event.getRequestContext().getHttp().getMethod();
            String path = event.getRawPath() == null ? "/" : event.getRawPath();
            if (path.length() > 1 && path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }

            if (path.equals("/")) {
                return info(method);
            }
            if (path.equals("/items")) {
                if (method.equalsIgnoreCase("POST")) return createItem(event);
                if (method.equalsIgnoreCase("GET")) return listItems();
                return json(405, error("Use POST to create or GET to list items"));
            }
            if (path.startsWith("/items/")) {
                String id = path.substring("/items/".length());
                if (method.equalsIgnoreCase("GET")) return getItem(id);
                if (method.equalsIgnoreCase("PUT")) return updateItem(id, event);
                if (method.equalsIgnoreCase("DELETE")) return deleteItem(id);
                return json(405, error("Use GET, PUT or DELETE on an item by id"));
            }
            return json(404, error("Not found: " + path));
        } catch (Exception e) {
            if (context != null && context.getLogger() != null) {
                context.getLogger().log("Unhandled error: " + e);
            }
            return json(500, error("Internal server error"));
        }
    }

    private APIGatewayV2HTTPResponse info(String method) {
        ObjectNode n = MAPPER.createObjectNode();
        n.put("message", "Items API");
        n.put("usage", "POST /items (JSON body) to create, GET /items/{id} to read, PUT /items/{id} to update, DELETE /items/{id} to delete, GET /items to list");
        n.put("method", method);
        return json(200, n);
    }

    private APIGatewayV2HTTPResponse createItem(APIGatewayV2HTTPEvent event) throws Exception {
        String body = decodeBody(event);
        if (body == null || body.isBlank()) {
            return json(400, error("Request body is required (JSON)"));
        }

        JsonNode parsed;
        try {
            parsed = MAPPER.readTree(body);
        } catch (Exception e) {
            return json(400, error("Request body must be valid JSON"));
        }

        String id = UUID.randomUUID().toString();
        String createdAt = Instant.now().toString();

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("id", AttributeValue.fromS(id));
        item.put("payload", AttributeValue.fromS(MAPPER.writeValueAsString(parsed)));
        item.put("createdAt", AttributeValue.fromS(createdAt));

        ddb.putItem(PutItemRequest.builder().tableName(tableName).item(item).build());

        ObjectNode n = MAPPER.createObjectNode();
        n.put("id", id);
        n.set("payload", parsed);
        n.put("createdAt", createdAt);
        return json(201, n);
    }

    private APIGatewayV2HTTPResponse getItem(String id) throws Exception {
        if (id == null || id.isBlank()) {
            return json(400, error("Item id is required"));
        }
        GetItemResponse resp = ddb.getItem(GetItemRequest.builder()
                .tableName(tableName)
                .key(Map.of("id", AttributeValue.fromS(id)))
                .build());

        if (!resp.hasItem() || resp.item().isEmpty()) {
            return json(404, error("No item found with id: " + id));
        }
        return json(200, toJson(resp.item()));
    }

    private APIGatewayV2HTTPResponse updateItem(String id, APIGatewayV2HTTPEvent event) throws Exception {
        if (id == null || id.isBlank()) {
            return json(400, error("Item id is required"));
        }

        String body = decodeBody(event);
        if (body == null || body.isBlank()) {
            return json(400, error("Request body is required (JSON)"));
        }

        JsonNode parsed;
        try {
            parsed = MAPPER.readTree(body);
        } catch (Exception e) {
            return json(400, error("Request body must be valid JSON"));
        }

        String updatedAt = Instant.now().toString();
        try {
            ddb.updateItem(UpdateItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of("id", AttributeValue.fromS(id)))
                    .conditionExpression("attribute_exists(id)")
                    .updateExpression("SET payload = :p, updatedAt = :u")
                    .expressionAttributeValues(Map.of(
                            ":p", AttributeValue.fromS(MAPPER.writeValueAsString(parsed)),
                            ":u", AttributeValue.fromS(updatedAt)))
                    .build());
        } catch (ConditionalCheckFailedException e) {
            return json(404, error("No item found with id: " + id));
        }

        ObjectNode n = MAPPER.createObjectNode();
        n.put("id", id);
        n.set("payload", parsed);
        n.put("updatedAt", updatedAt);
        return json(200, n);
    }

    private APIGatewayV2HTTPResponse deleteItem(String id) {
        if (id == null || id.isBlank()) {
            return json(400, error("Item id is required"));
        }
        try {
            ddb.deleteItem(DeleteItemRequest.builder()
                    .tableName(tableName)
                    .key(Map.of("id", AttributeValue.fromS(id)))
                    .conditionExpression("attribute_exists(id)")
                    .build());
        } catch (ConditionalCheckFailedException e) {
            return json(404, error("No item found with id: " + id));
        }

        ObjectNode n = MAPPER.createObjectNode();
        n.put("deleted", id);
        return json(200, n);
    }

    private APIGatewayV2HTTPResponse listItems() throws Exception {
        ScanResponse resp = ddb.scan(ScanRequest.builder()
                .tableName(tableName)
                .limit(50)
                .build());

        ArrayNode arr = MAPPER.createArrayNode();
        for (Map<String, AttributeValue> it : resp.items()) {
            arr.add(toJson(it));
        }
        ObjectNode root = MAPPER.createObjectNode();
        root.put("count", arr.size());
        root.set("items", arr);
        return json(200, root);
    }

    private String decodeBody(APIGatewayV2HTTPEvent event) {
        String body = event.getBody();
        if (Boolean.TRUE.equals(event.getIsBase64Encoded()) && body != null) {
            return new String(Base64.getDecoder().decode(body));
        }
        return body;
    }

    private ObjectNode toJson(Map<String, AttributeValue> item) throws Exception {
        ObjectNode n = MAPPER.createObjectNode();
        n.put("id", item.get("id").s());
        if (item.containsKey("payload")) {
            n.set("payload", MAPPER.readTree(item.get("payload").s()));
        }
        if (item.containsKey("createdAt")) {
            n.put("createdAt", item.get("createdAt").s());
        }
        return n;
    }

    private ObjectNode error(String message) {
        ObjectNode n = MAPPER.createObjectNode();
        n.put("error", message);
        return n;
    }

    private APIGatewayV2HTTPResponse json(int status, JsonNode body) {
        Map<String, String> headers = new HashMap<>();
        headers.put("Content-Type", "application/json");

        String serialized;
        try {
            serialized = MAPPER.writeValueAsString(body);
        } catch (Exception e) {
            serialized = "{\"error\":\"failed to serialize response\"}";
            status = 500;
        }

        APIGatewayV2HTTPResponse response = new APIGatewayV2HTTPResponse();
        response.setStatusCode(status);
        response.setHeaders(headers);
        response.setBody(serialized);
        response.setIsBase64Encoded(false);
        return response;
    }
}
