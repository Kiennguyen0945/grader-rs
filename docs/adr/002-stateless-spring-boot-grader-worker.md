# ADR 002: Keep `grader-worker` as a Stateless Spring Boot Service (No Database Access)

- **Status:** Accepted (Implemented)
- **Date:** 2027-01-02
- **Applies to:** `grader-worker`, `src/main/java/com/example/demo/submission/SubmissionService.java`, `src/main/java/com/example/demo/rabbitmq/GradingResultConsumer.java`, `.github/workflows/ci.yaml`

## Decision

Keep `grader-worker` as a separate **Spring Boot** service, and make it **completely stateless** with zero database/JPA access.

| Service | Stack | State | Responsibility |
| :--- | :--- | :--- | :--- |
| `grader-backend` | Spring Boot | Owns PostgreSQL | REST API, auth, WebSockets, builds `requestJson`, persists results transactionally |
| `grader-worker` | Spring Boot (no JPA/DB) | **Stateless** | Long-running RabbitMQ consumer + Kubernetes Job orchestrator |
| `grader-runner` | Pure Java | **Stateless** | Ephemeral sandbox pod that compiles/runs student code, prints JSON, and exits |

## Context & Problem

Previously, `grader-worker` connected directly to PostgreSQL via Spring Data JPA and duplicated the backend's `@Entity` and `Repository` classes (`Assignment`, `Test`, `Submission`, `GradingRun`, `SubmissionTest`). Every schema or enum change (e.g., adding Custom Checker, AST rules, or weighted subtasks) required mirroring entities across two services.

Two questions came up before refactoring:
1. Should `grader-worker` be rewritten in pure Java (like `grader-runner`)?
2. Should `grader-worker` be removed and merged into `grader-backend`?

## Why

### 1. Keep Spring Boot in `grader-worker` (unlike `grader-runner`)
- Unlike `grader-runner` (which starts and exits on every submission), `grader-worker` is a **long-running service**. Its startup time happens once at boot, not per submission.
- Spring Boot provides `@RabbitListener`, listener concurrency/prefetch (`concurrency=8`, `prefetch=8`), retry with backoff, DLQ routing (`default-requeue-rejected=false`), and externalized config out of the box.

### 2. Keep `grader-worker` separate from `grader-backend`
- **Security / blast radius:** Only `grader-worker` needs Kubernetes API credentials to manage ConfigMaps, Jobs, and the `deny-all-grader-traffic` NetworkPolicy in the `grader` namespace. The public-facing API never touches the K8s cluster directly.
- **Load & thread isolation:** `KubernetesJobService.createJob(...)` blocks while waiting for each Job to finish. Bursts of submissions buffer in RabbitMQ instead of starving backend threads.
- **Independent deployment & scaling:** Workers can scale horizontally or run in a separate cluster with only RabbitMQ + K8s access.

### 3. Pass-through JSON over RabbitMQ (Single Source of Truth)
- `grader-backend` builds and serializes `GradingJobRequest` into `requestJson` at submission time, publishing `(submissionId, gradingRunId, requestJson)` to `submission.queue`.
- `grader-worker` forwards `requestJson` directly to the K8s Job ConfigMap and returns the runner's raw stdout `resultJson` (or a status-only error) to `submission.result.queue`.
- Neither service duplicates the other's DTOs or entities; future grading features only change `grader-backend` and `grader-runner`.
- `grader-backend`'s `GradingResultConsumer` persists `Submission`, `GradingRun`, and `SubmissionTest` atomically inside a single `@Transactional` method, with idempotency checks (`COMPLETED`/`FAILED` runs are skipped) and the existing `uk_submission_test_run` unique constraint on `(test_id, grading_run_id)`.

## Consequences

- **Positive:**
  - Single source of truth for the database schema, migrations, and grading DTOs.
  - `grader-worker` dropped `spring-boot-starter-data-jpa`, the PostgreSQL driver, all duplicated entities/repositories, and datasource credentials.
  - `grader-worker` CI no longer needs a Postgres service container, Flyway migrations, or a trigger on `src/main/resources/db/migration/**`.
  - Job payloads snapshot the assignment's tests at submission time.
- **Trade-offs / Notes:**
  - Regrading must build a fresh `requestJson` with current tests rather than re-sending an old queue message.
  - ConfigMaps remain capped at ~1 MiB regardless of this refactor; very large test cases would require object storage or an init container.
  - `GradingResultConsumer` currently broadcasts WebSocket status inside the `@Transactional` method; if a post-commit race ever appears, move the DB writes into a `@Transactional` helper and send the WebSocket event after it returns.
