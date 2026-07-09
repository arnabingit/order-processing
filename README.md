# Order Processing System

A backend service for an E-commerce Order Processing System, built with **Java 21 + Spring Boot 3.3**
using an **in-memory** store (no external database).

## Features (requirement mapping)

| Requirement | Implementation |
| --- | --- |
| Create an order with multiple items | `POST /api/orders` |
| Retrieve order details by ID | `GET /api/orders/{id}` |
| Update order status (PENDING → PROCESSING → SHIPPED → DELIVERED) | `PATCH /api/orders/{id}/status` |
| Background job: PENDING → PROCESSING every 5 min | `OrderProcessingScheduler` (`@Scheduled`, configurable interval) |
| List all orders, optionally filtered by status | `GET /api/orders?status=...` |
| Cancel an order (only if PENDING) | `POST /api/orders/{id}/cancel` |

## Build & Run

> Requires a **JDK 21** (a JRE is not enough — `javac` is needed). The CI/clean box used a
> downloaded Temurin JDK 21; point `JAVA_HOME` at any JDK 21.

```bash
export JAVA_HOME=<path-to-jdk-21>
export PATH=$JAVA_HOME/bin:$PATH
mvn test                 # run unit + integration tests
mvn spring-boot:run      # start on http://localhost:8080
```

### Configuration
`src/main/resources/application.properties`:

```
orders.scheduler.interval-ms=300000   # 5 minutes (requirement default)
```

Override the schedule without recompiling, e.g. to demo quickly:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments=--orders.scheduler.interval-ms=2000
```

## API Examples

```bash
# Create
curl -X POST localhost:8080/api/orders -H 'Content-Type: application/json' \
  -d '{"customerName":"Alice","customerEmail":"alice@example.com",
       "items":[{"productName":"Book","quantity":2,"unitPrice":9.99}]}'

# Get
curl localhost:8080/api/orders/{id}

# List, filtered
curl "localhost:8080/api/orders?status=PENDING"

# Update status
curl -X PATCH localhost:8080/api/orders/{id}/status \
  -H 'Content-Type: application/json' -d '{"status":"SHIPPED"}'

# Cancel (only while PENDING)
curl -X POST localhost:8080/api/orders/{id}/cancel
```

### Error handling
- Unknown order id → `404`
- Cancel a non-PENDING order → `400`
- Invalid/empty payload (bad email, no items, negative qty) → `400` with field messages

## Tests

- `OrderServiceTest` — unit tests (Mockito) for business rules: total calculation,
  cancel-only-when-PENDING, and `promotePendingToProcessing`.
- `OrderControllerIntegrationTest` — full HTTP layer via `@SpringBootTest` + MockMvc:
  create/get/list/filter/status-update/cancel, plus 400/404 validation paths.

```bash
mvn test   # 11 tests, all passing
```

## Project Structure

```
src/main/java/com/example/orders/
  OrderProcessingApplication.java      # @SpringBootApplication + @EnableScheduling
  model/      Order, OrderItem, OrderStatus
  repository/ OrderRepository (iface) + InMemoryOrderRepository (ConcurrentHashMap)
  service/    OrderService (business rules)
  controller/ OrderController (REST) + dto/ (request/response)
  scheduler/  OrderProcessingScheduler (@Scheduled)
  exception/  OrderNotFoundException, InvalidOrderOperationException, GlobalExceptionHandler
```

## AI-Assisted Development — Notes for the Reviewer

This solution was built with an AI coding agent (OpenCode) driving the implementation.
The agent proposed the architecture, generated all code and tests, and the human iterated
on the results. Below is an honest account of what AI was used for, the issues that surfaced,
and how they were corrected.

### What AI was used for
1. **Scaffolding & architecture** — chose Spring Boot 3.3 + Java 21, in-memory
   `ConcurrentHashMap` repository, layered design (controller / service / repository / DTOs).
2. **Boilerplate generation** — entity/getter/setter code, Maven `pom.xml`, validation
   annotations, the `@RestControllerAdvice` global exception handler.
3. **Tests** — generated both Mockito unit tests and MockMvc integration tests.
4. **Verification** — generated the curl-based end-to-end checks and diagnosed failures.

### Issues found and how they were corrected
1. **Environment had only a JRE, no JDK.** `mvn` failed with
   *"release version 21 not supported"* because `javac` was missing
   (`openjdk-21-jre-headless` only). The agent confirmed the absence of `javac`, then
   **downloaded a portable Temurin JDK 21** and built with `JAVA_HOME` pointed at it
   (no root/apt needed). *Lesson: verify a real JDK exists before assuming Maven can compile.*
2. **Background server held the tool's output pipe.** Running `mvn spring-boot:run &`
   inside the shell caused commands to hang with no output, because the forked JVM kept the
   session's stdout pipe open. **Fix:** launch the server via `setsid ... </dev/null >log 2>&1 &`
   inside a `timeout`-wrapped script and `pkill` the actual `OrderProcessingApplication`
   process at the end, so the script always exits cleanly.
3. **My own test script, not the app, had a bug.** A live `PATCH` returned `405` with
   `Allow: GET`. Investigation showed the curl URL was `/api/orders/{id}` (missing `/status`),
   so it matched the GET-only handler. The app's `@PatchMapping("/{id}/status")` was correct
   (the MockMvc test already proved it). **Fix:** corrected the curl URL; re-run confirmed
   `PATCH → 200` and the order became `SHIPPED`, and cancelling a shipped order correctly
   returned `400`.
4. **Scheduler interval not applied via `-D`.** Passing `-Dorders.scheduler.interval-ms=...`
   to `mvn spring-boot:run` did not reach the app (it sets a Maven system property, not an
   app argument). **Fix:** pass it as an application argument—
   `-Dspring-boot.run.arguments=--orders.scheduler.interval-ms=2000`—and the scheduler then
   promoted the PENDING order to PROCESSING, logging *"Promoted 1 PENDING order(s)..."*.

### What I would change for production
- Replace the in-memory store with a real DB (JPA/Hibernate + Postgres) and make the
  promotion job idempotent/transactional to avoid double-processing under concurrency.
- Add an OpenAPI spec, auth, and pagination on `listOrders`.
