# Amway e-Commerce Java Assessment

A Maven multi-module Java 17 project implementing both assessment tasks with clean object-oriented design, Pure Java DDD, Lightweight CQRS, high-concurrency transaction safety, and OWASP security best practices.

> 📐 **Architecture & Requirements Traceability (`SA / SD`)**: See [docs/DESIGN_TRACEABILITY.md](./docs/DESIGN_TRACEABILITY.md) for ADRs (`ADR-CALC-01/02`, `ADR-LOT-01`), full spec-to-code traceability matrix, Mermaid sequence diagram, and ERD.

---

## Project Structure

```text
amway-java-assessment/
├── pom.xml                      # Parent POM (Java 17, JUnit 5, JaCoCo >= 80% Line / 75% Branch)
├── .env.example                 # 12-Factor multi-environment DataSource / HikariCP / JWT / CORS template
├── task1-calculator/            # Task 1: Pure Java high-precision Undo/Redo Calculator (zero framework deps)
└── task2-lottery-service/       # Task 2: Spring Boot 3.4 distributed high-concurrency Lottery Wheel REST API
```

---

## Quick Start & Verification

### Prerequisites
- **JDK 17+**
- **Maven 3.8+**

### 1. Run All Unit, Concurrency, Security Tests & JaCoCo Coverage Gates
```bash
mvn verify
```
Expected result:
- `task1-calculator`: 13/13 JUnit 5 tests pass, JaCoCo Line ≥ 80% & Branch ≥ 75% met.
- `task2-lottery-service`: 12/12 tests pass (including **100,000-trial Monte Carlo distribution**, **50-thread anti-overselling**, **20-thread single-user quota race**, **10-thread concurrent `Idempotency-Key` race**, **zero-orphan-quota 404 guard**, and **JWT/RBAC/CORS**), JaCoCo Line ≥ 80% & Branch ≥ 75% met.

### 2. Run Task 2 Locally (Zero-Install `dev` Profile with H2)
```bash
mvn -pl task2-lottery-service spring-boot:run
```
- **Swagger UI (OpenAPI 3)**: `http://localhost:8080/swagger-ui.html`
- **OpenAPI JSON**: `http://localhost:8080/v3/api-docs`
- **Seeded Demo Accounts (`dev` profile only)**:
  - Admin (`ROLE_ADMIN`): `admin` / `admin123`
  - Member (`ROLE_USER`): `user1` / `user123`
- **Seeded Demo Activity**: ID `1` (`Amway 2026 週年慶幸運轉盤`, 3 prizes totaling 50% + 50% 銘謝惠顧, max 5 draws per user).

### 3. Production Multi-Environment Deployment (`prod` Profile)
> **Security Notice (OWASP A02 / A05)**:
> - Demo accounts (`admin` / `user1`) and seeded sample data in `DataInitializer` are strictly restricted to `@Profile("dev")` and are **never loaded in `prod`**.
> - In `prod` (`application-prod.yml`), both `JWT_SECRET` and `DB_PASSWORD` have **no fallback defaults** — the service fails fast on startup if either environment variable is omitted.

All DataSource, HikariCP pool, JWT, and CORS settings are externalized via environment variables (see `.env.example`):
```bash
export SPRING_PROFILES_ACTIVE=prod
export DB_URL=jdbc:postgresql://db-host:5432/lottery_db
export DB_USERNAME=lottery_user
export DB_PASSWORD=<secret>
export HIKARI_MAX_POOL_SIZE=50
export HIKARI_MIN_IDLE=10
export JWT_SECRET=<strong-256-bit-secret>
export CORS_ALLOWED_ORIGINS=https://shop.example.com

java -jar task2-lottery-service/target/task2-lottery-service-1.0.0-SNAPSHOT.jar
```

---

## Task 1: High-Precision Undo / Redo Calculator (`task1-calculator`)

### Architecture & Design Patterns
- **Strategy Pattern (`BinaryOperation` / `StandardOperation`)**: Decouples `+`, `-`, `*`, `/` from `Calculator`, enabling new operations (e.g. modulo, power) without modifying core code (Open-Closed Principle).
- **Command + Immutable Memento (`CalculationCommand`)**:
  - **Hysteresis Prevention**: Rather than attempting inverse arithmetic on `undo()` (which causes drift like `1 / 3 * 3 = 0.999999` or fails on `5 * 0`), each command captures the immutable `BigDecimal` before/after snapshots (`previousValue` / `nextValue`) for 100% exact restoration.
  - **GoF Reversible Guard**: Zero-net-effect commands (e.g. calling `clear()` when already `0`) do not pollute the undo stack.
- **LIFO `CommandHistory` (`ArrayDeque`)**:
  - Uses `ArrayDeque` instead of legacy synchronized `java.util.Stack` (per JDK `Deque` recommendation) or `LinkedList` (avoids per-node Heap/GC overhead, preserves CPU cache locality, `O(1)` push/pop, disallows `null`).
  - Executing a new operation after `undo()` automatically truncates the pending `redoStack`.
- **Precision & Edge Cases**:
  - Uses `BigDecimal` exclusively (`internalScale = 10`, `displayScale >= 6`, `RoundingMode.HALF_UP`) so chained operations like `1 / 3 * 3` evaluate to `1.000000`.
  - Normalizes `-0.000000` to `0.000000` and rejects division by zero (`0` / `0.000000`) and `null` inputs with `CalculatorException`.

---

## Task 2: Distributed High-Concurrency Lottery Service (`task2-lottery-service`)

### Architecture Highlights
- **Pure Java DDD + Lightweight CQRS**:
  - `domain/`: 100% Pure Java (`WeightedRandomPicker`, `PrizeCandidate`, domain exceptions) with zero Spring/JPA dependencies.
  - `application/command/` vs. `application/query/`: Separates transactional write commands (`DrawLotteryCommandService`, `ManageActivityCommandService`) from read-only DTO projections (`LotteryQueryService` with `@Transactional(readOnly = true)`).
- **Exact Basis-Point Probability (`0..10000` bps)**:
  - Represents `0.00%..100.00%` as integer basis points to eliminate floating-point rounding bugs; the remainder `10000 - sum(prizes)` automatically maps to **「銘謝惠顧」**.
  - Uses `SecureRandom` to prevent RNG prediction attacks (OWASP A02).
- **Stateless Horizontal Scaling & High-Concurrency Consistency**:
  - Zero JVM-local sessions, locks, or in-memory inventory — multiple instances scale horizontally behind a load balancer.
  - **Anti-Over-Drawing (Stock)**: Atomic DB conditional update (`UPDATE prizes SET remaining_stock = remaining_stock - 1 WHERE id = :id AND remaining_stock > 0`). If depleted concurrently (`updated == 0`), safely falls back (**Fail-Closed**) to「銘謝惠顧」.
  - **Anti-Quota-Bypass**: Pre-initializes quota row outside the draw transaction (avoiding HikariCP nested-connection starvation) and executes atomic conditional increment (`used_count + drawCount <= maxDrawsPerUser`).
  - **Anti-Double-Submit**: Optional `Idempotency-Key` header prevents duplicate draws on retries or double-clicks.
- **OWASP Security Controls**:
  - **A01 Broken Access Control**: Stateless JWT + RBAC (`ROLE_USER` / `ROLE_ADMIN`); `userId` is always extracted from the verified JWT `SecurityContext` (prevents IDOR).
  - **A02 Cryptographic Failures**: `BCrypt` password hashing, `SecureRandom` lottery RNG, env-var injected JWT secret.
  - **A03 Injection**: 100% parameterized JPA/JPQL queries + Jakarta `@Valid` input constraints.
  - **A05 Security Misconfiguration**: RFC 7807 `ProblemDetail` unified error responses (`include-stacktrace: never`) + strict env-var CORS origin allowlist (never `*` with credentials).

---

## RESTful API Routes & Parameters

All endpoints communicate via pure JSON (`Content-Type: application/json`) with stateless Bearer JWT (`Authorization: Bearer <token>`).

| Method | Route | Role | Parameters (Header / Path / Query / Body) | Status Codes |
| :--- | :--- | :---: | :--- | :--- |
| `POST` | `/api/v1/auth/login` | Public | Body: `username` (required), `password` (required) | `200`, `400`, `401` |
| `GET` | `/api/v1/activities` | `USER` / `ADMIN` | Query: `status` (optional, default `ACTIVE`) | `200`, `401` |
| `GET` | `/api/v1/activities/{activityId}` | `USER` / `ADMIN` | Path: `activityId` (`Long`) — returns prizes, auto-computed `noPrizeProbabilityBps`, and user's `remainingDraws` | `200`, `401`, `404` |
| `POST` | `/api/v1/activities/{activityId}/draw` | `USER` / `ADMIN` | Path: `activityId`; Header: `Idempotency-Key` (optional); Body: `drawCount` (`Integer`, `1..10`) | `200`, `400`, `401`, `404`, `409` |
| `GET` | `/api/v1/activities/{activityId}/my-records` | `USER` / `ADMIN` | Path: `activityId`; Query: `page` (default `0`), `size` (default `20`, max `100`) — `userId` from JWT | `200`, `401`, `404` |
| `POST` | `/api/v1/admin/activities` | `ADMIN` | Body: `name`, `maxDrawsPerUser` (`>=1`), `startTime`, `endTime`, `prizes[]` (`name`, `stock >= 0`, `probabilityBps 0..10000`, sum `<= 10000`) | `201`, `400`, `401`, `403` |
| `PUT` | `/api/v1/admin/activities/{activityId}/prizes` | `ADMIN` | Path: `activityId`; Body: `prizes[]` (dynamic update of name, stock, and probability; sum `<= 10000`) | `200`, `400`, `401`, `403`, `404` |

### Example Flow (`cURL`)
```bash
# 1. Login as USER
TOKEN=$(curl -s -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"user1","password":"user123"}' | jq -r .accessToken)

# 2. Check Activity #1 Detail (prizes, noPrizeProbabilityBps, remainingDraws)
curl -s http://localhost:8080/api/v1/activities/1 \
  -H "Authorization: Bearer $TOKEN" | jq

# 3. Execute a 3-Draw Spin with Idempotency-Key
curl -s -X POST http://localhost:8080/api/v1/activities/1/draw \
  -H "Authorization: Bearer $TOKEN" \
  -H "Idempotency-Key: demo-spin-001" \
  -H "Content-Type: application/json" \
  -d '{"drawCount": 3}' | jq
```

---

## Production High-Traffic Evolution Blueprint (10,000+ QPS)

For ultra-high-traffic flash campaigns (e.g. peak promotional events), the stateless service cleanly evolves into a **Hot / Cold Path** split without changing the REST contract or `domain/` layer:
1. **Hot Path (Redis + Lua Script)**: Pre-load prize stock and per-user quotas into Redis; execute an atomic Lua script for idempotency check, quota increment, and stock decrement in O(1) sub-millisecond latency.
2. **Cold Path (Message Queue + Outbox Pattern)**: Publish `LotteryDrawnEvent` to Kafka / RabbitMQ for asynchronous batch persistence into PostgreSQL `draw_records` and stock reconciliation.
3. **Horizontal Autoscaling**: Deploy stateless pods on AWS EKS / Kubernetes with HPA on CPU/latency metrics and Read Replicas serving `LotteryQueryService`.
