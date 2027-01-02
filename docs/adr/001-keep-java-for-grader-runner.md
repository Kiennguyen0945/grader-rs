# ADR 001: Keep Java for `grader-runner` (Do Not Rewrite in Rust/Go for Startup Speed)

- **Status:** Accepted
- **Date:** 2027-01-02
- **Applies to:** `grader-runner`, `grader-worker/src/main/java/com/example/grader_worker/config/KubernetesJobService.java`

## Decision

Keep `grader-runner` in Java. **Do not** propose or start a rewrite to Rust, Go, or another native binary for container startup performance.

## Why (Measured Experiment)

Local Docker benchmark on `grader-runner:dev`:

| Measurement | Wall Time | Command |
| :--- | ---: | :--- |
| Baseline container (no JVM) | **534 ms** | `time docker run --rm grader-runner:dev /bin/true` |
| Container + JVM + `JarLauncher` reaching `Main.main(Main.java:15)` | **697 ms** | `time docker run --rm -v /path/to/sample-request.json:/input/request.json:ro grader-runner:dev` |
| **Pure JVM startup overhead** | **~163 ms** | `697 ms - 534 ms` |

Notes on the second run:
- `/path/to/sample-request.json` did not exist, so Docker mounted an empty directory and `Files.readString(...)` threw `IOException: Is a directory` at `Main.java:15`.
- That accidentally gave a clean measurement of JVM + Spring Boot `JarLauncher` boot up to the start of `Main.main`.
- Even adding ~50–100 ms for Jackson parsing a real JSON file, rewriting `grader-runner` in Rust or Go would save at most **~200–250 ms**—not worth the rewrite and maintenance cost.
- `grader-runner` only uses Jackson (no Spring Boot web/DI runtime), so it avoids typical Spring Boot cold-start overhead.

## Where the Real Latency Bottleneck Is

The bottleneck is **container + Kubernetes Pod lifecycle**, not Java:

1. **Immediate quick win (`KubernetesJobService.java`):**
   - `finally { cleanUpConfigMapAndJob(...); }` currently blocks on `waitUntilCondition(Objects::isNull, 5, TimeUnit.SECONDS)` before returning the grading result.
   - It also runs a blocking pre-cleanup before creating the Job.
   - Making post-cleanup asynchronous (or relying on `ttlSecondsAfterFinished` + fire-and-forget delete) removes K8s deletion latency from user-facing grading time.
2. **Biggest speed win (Warm Pool of single-use K8s Pods):**
   - Bare container creation alone takes **534 ms** locally, and K8s adds Job controller + scheduling + ConfigMap mounting + Kubelet setup on top.
   - Pre-warming idle **single-use** Pods (claim 1 Pod for 1 submission, then destroy and replenish—never reuse a Pod for a second untrusted submission) eliminates the largest chunk of end-to-end latency.

## When to Revisit

Only reconsider `grader-runner`'s runtime if, **after** fixing blocking cleanup and measuring K8s phase timestamps, JVM startup inside the Pod is proven to be a dominant share of P95 grading latency (and even then, try unpacking the JAR + `-XX:TieredStopAtLevel=1` before any language rewrite).
