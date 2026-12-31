
1. You open PR #42 (or push new commits to your feature branch)
    └─ GitHub fires:  event_name = 'pull_request'
                      ref        = 'refs/pull/42/merge'
    └─ Your `if:` is: FALSE  → build only, NO login, NO push to GHCR

2. You click "Merge pull request" on GitHub
    └─ GitHub adds the commit(s) to `main` and fires:
                      event_name = 'push'
                      ref        = 'refs/heads/main'
    └─ Your `if:` is: TRUE   → logs in to GHCR, builds & pushes image




                    │ builder stage (the kitchen)                     │ prod stage (the takeout box)
  ──────────────────┼─────────────────────────────────────────────────┼────────────────────────────────────────────
   Base image       │ Full jdk (eclipse-temurin:21-jdk)               │ Lightweight jre (eclipse-temurin:21-jre)
   Contains         │ Maven, compiler, pom.xml, all .java source      │ Only the Java runtime + your single
                    │ files, downloaded dependencies                  │ compiled .jar file
   Job              │ Compile & package the app into app.jar          │ Actually run the app (java -jar app.jar)
   Shipped to GHCR? │ No — thrown away after prod copies the .jar     │ Yes — this is the final image pushed to
                    │                                                 │ ghcr.io



  Trace what happens when you open a PR that only edits frontend/:

    frontend-test        → success ✅
    frontend-build       → success ✅
    grader-backend-test  → skipped ⏭
    grader-backend-build → skipped ⏭
    grader-worker-test   → skipped ⏭
    grader-worker-build  → skipped ⏭
    grader-runner-test   → skipped ⏭
    grader-runner-build  → skipped ⏭

  Without if: always() on ci-gate:

  Because 6 of its needs: jobs were skipped, GitHub Actions says "not all my dependencies succeeded" → so ci-gate
  gets skipped too ⏭.
  Now branch protection checks your required check (CI Gate) and sees skipped — so the PR gets stuck!

  With if: always() on ci-gate:

  1. ci-gate runs anyway (it does NOT get skipped).
  2. Inside its bash loop, it reads each job's status:
      • frontend-test: success → OK
      • frontend-build: success → OK
      • grader-backend-test: skipped → OK (not failure or cancelled!)
      • (same for the other 5 skipped jobs) → OK
  3. The script exits 0, so CI Gate finishes as success ✅.
  4. Branch protection only checks CI Gate — it sees a real green check ✅ and lets you merge.

  And if frontend-test had failure ❌ instead:

  • ci-gate still runs (thanks to if: always()), sees FRONTEND_TEST: failure, exits 1, so CI Gate finishes as
  failure ❌ — and blocks the merge.
