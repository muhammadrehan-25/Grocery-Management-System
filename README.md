# Grocery Shop Management

A Java Windows desktop application for one grocery shop and one counter. Sales, purchases, stock, customer credit, supplier accounts, payments, returns and cash share one SQLite database. A custom linked-node Queue manages active inventory order.

## Project status

Updated 4 November 2026. Version 0.2.1 includes working Billing, Stock, Purchases, Customers, Suppliers, Accounts, Reports, Notifications and Settings panels. It supports weight/count/pack conversion, batches and expiry, customer/supplier ledgers, partial payments, advances, returns, cash closing, saved bill drafts, statements, receipt printing/export, daily backup, validated restore and optional owner PIN access.

The verification suite includes domain, database, migration, credential and real JavaFX-control workflows. See [Verification results](docs/VERIFICATION.md) for evidence and unverified external dependencies. AI requires a compatible provider and key. Monthly reminder preparation works locally; automatic WhatsApp/SMS delivery requires a provider/gateway that the owner does not currently have. Separate cashier permissions are not implemented.

## Open the application

The current portable build is in `dist/0.2.1/GroceryShop`. Open `GroceryShop.exe` from that folder. The original `target/portable/GroceryShop` is an obsolete stock-only preview. Copy the complete current folder when moving the program; the Java runtime is included. No clean second-PC validation has been performed yet.

Normal launches create/store data in `%LOCALAPPDATA%\GroceryShop\shop.db`. The development property `shop.dataDir` or application argument `--data-dir=...` overrides that directory. Schema migrations preserve earlier product records. Automated tests use isolated temporary databases. Copying the application does not transfer existing shop records; use Backup and Restore.

## Development

Requires a compatible JDK (21 or newer); development has been verified with Temurin 25.0.2 on Windows 11 x64. Maven 3.9.11 is bootstrapped into `.tools` and dependencies into `.m2`; first use needs network access. These are development requirements, not target-PC requirements.

```powershell
./mvnw.ps1 test
./mvnw.ps1 test '-Dshop.uiTests=true'
./run.ps1
./package.ps1 -VerifyUI
```

`package.ps1` runs the tests and creates the portable application image. An existing build is preserved; choose a different output name for another build, for example `./package.ps1 -OutputName GroceryShopPreview2`.

Sale/purchase drafts, including payment fields and selected account, are saved in SQLite. Product-form drafts are retained only for the running session. Notifications persist read/resolved state. Validate actual receipt/scanner hardware and reconcile opening stock/accounts before live use. The generated package contains no real shop database, API key or customer data.

The working title is temporary. The shop name will be configured during setup.

## Documentation

| Document | Purpose |
|---|---|
| [Product requirements](docs/PRD.md) | Scope, requirements and acceptance conditions |
| [Shop workflows](docs/WORKFLOWS.md) | Billing, credit, purchases, returns and closing |
| [Architecture](docs/ARCHITECTURE.md) | Java application structure and integration boundaries |
| [Data model](docs/DATA_MODEL.md) | Records, ledgers, units and consistency rules |
| [UI and UX](docs/UI_UX.md) | Screen structure, navigation and interactions |
| [Design system](docs/DESIGN_SYSTEM.md) | Burgundy light theme and reusable components |
| [Interface language](docs/CONTENT_GUIDE.md) | Headings, buttons, messages and terminology |
| [Reminders and notifications](docs/REMINDERS.md) | Monthly collection rules and delivery handling |
| [AI integration](docs/AI_INTEGRATION.md) | API use, review, privacy and failure behavior |
| [Queue requirements](docs/QUEUE_REQUIREMENTS.md) | Coursework implementation and demonstration |
| [Deployment and operations](docs/DEPLOYMENT.md) | Portable distribution, hardware and backups |
| [Verification plan](docs/TEST_PLAN.md) | Critical scenarios and release gates |
| [Roadmap and status](docs/ROADMAP.md) | Milestones and remaining work |
| [Decisions](docs/DECISIONS.md) | Confirmed choices, proposals and open questions |
| [Change log](docs/CHANGELOG.md) | Changes to the agreed plan |
| [Asset inventory](docs/ASSETS.md) | SVG sources and usage |
| [Shop guide](docs/USER_GUIDE.md) | Daily use, setup, backup and external-service configuration |
| [Verification results](docs/VERIFICATION.md) | Executed checks and limitations |

## Working rules

Requirements belong in the PRD; other documents reference them rather than redefining them. Record a changed decision before implementing it. Keep roadmap status tied to evidence. Do not describe planned features as working features.

Do not place API keys, real customer information, database files, backup files or private invoices in source control. Use synthetic records for screenshots and academic demonstrations.

The user authorized initial implementation on 4 November 2026. External messaging and scheduled jobs have not been configured. Later work follows the roadmap and its release gates.

## Develop By
Muhammad Rehan

