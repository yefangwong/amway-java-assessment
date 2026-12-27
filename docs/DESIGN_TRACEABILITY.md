# Architecture & Requirements Traceability (`SA / SD`)

This document maps every requirement in the assessment specification to its Architecture Decision Records (ADRs), visual architecture diagrams, implementation classes, and automated verification tests.

---

## 1. Key Architecture Decision Records (ADRs)

### ADR-CALC-01: Immutable Memento Snapshot to Prevent Undo/Redo Hysteresis Drift
- **Requirement Source**: Task 1 — Design Pattern (`A.1`), LIFO `undo`/`redo` (`B.2`), precision `>= 6` decimal places (`B.3`).
- **Problem**: Implementing `undo()` via inverse arithmetic causes **Hysteresis drift** (e.g. `1 / 3 = 0.333333` → inverse `× 3 = 0.999999 != 1`) and fails completely on irreversible operations (`5 × 0 = 0`).
- **Decision**: Leverage `java.math.BigDecimal` immutability to store exact before/after snapshots (`previousValue`, `nextValue`) inside `CalculationCommand`. Combined with `isReversible()` to skip zero-net-effect commands (e.g. `clear()` when already `0`).
- **Verification**: `CalculatorTest#shouldUndoAndRedoWithoutHysteresisDrift`

### ADR-CALC-02: `ArrayDeque` over `Stack` and `LinkedList` for LIFO `CommandHistory`
- **Requirement Source**: Task 1 — LIFO `undo`/`redo` (`B.2`) & data structure selection best practices.
- **Decision**: Use `Deque<CalculationCommand> = new ArrayDeque<>()` instead of legacy synchronized `java.util.Stack` (per JDK `Deque` Javadoc recommendation) or `LinkedList` (avoids per-node Heap/GC overhead, superior CPU cache locality, `O(1)` amortized push/pop, disallows `null`).
- **Verification**: `CommandHistory.java`, `CalculatorTest#shouldClearRedoStackWhenNewOperationExecutedAfterUndo`

### ADR-LOT-01: Basis Points (`bps`), Anti-IDOR (OWASP A01), and Per-User Serialized Idempotency
- **Requirement Source**: Task 2 — Prize probability sum = 100% with dynamic config (`A.1`), anti-duplicate draw & anti-overselling (`A.3`, `B.2`), Auth/RBAC & OWASP security (`C.2`).
- **Decisions**:
  1. **Basis Points (`0..10000 bps`, `1 bps = 0.01%`)**: Eliminates floating-point summation bugs (`0.1 + 0.2 != 0.3`), supports `0.01%` grand-prize precision, and maps directly to `SecureRandom.nextInt(10_000)`.
  2. **Anti-IDOR (OWASP A01)**: User identity for `/draw` and `/my-records` is strictly extracted from verified JWT `SecurityContext` (`@AuthenticationPrincipal`), never accepted as a client-supplied parameter.
  3. **Concurrency & Idempotency**: Pre-create quota row outside the draw transaction (preventing HikariCP nested `REQUIRES_NEW` pool starvation), then acquire a fine-grained per-user row lock (`SELECT ... FOR UPDATE`) before checking `Idempotency-Key` and executing atomic conditional SQL (`used_count + N <= max`, `remaining_stock > 0`).
- **Verification**: `WeightedRandomPickerTest`, `LotteryConcurrencyIntegrationTest`, `LotteryApiSecurityIntegrationTest`

---

## 2. Requirements-to-Code Traceability Matrix

| Spec Item | Requirement Summary | Design / Pattern | Implementation | Verification Test |
| :--- | :--- | :--- | :--- | :--- |
| **Task 1 A.1** | Appropriate Design Patterns | Strategy + Command + Immutable Memento + Facade | `BinaryOperation`, `StandardOperation`, `CalculationCommand`, `Calculator` | `CalculatorTest#shouldSupportCustomBinaryOperation` |
| **Task 1 B.1–B.2** | `+ - * /`, clear, LIFO `undo`/`redo` | `ArrayDeque` LIFO + branch truncation on new op | `CommandHistory`, `Calculator` | `CalculatorTest#shouldClearRedoStackWhenNewOperationExecutedAfterUndo` |
| **Task 1 B.3–B.5** | Precision `>= 6`, negatives, validation | `BigDecimal` (`internalScale=10`, `displayScale=6`, `HALF_UP`), `-0` norm | `Calculator`, `CalculatorException` | `CalculatorTest#shouldMaintainPrecisionAcrossChainedDivisionAndMultiplication` |
| **Task 2 A.1** | Dynamic prizes, stock, probability + 銘謝惠顧 = 100% | Integer basis points (`0..10000`) + `SecureRandom` | `WeightedRandomPicker`, `ManageActivityCommandService` | `WeightedRandomPickerTest#shouldMatchConfiguredProbabilityDistribution` |
| **Task 2 A.2** | Single & multi-draw, per-activity user limit | Single REST endpoint (`drawCount 1..10`) + per-activity `maxDrawsPerUser` | `LotteryController`, `DrawLotteryCommandService` | `LotteryApiSecurityIntegrationTest#shouldSupportFullAdminAndUserEndToEndFlow` |
| **Task 2 A.3 + B.2** | Anti-duplicate draw, anti-overselling, concurrency consistency | Per-user `FOR UPDATE` + `Idempotency-Key` + atomic SQL (`stock > 0`) + Fail-Closed fallback | `DrawLotteryCommandService`, `PrizeRepository`, `UserActivityQuotaRepository` | `LotteryConcurrencyIntegrationTest` (50-thread stock race, 20-thread quota race, 10-thread idempotency race) |
| **Task 2 B.1 + B.3** | Stateless horizontal scale & env-var DataSource/Pool | Zero JVM state + 12-Factor `application.yml` / `application-prod.yml` | `application.yml`, `application-prod.yml`, `.env.example` | `LotteryApiSecurityIntegrationTest` |
| **Task 2 C.1–C.4** | RESTful JSON, CORS, Auth/RBAC, error handling, API docs | Spring Security JWT/RBAC, CORS allowlist, RFC 7807 `ProblemDetail`, OpenAPI 3 | `SecurityConfig`, `GlobalExceptionHandler`, `OpenApiConfig` | `LotteryApiSecurityIntegrationTest#shouldEnforceAuthenticationAndRoleBasedAccessControl` |

---

## 3. High-Concurrency Draw Sequence Diagram

```mermaid
sequenceDiagram
    participant U as User (JWT)
    participant C as LotteryController
    participant S as DrawLotteryCommandService
    participant DB as RDBMS (Atomic SQL)
    participant P as WeightedRandomPicker

    U->>C: POST /api/v1/activities/{id}/draw (drawCount, Idempotency-Key)
    C->>S: execute(userIdFromJwt, activityId, drawCount, key)
    S->>DB: 1. existsById(activityId) [Fail-Fast 404, no orphan quota]
    S->>DB: 2. ensureQuotaRowExists (outside tx, prevents HikariCP deadlock)
    rect rgb(240, 248, 255)
        Note over S,DB: Begin TransactionTemplate
        S->>DB: 3. SELECT quota FOR UPDATE (per-user row lock)
        alt Idempotency-Key already recorded
            DB-->>S: Existing DrawRecords
            S-->>C: 200 OK (idempotentReplay = true)
        else New Request
            S->>DB: 4. UPDATE quota SET used_count = used_count + N WHERE used_count + N <= max
            alt Quota Exceeded
                S-->>C: 409 Conflict
            else Quota Reserved
                loop 1..drawCount
                    S->>P: Sample using SecureRandom (0..9999 bps)
                    alt Physical Prize Selected
                        S->>DB: 5. UPDATE prizes SET remaining_stock = remaining_stock - 1 WHERE stock > 0
                        alt Updated = 0 (Concurrently Depleted)
                            Note over S: Fail-Closed fallback to 銘謝惠顧
                        end
                    end
                    S->>DB: 6. INSERT immutable DrawRecord
                end
                S-->>C: 200 OK (results + remainingDraws)
            end
        end
    end
```

---

## 4. Data Model (ERD)

```mermaid
erDiagram
    USERS ||--o{ USER_ACTIVITY_QUOTAS : has
    USERS ||--o{ DRAW_RECORDS : owns
    LOTTERY_ACTIVITIES ||--|{ PRIZES : contains
    LOTTERY_ACTIVITIES ||--o{ USER_ACTIVITY_QUOTAS : tracks
    LOTTERY_ACTIVITIES ||--o{ DRAW_RECORDS : logs
    PRIZES ||--o{ DRAW_RECORDS : awarded_in

    USERS {
        bigint id PK
        varchar username UK
        varchar password_hash
        varchar role
        timestamp created_at
    }
    LOTTERY_ACTIVITIES {
        bigint id PK
        varchar name
        varchar status
        int max_draws_per_user
        timestamp start_time
        timestamp end_time
        bigint version
    }
    PRIZES {
        bigint id PK
        bigint activity_id FK
        varchar name
        int total_stock
        int remaining_stock
        int probability_bps
        bigint version
    }
    USER_ACTIVITY_QUOTAS {
        bigint id PK
        bigint activity_id FK
        bigint user_id FK
        int used_count
    }
    DRAW_RECORDS {
        bigint id PK
        bigint activity_id FK
        bigint user_id FK
        bigint prize_id FK
        varchar prize_name
        boolean is_win
        varchar idempotency_key
        timestamp drawn_at
    }
```

---

## 5. Known Trade-Offs (Production Roadmap)
- **Dynamic Prize Updates (`PUT /admin/activities/{id}/prizes`)**: Currently replaces prize rows cleanly within a transaction while `draw_records.prize_name` retains an immutable snapshot for audit integrity. In high-frequency live campaigns where admins edit active wheels mid-traffic, evolving to soft-deactivation (`active = false`) or in-place updates by `prizeId` avoids momentary fallback of in-flight draws referencing replaced IDs.
