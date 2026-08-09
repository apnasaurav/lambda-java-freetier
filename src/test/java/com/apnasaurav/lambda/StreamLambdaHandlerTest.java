package com.apnasaurav.lambda;

import com.amazonaws.services.lambda.runtime.Context;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drives the real Lambda entry point with a genuine Lambda Function URL event
 * (API Gateway HTTP API payload format 2.0).
 *
 * <p>This is the only test that exercises event deserialisation and the Spring
 * context together. MockMvc tests bypass both, so they cannot detect a handler
 * wired for the wrong payload format or a context that fails to start — either
 * of which reaches production as an opaque HTTP 502.
 */
class StreamLambdaHandlerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final StreamLambdaHandler handler = new StreamLambdaHandler();

    @Test
    void returnsUsageInfoForFunctionUrlEvent() throws Exception {
        JsonNode response = invoke("GET", "/");

        assertEquals(200, response.get("statusCode").asInt());

        JsonNode body = MAPPER.readTree(response.get("body").asText());
        assertEquals("Items API", body.get("message").asText());
        assertTrue(body.get("usage").asText().contains("POST /items"));
    }

    @Test
    void returnsJsonNotFoundForUnknownPath() throws Exception {
        JsonNode response = invoke("GET", "/does-not-exist");

        assertEquals(404, response.get("statusCode").asInt());

        JsonNode body = MAPPER.readTree(response.get("body").asText());
        assertEquals("Not found", body.get("error").asText());
    }

    private JsonNode invoke(String method, String path) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        handler.handleRequest(
                new ByteArrayInputStream(functionUrlEvent(method, path).getBytes(StandardCharsets.UTF_8)),
                output,
                stubContext());
        return MAPPER.readTree(output.toString(StandardCharsets.UTF_8));
    }

    private static String functionUrlEvent(String method, String path) {
        return """
                {"version":"2.0","routeKey":"$default","rawPath":"%s","rawQueryString":"",
                 "headers":{"content-type":"application/json","accept":"*/*"},
                 "requestContext":{"accountId":"anonymous","apiId":"test",
                   "domainName":"test.lambda-url.eu-north-1.on.aws","domainPrefix":"test",
                   "http":{"method":"%s","path":"%s","protocol":"HTTP/1.1",
                     "sourceIp":"127.0.0.1","userAgent":"junit"},
                   "requestId":"test-request","routeKey":"$default","stage":"$default",
                   "time":"01/Jan/2025:00:00:00 +0000","timeEpoch":1735689600000},
                 "isBase64Encoded":false}
                """.formatted(path, method, path);
    }

    private static Context stubContext() {
        return (Context) Proxy.newProxyInstance(
                StreamLambdaHandlerTest.class.getClassLoader(),
                new Class<?>[]{Context.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getAwsRequestId" -> "test-request";
                    case "getFunctionName" -> "lambda-java-freetier";
                    case "getFunctionVersion" -> "$LATEST";
                    case "getMemoryLimitInMB" -> 1024;
                    case "getRemainingTimeInMillis" -> 30_000;
                    case "getLogGroupName" -> "/aws/lambda/lambda-java-freetier";
                    case "getLogStreamName" -> "test";
                    default -> null;
                });
    }
}
