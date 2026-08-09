package com.apnasaurav.lambda.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/**
 * Wiring for the DynamoDB client.
 *
 * <p>The lightweight URL-connection HTTP client is used instead of the default
 * Apache/Netty clients to keep the deployment artefact small and shorten cold
 * starts. The region and credentials are resolved from the standard AWS
 * environment variables that Lambda injects, so nothing is hard-coded.</p>
 */
@Configuration
public class DynamoDbConfig {

    @Bean
    public DynamoDbClient dynamoDbClient() {
        return DynamoDbClient.builder()
                .httpClient(UrlConnectionHttpClient.create())
                .build();
    }
}
