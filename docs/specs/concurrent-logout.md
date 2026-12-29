
    // The overall flow is like this
    // WORKER 1 (task)             MAIN (referee)               WORKER 2 (task)
    // ──────────────────          ────────────────────         ──────────────────
    // submit(task)  ◄───────────  starts both threads  ──────► submit(task)
    //                             ready.await()  [WAIT]
    // ready.countDown() (2→1)                                  ready.countDown() (1→0)
    // start.await()     [WAIT]         │                       start.await()     [WAIT]
    //                             [wakes up!]
    //                             start.countDown() (1→0)
    //      │                           │                            │
    //      ▼                           │                            ▼
    // POST /logout                     │                       POST /logout
    // (EXACT SAME TIME!)                                       (EXACT SAME TIME!)



    @DataJpaTest OUTER transaction (main thread) — stays OPEN until test ends
    │
    ├── transactionTemplate.execute(saveToken)  ◄── joins OUTER transaction!
    │       └── INSERT token into DB (NOT committed yet — only visible to main thread)
    │
    ├── Worker 1 (separate transaction)
    │       └── UPDATE ... WHERE token_hash = ?  ──► can't see uncommitted token ──► returns 0
    ├── Worker 2 (separate transaction)
    │       └── UPDATE ... WHERE token_hash = ?  ──► can't see uncommitted token ──► returns 0
    │
    └── Test ends ──► OUTER transaction ROLLS BACK (token is erased!)

  Where did savedToken go? It was written inside the main thread's uncommitted outer transaction—so only the main
  thread could see it, and then it got rolled back at the end of the test.

  WITH NOT_SUPPORTED (what returns 1 and 0)

    NO outer transaction on main thread
    │
    ├── transactionTemplate.execute(saveToken)  ◄── starts its own short transaction
    │       └── INSERT token into DB
    │       └── COMMITS immediately! (now visible to ALL threads/connections)
    │
    ├── Worker 1 (separate transaction)
    │       └── UPDATE ... WHERE token_hash = ? AND revoked = false ──► returns 1 (commits!)
    ├── Worker 2 (separate transaction)
    │       └── UPDATE ... WHERE token_hash = ? AND revoked = false ──► returns 0


