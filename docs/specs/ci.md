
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


