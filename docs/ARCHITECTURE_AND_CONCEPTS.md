# FinTrust Architecture & Core Banking Concepts (Simple Teaching Guide)

This guide explains **all 15 development phases** and every critical backend engineering concept used in **FinTrust** in clear, practical language.

---

## 1. The 15 Development Phases Implemented

1. **Requirements & Architecture**: Modular Spring Boot 3 REST backend + React 18 SPA + MySQL 8 (source of truth) + Redis (balance cache) + Kafka (async notifications).
2. **Database Design (`database/schema.sql`)**: Normalized 8-table schema (`roles`, `users`, `customers`, `accounts`, `transactions`, `transfer_requests`, `audit_logs`, `notifications`) with foreign keys, unique constraints, and `CHECK (balance >= 0)` safety nets.
3. **Spring Boot Setup**: Java 17, Maven (`pom.xml`), profiles (`application.yml`, `application-docker.yml`, `application-test.yml`).
4. **Entity & Repository Layers**: JPA entities with `@Version` optimistic locking and `@Lock(LockModeType.PESSIMISTIC_WRITE)` queries.
5. **Account Management**: Unique `FT...` account numbers, Savings & Current accounts, Redis balance caching with cache eviction on writes.
6. **Transaction Services**: Deposits & withdrawals with unique `FTX-...` reference numbers and balance snapshots (`balance_after`).
7. **Fund Transfer Logic**: 7-step atomic transfer with idempotency and ordered row locking.
8. **Security**: Stateless JWT (`JwtService`, `JwtAuthenticationFilter`), BCrypt password hashing, `@PreAuthorize`, and per-account ownership checks.
9. **REST APIs & Swagger**: Clean DTO records, Jakarta validation, OpenAPI UI at `/swagger-ui.html`, and `@RestControllerAdvice` global exception handling.
10. **API & Unit Testing**: JUnit 5 + Mockito (`TransferServiceTest`, `TransactionServiceTest`).
11. **React Frontend**: Login, Registration, Dashboard, Account Details, Money Transfer (with Idempotency replay button), Deposit/Withdraw, History, PDF Statement Download, Notifications, Profile, and Admin Console.
12. **Integration**: Vite dev proxy + Nginx production reverse proxy (`/api/*`).
13. **Concurrency Testing**: `ConcurrentTransferIntegrationTest` spawns parallel threads doing opposing transfers (`A -> B` and `B -> A`) and duplicate retries simultaneously.
14. **Docker Deployment**: `docker-compose.yml` orchestrates MySQL 8, Redis 7, Apache Kafka, Backend, and Frontend.
15. **GitHub Documentation**: `README.md` + this guide.

---

## 2. Core Concepts Explained Simply

### A. ACID Properties (Why Banks Never Lose Pennies)
Think of a money transfer from Alice to Bob (\$100):
- **A — Atomicity ("All or Nothing")**: Debiting Alice and crediting Bob happen inside one unit. If crediting Bob fails, Alice's debit is automatically undone. Money can never vanish mid-air.
- **C — Consistency ("Rules Always Hold")**: Database rules like `CHECK (balance >= 0)` and double-entry ledger records (`TRANSFER_OUT` + `TRANSFER_IN`) are valid before and after every transaction.
- **I — Isolation ("No Interference")**: Two concurrent transfers reading Alice's balance at the same millisecond cannot both spend the same \$100.
- **D — Durability ("Saved Permanently")**: Once a transfer returns `200 OK`, it is flushed to disk in MySQL and survives server restarts.

---

### B. `@Transactional` and Rollback Mechanisms
In `TransferService.executeTransferAtomically(...)`, we annotate the method with:

```java
@Transactional(rollbackFor = Exception.class)
```

**Why `rollbackFor = Exception.class`?**
- By default, Spring only rolls back on unchecked (`RuntimeException`) exceptions. Specifying `Exception.class` guarantees **any** unexpected failure triggers a full database `ROLLBACK`.
- **Important nuance (`REQUIRES_NEW`)**: When a transfer fails (for example, insufficient funds), we still want a record in `transfer_requests` (`FAILED`) and `audit_logs` (`TRANSFER_FAILED`) so admins can see what happened! If we saved those inside the same transaction, the rollback would erase them too. That is why `TransferLifecycleService` and `AuditService` use `@Transactional(propagation = Propagation.REQUIRES_NEW)`—they commit their status/audit log in a separate mini-transaction while the money debit/credit rolls back cleanly.

---

### C. Race Conditions & Concurrent Transactions
Suppose Alice has **\$100**, and she taps "Withdraw \$80" twice at the exact same time on two phones:
- **Without locking (Lost Update / Double Spend)**:
  - Thread 1 reads balance = \$100.
  - Thread 2 reads balance = \$100.
  - Both see `100 >= 80`, both subtract \$80, and both write `balance = 20`! Alice just got \$160 out of a \$100 account.
- **With FinTrust's Locking**: Thread 1 locks Alice's row first (`SELECT ... FOR UPDATE`). Thread 2 waits until Thread 1 commits (`balance = 20`), then Thread 2 reads the fresh balance (`20`), sees `20 < 80`, and throws `InsufficientBalanceException`.

---

### D. Optimistic vs. Pessimistic Locking (And Deadlock Prevention)
FinTrust uses **both**, each where it fits best:

1. **Optimistic Locking (`@Version` on `Account`)**:
   - Adds a `version` counter column. Every update checks `WHERE id = ? AND version = ?` and increments `version`.
   - Great for low-contention updates (like profile/metadata changes). If two updates collide, Hibernate throws `ObjectOptimisticLockingFailureException`, which `GlobalExceptionHandler` turns into a clean `409 Conflict`.
2. **Pessimistic Locking (`@Lock(LockModeType.PESSIMISTIC_WRITE)`)**:
   - Translates to SQL `SELECT ... FOR UPDATE`.
   - Used in `TransactionService` (deposits/withdrawals) and `TransferService` (transfers) because money movement is high-contention—we want threads to queue briefly rather than fail and retry.
3. **Preventing Deadlocks**:
   - Imagine Thread 1 transfers `Account 1 -> Account 2` (locks 1, waits for 2) while Thread 2 transfers `Account 2 -> Account 1` (locks 2, waits for 1). That causes a **deadlock**!
   - **FinTrust's Solution**: In `TransferService`, we always sort the two IDs (`firstId = Math.min(id1, id2)`, `secondId = Math.max(id1, id2)`) and lock `firstId` before `secondId`. Because every thread acquires locks in the exact same order, circular waits are **impossible**.

---

### E. Idempotency (Preventing Duplicate Transfers)
Suppose your mobile app sends a \$500 transfer, the bank processes it, and your Wi-Fi drops before your phone receives the `"200 OK"` response. Your app retries the request.
- **Without Idempotency**: The bank transfers another \$500 (total \$1,000 sent!).
- **With Idempotency (`Idempotency-Key` header + `transfer_requests` table)**:
  - Every transfer attempt sends a unique `Idempotency-Key` (UUID).
  - FinTrust inserts a `PROCESSING` row with a `UNIQUE` constraint on `idempotency_key`.
  - If the same key arrives again while `COMPLETED`, FinTrust **does not debit again**—it immediately returns the saved receipt with `idempotentReplay: true`.
  - If two identical requests arrive at the exact same microsecond, the database `UNIQUE` constraint rejects the second one cleanly with `409 Conflict`.
