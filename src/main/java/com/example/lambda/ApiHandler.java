package com.example.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.HashMap;
import java.util.Map;

/**
 * Native AWS Lambda handler for a Function URL (payload format v2).
 *
 * <p>Handles a GET request: reads query parameters, parses an optional JSON
 * string, and returns a structured HTTP 200 JSON payload. No framework is used
 * to keep the memory footprint small and cold starts fast.</p>
 */
public class ApiHandler implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    // ObjectMapper is thread-safe and expensive to build, so create it once
    // and reuse it across warm invocations.
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context context) {
        try {
            String method = event.getRequestContext() != null
                    && event.getRequestContext().getHttp() != null
                    ? event.getRequestContext().getHttp().getMethod()
                    : "UNKNOWN";

            if (!"GET".equalsIgnoreCase(method)) {
                return jsonResponse(405, error("Method " + method + " not allowed; use GET"));
            }

            Map<String, String> queryParams = event.getQueryStringParameters() != null
                    ? event.getQueryStringParameters()
                    : Map.of();

            String name = queryParams.getOrDefault("name", "world");

            // Parse a basic JSON string (e.g. ?payload={"role":"admin"}); tolerate absence/garbage.
            JsonNode parsedPayload = parseJson(queryParams.get("payload"));

            ObjectNode body = MAPPER.createObjectNode();
            body.put("message", "Hello, " + name + "!");
            body.put("method", method);
            body.set("queryParameters", MAPPER.valueToTree(queryParams));
            body.set("parsedPayload", parsedPayload);
            body.put("requestId", context.getAwsRequestId());

            return jsonResponse(200, body);
        } catch (Exception e) {
            context.getLogger().log("Unhandled error: " + e);
            return jsonResponse(500, error("Internal server error"));
        }
    }

    private JsonNode parseJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return MAPPER.nullNode();
        }
        try {
            return MAPPER.readTree(raw);
        } catch (Exception e) {
            ObjectNode node = MAPPER.createObjectNode();
            node.put("error", "invalid JSON in 'payload' parameter");
            return node;
        }
    }

    private ObjectNode error(String message) {
        ObjectNode node = MAPPER.createObjectNode();
        node.put("error", message);
        return node;
    }

    private APIGatewayV2HTTPResponse jsonResponse(int status, JsonNode body) {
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
