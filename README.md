# PayWave: event-driven bill payment platform

A demo fintech backend built as Spring Boot microservices. A user signs up, gets a wallet with a welcome bonus, and pays bills (electricity, mobile, DTH...). Money moves asynchronously through Kafka events, every request goes through an API gateway that checks a JWT, and services find each other through a Eureka registry.

**Stack:** Java 17, Spring Boot 3.3, Spring Cloud 2023.0 (Gateway, Netflix Eureka), Spring Security, Spring Data JPA, Spring Kafka, jjwt 0.12, H2, Apache Kafka 3.8 (KRaft), Docker Compose, JUnit 5 + Mockito.

---

## 1. Architecture

```mermaid
flowchart LR
    client([Client / curl / Postman])

    subgraph edge[Edge]
        gw[API Gateway :8080<br/>JWT check, routing,<br/>X-User-Id header]
    end

    eureka[(Eureka<br/>Service Registry :8761)]

    subgraph services[Business services - each with its own DB]
        auth[auth-service :8081<br/>users, BCrypt, issues JWT]
        pay[payment-service :8082<br/>bill payments, status]
        wal[wallet-service :8083<br/>balances, ledger]
        noti[notification-service :8084<br/>email / SMS messages]
    end

    kafka{{Apache Kafka}}

    client -->|HTTPS + Bearer token| gw
    gw -->|lb://SERVICE-NAME| auth & pay & wal & noti
    gw -. looks up instances .-> eureka
    auth & pay & wal & noti -. register + heartbeat .-> eureka

    auth -- user.registered --> kafka
    pay -- payment.initiated --> kafka
    wal -- payment.completed / payment.failed --> kafka
    kafka -- user.registered --> wal & noti
    kafka -- payment.initiated --> wal
    kafka -- payment.completed / failed --> pay & noti
```

Plain-text version:

```
client ──► API Gateway (8080) ──► AUTH / PAYMENT / WALLET / NOTIFICATION   (found via Eureka 8761)
                                         │          │         │
                       user.registered ──┘          │         │
                       payment.initiated ───────────┘         │
                       payment.completed / payment.failed ────┘
                                   all through Kafka topics
```

### Services

| Service | Port | Owns (its own DB) | Publishes | Consumes |
|---|---|---|---|---|
| discovery-server | 8761 | service registry | - | - |
| api-gateway | 8080 | nothing, stateless | - | - |
| auth-service | 8081 | `app_users` | `user.registered` | - |
| payment-service | 8082 | `payments` | `payment.initiated` | `payment.completed`, `payment.failed` |
| wallet-service | 8083 | `wallets`, `wallet_transactions`, `processed_events` | `payment.completed`, `payment.failed` | `user.registered`, `payment.initiated` |
| notification-service | 8084 | `notifications` | (DLT only) | `user.registered`, `payment.completed`, `payment.failed`, `payment.completed.DLT` |

`common` is a small shared jar: event records, topic names, the JWT helper, header names and the error JSON shape.

### The payment flow (a choreography saga)

```mermaid
sequenceDiagram
    actor U as User
    participant G as API Gateway
    participant P as payment-service
    participant K as Kafka
    participant W as wallet-service
    participant N as notification-service

    U->>G: POST /api/payments (Bearer JWT)
    G->>G: verify JWT, add X-User-Id
    G->>P: forward (lb://PAYMENT-SERVICE)
    P->>P: save payment PENDING (DB commit)
    P-->>K: payment.initiated (key = userId)
    P->>U: 202 Accepted {status: PENDING}
    K-->>W: payment.initiated
    W->>W: idempotency check, debit wallet, ledger row (one DB tx)
    alt enough balance
        W-->>K: payment.completed
    else not enough
        W-->>K: payment.failed
    end
    K-->>P: completed / failed -> status SUCCESS / FAILED
    K-->>N: completed / failed -> SMS to user
    U->>G: GET /api/payments/{id}
    G->>P: forward
    P->>U: {status: SUCCESS}
```

Sign-up works the same way: `auth-service` saves the user and publishes `user.registered`; `wallet-service` opens a wallet with Rs 1000 demo money and `notification-service` sends a welcome email. Registration does not wait for either.

---

## 2. Run it

**You need:** Java 17+, Maven 3.9+, Docker (only for Kafka).

```bash
# 1. Start Kafka and Kafka UI
docker compose up -d                  # Kafka on localhost:9092, Kafka UI on http://localhost:8090

# 2. Build and start all six services (Linux / macOS / Git Bash on Windows)
chmod +x *.sh                         # once, if the zip lost the execute bit
./run-all.sh                          # logs in ./logs, stop with ./stop-all.sh

# 3. Wait ~30 seconds for the gateway to receive the registry, then run the full story
./demo.sh
```

**From an IDE or on Windows without Git Bash**, build once with `mvn clean package`, then start the services in this order, each in its own terminal (or run each `*Application` class in IntelliJ):

```bash
java -jar discovery-server/target/discovery-server-1.0.0.jar
java -jar auth-service/target/auth-service-1.0.0.jar
java -jar payment-service/target/payment-service-1.0.0.jar
java -jar wallet-service/target/wallet-service-1.0.0.jar
java -jar notification-service/target/notification-service-1.0.0.jar
java -jar api-gateway/target/api-gateway-1.0.0.jar
```

Useful pages:

- Eureka dashboard: http://localhost:8761 (all five clients should show as UP)
- Kafka UI: http://localhost:8090 (topics, messages, consumer groups, lag)
- H2 console of a service, e.g. http://localhost:8083/h2-console with JDBC URL `jdbc:h2:mem:walletdb`, user `sa`, no password
- Gateway routes: http://localhost:8080/actuator/gateway/routes

Settings you can override with environment variables: `KAFKA_BOOTSTRAP_SERVERS`, `EUREKA_URL`, `JWT_SECRET` (gateway and auth-service must share it), `JWT_EXPIRATION_MINUTES`.

---

## 3. API through the gateway (curl)

```bash
GW=http://localhost:8080

# Register (public)
curl -s -X POST $GW/api/auth/register -H 'Content-Type: application/json' \
  -d '{"username":"karan","email":"karan@example.com","password":"Secret@123","fullName":"Karan"}'

# Login (public) -> copy accessToken
curl -s -X POST $GW/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"karan","password":"Secret@123"}'

TOKEN=<paste accessToken>

# Who am I
curl -s $GW/api/auth/me -H "Authorization: Bearer $TOKEN"

# Wallet (opened automatically after sign-up, Rs 1000 welcome bonus)
curl -s $GW/api/wallets/me -H "Authorization: Bearer $TOKEN"
curl -s -X POST $GW/api/wallets/me/top-up -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"amount":500}'
curl -s $GW/api/wallets/me/transactions -H "Authorization: Bearer $TOKEN"

# Pay a bill -> 202 Accepted, status PENDING. Idempotency-Key is optional.
curl -s -X POST $GW/api/payments -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -H 'Idempotency-Key: bill-2026-12-001' \
  -d '{"billerName":"MSEB Electricity","billType":"ELECTRICITY","consumerNumber":"CN-100200300","amount":450.00}'

# Poll status, list payments
curl -s $GW/api/payments/<paymentId> -H "Authorization: Bearer $TOKEN"
curl -s $GW/api/payments -H "Authorization: Bearer $TOKEN"

# Notifications
curl -s $GW/api/notifications -H "Authorization: Bearer $TOKEN"
```

`billType` is one of `ELECTRICITY, MOBILE_RECHARGE, DTH, BROADBAND, WATER, GAS, CREDIT_CARD`.

Every error has the same shape:

```json
{"timestamp":"...","status":400,"error":"Bad Request","message":"Validation failed",
 "path":"/api/auth/register","fieldErrors":{"email":"must be a well-formed email address"}}
```

**Dead-letter demo:** pay a bill with `"billerName":"FAIL_NOTIFICATION"`. The payment still succeeds, but the notification listener throws on purpose. In `logs/notification-service.log` you will see two retries one second apart, then `DEAD LETTER on payment.completed.DLT`. That shows one broken consumer cannot block the others or the rest of the partition.

---

## 4. Project structure

```
microservices-demo/
├── pom.xml                      parent: Boot 3.3.5, Spring Cloud 2023.0.3, module list
├── common/                      events (records), Topics, JwtUtils, GatewayHeaders, ErrorResponse
├── discovery-server/            @EnableEurekaServer
├── api-gateway/                 routes (application.yml), JwtAuthenticationFilter, CorrelationIdFilter
├── auth-service/                controller / service / repository / entity / dto / exception / config / messaging
├── payment-service/             same layering + PaymentResultListener
├── wallet-service/              same layering + WalletEventListener, ProcessedEvent (idempotency)
├── notification-service/        listeners + DeadLetterListener
├── docker-compose.yml           Kafka (KRaft) + Kafka UI
├── run-all.sh / stop-all.sh     start and stop everything locally
└── demo.sh                      end-to-end story with curl
```

Each business service has the same layers: `controller` (HTTP only), `service` (business rules and transactions), `repository` (Spring Data JPA), `entity`, `dto` (Java records with Bean Validation, never entities on the wire), `exception` (`@RestControllerAdvice`), `config`, `messaging` (Kafka listeners and the after-commit publisher).

Tests: `mvn test` runs 10 unit tests (JWT round trip, forged and expired tokens, wallet debit, insufficient balance, duplicate event skipped, payment idempotency key, late duplicate event ignored).

---

## 5. Design decisions (what, why, where)

**Eureka service registry.** Each service registers its name, host and port on startup and sends a heartbeat every 30 seconds. The gateway routes to `lb://PAYMENT-SERVICE` and Spring Cloud LoadBalancer picks a live instance. Why: no hard-coded URLs, and starting a second payment-service instance adds capacity with zero config change. *Where:* `DiscoveryServerApplication`, `eureka.client.*` in every `application.yml`.

**API gateway.** One entry point on 8080. Why: clients know one URL; cross-cutting work (authentication, correlation id, later rate limiting and CORS) lives in one place instead of six. *Where:* `api-gateway/src/main/resources/application.yml`, `filter/`.

**JWT, checked at the gateway.** `auth-service` hashes passwords with BCrypt, authenticates with Spring Security's `AuthenticationManager`, and signs a token with `uid`, `sub` and `role`. The gateway verifies the signature, expiry and issuer with the same secret, then removes any `X-User-*` header the client sent and adds trusted ones. Services read `@RequestHeader("X-User-Id")`. Why: stateless (no session store), and a forged or expired token is stopped before it reaches any business service. *Where:* `JwtUtils`, `JwtAuthenticationFilter`, `SecurityConfig`.

**Kafka for service-to-service communication.** Why async instead of REST calls: payment-service does not need wallet-service to be up at that moment; the event waits in Kafka. New consumers (say a fraud or rewards service) can subscribe without changing the producer. Spikes are absorbed by the topic.

**Topics, partitions, keys, consumer groups.** Each topic has 3 partitions. Messages are keyed by `userId`, so all events for one user go to one partition and are processed in order. That is also why two payments of the same user never debit the wallet at the same time. Each service uses its own consumer group, so payment-service and notification-service both receive every `payment.completed` event (publish/subscribe); within a group, partitions are shared out between instances (load balancing). *Where:* `KafkaConfig.NewTopic` beans, `OutboundEvent` keys, `spring.kafka.consumer.group-id`.

**JSON events with a shared contract.** Events are Java records in `common`, sent with `JsonSerializer` and read with `JsonDeserializer` wrapped in `ErrorHandlingDeserializer`, with trusted packages limited to `com.paywave.common.events`. Why the wrapper: a malformed message becomes an error we can route to the DLT instead of an endless crash loop.

**At-least-once delivery and idempotent consumers.** Kafka can deliver the same message twice (crash before offset commit, rebalance). wallet-service stores every handled `eventId` in `processed_events` in the same DB transaction as the debit, so a repeat is skipped and a bill is never paid twice. payment-service only moves a payment out of `PENDING` once. notification-service has a unique `eventId` column. On the producer side, `enable.idempotence=true` and `acks=all` stop retries from writing duplicates.

**Retries and dead-letter topic.** `DefaultErrorHandler` retries a failed record twice, one second apart, then `DeadLetterPublishingRecoverer` sends it to `<topic>.DLT` with the exception in the headers and the consumer moves on. Deserialization errors skip retries. *Where:* `KafkaConfig`, `DeadLetterListener`.

**Publish after commit.** Services raise an `OutboundEvent` inside the DB transaction, and `KafkaEventPublisher` sends it from a `@TransactionalEventListener(AFTER_COMMIT)`. Why: we never announce a payment that was rolled back. The remaining gap (DB commits, then Kafka is down) is closed in production with the Transactional Outbox pattern, see section 7.

**Saga instead of a distributed transaction.** The payment spans two databases. Instead of two-phase commit, each service does its local transaction and publishes an event; the next step reacts. Failure is a normal outcome (`payment.failed`) that moves the payment to `FAILED`. This is a choreography saga (no central orchestrator).

**Database per service.** Each service has its own H2 database and never reads another's tables. They share only IDs (`userId`, `paymentId`) and events. Why: services can change their schema and deploy independently.

**Money handling.** `BigDecimal` with `precision 19, scale 2`, never `double`. The wallet has a `@Version` column (optimistic locking) so two concurrent updates cannot silently overwrite each other, and an append-only ledger (`wallet_transactions`) explains every balance change.

**202 Accepted + polling, and Idempotency-Key.** `POST /api/payments` returns 202 with `PENDING` because the result is decided asynchronously. A client that retries a timed-out "Pay" click with the same `Idempotency-Key` gets the original payment back instead of paying twice (unique constraint on `userId + idempotencyKey`).

**Correlation id.** The gateway adds `X-Correlation-Id` to each request and response, so one user action can be traced across service logs.

---

## 6. How to explain this in an interview

**30-second pitch.**
"I built PayWave, a bill payment backend with six Spring Boot services. Clients go through a Spring Cloud Gateway that validates a JWT issued by the auth service and passes the user id downstream. Services register in Eureka, so the gateway routes by service name. A payment is a choreography saga over Kafka: payment-service saves it as PENDING and publishes payment.initiated, wallet-service debits the wallet and publishes completed or failed, and payment-service and notification-service react. Consumers are idempotent because Kafka is at-least-once, failures retry and then go to a dead-letter topic, and each service owns its own database."

**Questions you are likely to get, and the short answer:**

- *Why microservices here?* Wallet, payments and notifications change and scale for different reasons; separate deployables and separate databases let each move on its own. For a small team I would say a modular monolith is also a fair choice.
- *What does Eureka do, and what if it goes down?* Registry of live instances. Clients cache the registry locally, so existing routes keep working for a while; in production you run two or more Eureka nodes. On Kubernetes you would use its built-in service discovery instead.
- *Why validate JWT at the gateway and not in each service?* One place to get it right, and unauthenticated traffic never reaches the services. The trade-off: services trust `X-User-Id`, so they must only be reachable through the gateway (private network). Zero-trust setups also validate the token in each service.
- *How does JWT work? Why stateless?* Header.payload.signature, Base64URL. The server signs with a secret; anyone with the secret can verify without a DB lookup. Downside: you cannot revoke a token before it expires, so keep expiry short and add refresh tokens or a deny-list.
- *Why BCrypt?* Salted and deliberately slow, so a stolen hash table is expensive to brute-force.
- *Why Kafka instead of REST between services?* Loose coupling in time (the consumer can be down), easy fan-out to many consumers, and buffering under load. REST is still right for queries where the caller needs the answer now.
- *Partitions, keys, consumer groups?* Key decides partition; order is guaranteed per partition; one partition is read by one consumer in a group; more partitions = more parallelism. I key by userId so a user's payments stay ordered.
- *What if the same message is delivered twice?* Idempotent consumer: processed-events table written in the same transaction as the side effect.
- *What if a message keeps failing?* Two retries with back-off, then the dead-letter topic, an alert, fix, replay.
- *How do you keep data consistent across services without a distributed transaction?* Saga with compensating or failure events; eventual consistency; the payment shows PENDING until the wallet answers.
- *What if the DB commits but Kafka is down when you publish?* Today the event would be lost, which is why the next step is a Transactional Outbox: write the event to an `outbox` table in the same transaction, and a relay (scheduler or Debezium CDC) publishes it.
- *How do you handle two debits on the same wallet at once?* Same key means same partition and one consumer thread, plus `@Version` optimistic locking as a safety net.
- *How would you trace a request?* Correlation id today; in production Micrometer Tracing with Zipkin or OpenTelemetry, which also propagates trace ids through Kafka headers.

---

## 7. Not production-ready yet (good "what would you improve" answers)

- Transactional Outbox (or Debezium) for guaranteed event publishing.
- PostgreSQL per service with Flyway migrations instead of in-memory H2.
- Secrets from Vault or Kubernetes secrets; RS256 key pair so only auth-service can sign and others only verify.
- Refresh tokens and token revocation; role checks for ADMIN endpoints.
- Resilience4j circuit breaker and rate limiting at the gateway (Redis-backed `RequestRateLimiter`).
- Spring Cloud Config server for central configuration.
- Distributed tracing (Micrometer Tracing + Zipkin), centralized logs (ELK), metrics (Prometheus + Grafana).
- Integration tests with Testcontainers (Kafka, PostgreSQL) and contract tests for the events (or a schema registry with Avro).
- Dockerfiles for each service and Kubernetes manifests.
