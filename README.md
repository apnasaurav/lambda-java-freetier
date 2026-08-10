# lambda-java-freetier

[![Deploy to AWS Lambda](https://github.com/apnasaurav/lambda-java-freetier/actions/workflows/deploy.yml/badge.svg)](https://github.com/apnasaurav/lambda-java-freetier/actions/workflows/deploy.yml)
[![Java 21](https://img.shields.io/badge/Java-21-orange)](https://openjdk.org/projects/jdk/21/)
[![AWS Lambda](https://img.shields.io/badge/AWS-Lambda-FF9900?logo=awslambda&logoColor=white)](https://aws.amazon.com/lambda/)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

Minimal, layered **Spring Boot 3** REST API running on **Java 21 AWS Lambda**, exposed through a **public Lambda Function URL** (no API Gateway) and backed by **DynamoDB**. Ships with a full **CRUD** items API, **31 unit tests** across every layer, and **CI/CD** (GitHub Actions → OIDC → SAM), all inside the AWS Always Free Tier.

## Architecture
```
        HTTPS (public)
Client ───────────────▶ Lambda Function URL ──▶ AWS Lambda (Java 21, arm64)
                          AuthType: NONE            │
                                                    │  serverless-java-container
                                                    │  boots Spring Boot once per
                                                    ▼  container, then dispatches
                                          Spring MVC  @RestController
                                                    │
                                            ItemService  (business rules)
                                                    │
                                          ItemRepository (interface)
                                                    │
                                       DynamoDbItemRepository
                                                    ▼
                                              Amazon DynamoDB
                                          (lambda-java-freetier-items)

CI/CD:  git push main ─▶ GitHub Actions ─▶ OIDC assume-role (no stored keys) ─▶ sam deploy
```

## Package structure
Each concern lives in its own file, following conventional Spring layering:

```
com.apnasaurav.lambda
├── StreamLambdaHandler.java              # Lambda entry point (Function URL payload v2)
├── Application.java                      # @SpringBootApplication entry point
├── config
│   └── DynamoDbConfig.java               # DynamoDbClient bean
├── controller
│   ├── ItemController.java               # REST endpoints for /items
│   └── InfoController.java               # root usage endpoint
├── service
│   ├── ItemService.java                  # business-logic contract
│   └── ItemServiceImpl.java              # ids, timestamps, not-found rules
├── repository
│   ├── ItemRepository.java               # persistence contract
│   └── DynamoDbItemRepository.java       # DynamoDB implementation
├── model
│   └── Item.java                         # domain model
├── dto
│   ├── ItemResponse.java  ItemListResponse.java
│   ├── DeleteResponse.java  InfoResponse.java
│   └── ErrorResponse.java
└── exception
    ├── ItemNotFoundException.java        # -> 404
    ├── InvalidPayloadException.java      # -> 400
    └── GlobalExceptionHandler.java       # uniform JSON error bodies
```

**Why interfaces for the service and repository?** The controller depends on
`ItemService` and the service on `ItemRepository`, never on DynamoDB directly.
That keeps business rules testable with plain mocks and would let the storage
engine change without touching the layers above it.

## Why this design
- **Spring Boot on Lambda** — real `@RestController` / `@Service` / `@Repository` layering, run serverlessly via `aws-serverless-java-container`, so there is no always-on server to pay for.
- **Function URL, AuthType: NONE** — a permanently free public HTTPS endpoint; avoids API Gateway request charges. See [Security](#security) for the tradeoff.
- **DynamoDB (SimpleTable, 5/5 provisioned)** — persistence that stays inside the DynamoDB Always Free Tier (25 GB + 25 RCU/25 WCU).
- **arm64 (Graviton)** — cheaper and free-tier eligible; the shaded JAR is architecture-independent.
- **Lightweight DynamoDB client** — AWS SDK v2 with the `url-connection-client` (apache + netty excluded) to slim the JAR and cut cold-start time.
- **Tested at every layer** — MockMvc for controllers, Mockito for service and repository, plus a `@SpringBootTest` that starts the real context and a handler test driven by a genuine Function URL event. No AWS calls in the test suite, so `mvn test` runs offline in seconds.
- **Cold start tradeoff** — Spring Boot costs roughly 5–6 s on a cold start; warm requests return in well under a second. The function runs at 1024 MB because Lambda scales CPU with memory, which shortens the cold start while staying far inside the free tier.

## API
| Method | Path          | Description                                  | Success |
|--------|---------------|----------------------------------------------|---------|
| POST   | `/items`      | Create an item from the JSON request body    | 201     |
| GET    | `/items/{id}` | Fetch a single item by id                    | 200     |
| PUT    | `/items/{id}` | Replace an existing item's payload           | 200     |
| DELETE | `/items/{id}` | Delete an item by id                         | 200     |
| GET    | `/items`      | List items (up to 50)                        | 200     |
| GET    | `/`           | Usage info                                   | 200     |

Full reference — request/response examples, the error contract, and documented
limitations — is in **[docs/API.md](docs/API.md)**.

## Project structure
```
pom.xml                                  # deps + maven-shade-plugin (fat JAR)
template.yaml                            # AWS SAM: Function + Function URL + DynamoDB table
infra/github-oidc.yaml                   # OIDC provider + CI/CD deploy role
docs/API.md                              # full API reference
postman/                                 # Postman collection covering every endpoint
src/main/java/com/apnasaurav/lambda/     # application code (see Architecture above)
src/main/resources/application.properties
src/test/java/com/apnasaurav/lambda/     # 31 JUnit 5 tests mirroring the same packages
```

## Build & test
```bash
mvn clean package        # runs unit tests, then produces target/lambda-java-freetier.jar (fat JAR)
mvn test                 # run the JUnit 5 test suite only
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
> **Live demo:** the deployed base URL is
> `https://xqnomfnf5mrvym7dqmhj2l34k40oyqvt.lambda-url.eu-north-1.on.aws`
> — swap it into the examples below (or use the Postman collection in `postman/`).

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
- A `$0.01` AWS Budget alert is configured as a billing safety net.

## Security
This demo uses a **public Function URL with `AuthType: NONE`** so it can be tried without credentials. That is intentional for a portfolio/demo, but for a production workload you would add one of:
- **IAM auth** (`AuthType: AWS_IAM`) + SigV4-signed requests, or
- an **API key / Cognito / Lambda authorizer** in front (via API Gateway), and
- **input size limits, rate limiting/WAF, and request validation** on write paths.

The write endpoints already validate JSON and use a DynamoDB `attribute_exists(id)` condition so update/delete return `404` (not silent success) for missing items.

## License
Released under the [MIT License](LICENSE).
