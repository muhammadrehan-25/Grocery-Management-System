# Application Architecture

## Direction

Use a Java modular monolith with one SQLite database. Version 0.2.1 implements transactional shop services, connected JavaFX panels and a companion preparation/backup worker. The AI HTTP adapter runs on a separate executor so an external wait does not block billing. Automatic WhatsApp/SMS delivery remains unconfigured/unimplemented until a provider is selected.

| Area | Planned technology |
|---|---|
| Language | Java; supported JDK version to be pinned after compatibility review |
| Presentation | JavaFX, FXML and shared CSS tokens |
| Persistence | SQLite through JDBC |
| Build | Maven with pinned dependency versions |
| Distribution | Windows application image with bundled runtime; installer optional |
| Automation | Companion Java worker triggered by Windows Task Scheduler |
| AI | Replaceable HTTP provider adapter |

Initial pins: compiler release 21, JavaFX 21.0.8, SQLite JDBC 3.50.3.0, Maven 3.9.11, SLF4J 2.0.17 and JUnit 5.11.4. Built and tested with Temurin 25.0.2 on Windows 11 x64. Version updates require compatibility and dependency review.

The controller dispatches storage work to a single background executor. InventoryService refreshes its custom Queue from inventory_order; reactivated items join the rear. Dequeue removes the front active entry and deactivates its catalogue record without deleting business history. The teacher acceptance decision remains open. SQLite schema version is 4; version-one migration is tested.

## Boundaries

```mermaid
flowchart TD
    UI[JavaFX presentation] --> APP[Application services]
    APP --> DOMAIN[Business rules and Inventory Queue]
    APP --> STORE[Repository interfaces]
    STORE --> JDBC[JDBC adapters]
    JDBC --> DB[(SQLite)]
    APP --> OUT[Persistent outbox]
    TIMER[Windows scheduler] --> WORKER[Companion worker]
    WORKER --> APP
    WORKER --> OUT
    OUT --> CHANNEL[Messaging adapters]
    APP --> PRINT[Receipt adapter]
    APP --> AI[AI provider adapter]
```

Presentation owns view state and input handling. Controllers call application services; they do not run financial SQL or contact AI providers directly. Services define transaction boundaries. Domain rules remain independent of JavaFX and external APIs. Infrastructure implements persistence, printing, credentials, AI, messaging and backups.

Proposed modules/packages: `presentation`, `application`, `domain`, `infrastructure`, `worker` and `academic`. Shared rules belong in the domain/application layers, not copied into the worker.

## Transactions and side effects

A sale/payment/purchase operation writes its full financial and stock effect atomically. Commit before printing or contacting a remote service. Assign stable operation IDs so a repeated request cannot post twice.

Store outgoing work in the database when it must survive a crash. A worker claims jobs with a lease and records attempts. External delivery is not exactly-once: use provider idempotency where available and retain an uncertain state when the result cannot be established.

Keep SQLite write transactions short, set a deliberate busy timeout and enable foreign-key enforcement on every connection. Evaluate WAL mode with the chosen JDBC version and backup approach. UI and worker must coordinate through database locks/leases and must never assume they are the only process.

Database calls and network work run off the JavaFX application thread; only view updates return to that thread. Pending AI/printing must not freeze the counter.

## Data authority

SQLite is the durable business record. Inventory Queue is a real custom data structure with defined operations, not a label for SQL results. The teacher's expected relationship between Queue inventory storage and durable persistence must be resolved before implementing that boundary; see [Queue requirements](QUEUE_REQUIREMENTS.md).

## Growth

For multiple counters, introduce a central application API and server database. Do not share the live SQLite file over a network folder. Repository boundaries reduce coupling, but migration still requires schema, concurrency, deployment and verification work.

## Security

Use prepared statements and validated commands. Store password hashes using an appropriate password-hashing implementation selected during dependency review. Keep API credentials out of code, databases exported for class, screenshots and logs. Use OS-protected credential storage where practical. Log transaction references rather than full customer payloads.

## References

- [JavaFX documentation](https://openjfx.io/openjfx-docs/)
- [SQLite application guidance](https://www.sqlite.org/whentouse.html)
- [SQLite JDBC project](https://github.com/xerial/sqlite-jdbc)
- [Java packaging overview](https://docs.oracle.com/en/java/javase/26/jpackage/packaging-overview.html)

Dependency versions, licences and packaging compatibility will be checked at implementation time.
