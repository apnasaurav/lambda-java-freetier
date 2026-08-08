# lambda-java-freetier

Minimal, framework-free Java 21 AWS Lambda REST API exposed through a **public Lambda Function URL** (no API Gateway). Designed to stay inside the AWS Always Free Tier (1M requests + 400,000 GB-seconds/month).

## Why this design
- **No Spring Boot** — plain `aws-lambda-java-core` + `aws-lambda-java-events`, so memory overhead and cold starts stay small.
- **Function URL, AuthType: NONE** — a permanently free public HTTPS endpoint; avoids API Gateway request charges.
- **DynamoDB (SimpleTable, 5/5 provisioned)** — persistence that stays inside the DynamoDB Always Free Tier (25 GB + 25 RCU/25 WCU).
- **arm64 (Graviton)** — cheaper and free-tier eligible; the shaded JAR is architecture-independent.
- **Lightweight DynamoDB client** — AWS SDK v2 with the `url-connection-client` (apache + netty excluded) to slim the JAR and cut cold-start time.

## API
| Method | Path          | Description                                  | Success |
|--------|---------------|----------------------------------------------|---------|
| POST   | `/items`      | Create an item from the JSON request body    | 201     |
| GET    | `/items/{id}` | Fetch a single item by id                    | 200     |
| PUT    | `/items/{id}` | Replace an existing item's payload           | 200     |
| DELETE | `/items/{id}` | Delete an item by id                         | 200     |
| GET    | `/items`      | List items (up to 50)                        | 200     |
| GET    | `/`           | Usage info                                   | 200     |

## Project structure
```
pom.xml                                  # deps + maven-shade-plugin (fat JAR)
template.yaml                            # AWS SAM: Function + Function URL + DynamoDB table
infra/github-oidc.yaml                   # OIDC provider + CI/CD deploy role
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

> CI/CD pushes to `main` deploy automatically via GitHub Actions OIDC. Because
> the deploy role now also creates the DynamoDB table, redeploy the OIDC stack
> (`infra/github-oidc.yaml`) once after pulling DynamoDB changes so the role has
> `dynamodb:CreateTable` and friends.

## Try it (create, then read)
Create an item:
```bash
curl -X POST "https://<your-id>.lambda-url.<region>.on.aws/items" \
  -H "Content-Type: application/json" \
  -d '{"name":"Saurav","role":"admin"}'
```
Response (`201 Created`):
```json
{
  "id": "6f1c2e0a-...-b3d9",
  "payload": { "name": "Saurav", "role": "admin" },
  "createdAt": "2026-08-08T21:00:00Z"
}
```
Read it back with the returned `id`:
```bash
curl "https://<your-id>.lambda-url.<region>.on.aws/items/<id>"
```
List items:
```bash
curl "https://<your-id>.lambda-url.<region>.on.aws/items"
```
Update an item (replaces the payload):
```bash
curl -X PUT "https://<your-id>.lambda-url.<region>.on.aws/items/<id>" \
  -H "Content-Type: application/json" \
  -d '{"name":"Saurav","role":"editor"}'
```
Delete an item:
```bash
curl -X DELETE "https://<your-id>.lambda-url.<region>.on.aws/items/<id>"
```

## Free-tier notes
- Function URLs themselves are free; you pay only for Lambda requests + compute (both covered by the Always Free Tier).
- The DynamoDB table uses 5/5 provisioned capacity, well within the always-free 25 RCU/25 WCU + 25 GB.
