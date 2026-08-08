# lambda-java-freetier

Minimal, framework-free Java 21 AWS Lambda REST API exposed through a **public Lambda Function URL** (no API Gateway). Designed to stay inside the AWS Always Free Tier (1M requests + 400,000 GB-seconds/month).

## Why this design
- **No Spring Boot** — plain `aws-lambda-java-core` + `aws-lambda-java-events`, so memory overhead and cold starts stay small.
- **Function URL, AuthType: NONE** — a permanently free public HTTPS endpoint; avoids API Gateway request charges.
- **256 MB memory + `ReservedConcurrentExecutions: 5`** — efficient footprint and a hard concurrency cap so a traffic loop/spike can never blow past the free tier.
- **arm64 (Graviton)** — cheaper and free-tier eligible; the shaded JAR is architecture-independent.

## Project structure
```
pom.xml                                  # deps + maven-shade-plugin (fat JAR)
template.yaml                            # AWS SAM: Function + Function URL
src/main/java/com/example/lambda/ApiHandler.java
```

## Build
```bash
mvn clean package        # produces target/lambda-java-freetier.jar (fat/shadow JAR)
```

## Deploy (AWS SAM CLI)
```bash
sam deploy --guided      # first time; then `sam deploy`
```
The stack output `FunctionUrl` is your public endpoint.

## Try it
```bash
curl "https://<your-id>.lambda-url.<region>.on.aws/?name=Saurav&payload=%7B%22role%22%3A%22admin%22%7D"
```
Response:
```json
{
  "message": "Hello, Saurav!",
  "method": "GET",
  "queryParameters": { "name": "Saurav", "payload": "{\"role\":\"admin\"}" },
  "parsedPayload": { "role": "admin" },
  "requestId": "..."
}
```

## Free-tier notes
- Function URLs themselves are free; you pay only for Lambda requests + compute (both covered by the Always Free Tier).
- The `ReservedConcurrentExecutions: 5` cap is your billing safety net — lower/raise it to taste.
