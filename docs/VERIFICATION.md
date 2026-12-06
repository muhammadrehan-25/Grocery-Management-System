# Verification Results

Date: 4 November 2026. Application: 0.2.1. Environment: Windows 11 x64, Temurin 25.0.2, JavaFX 21.0.8, SQLite JDBC 3.50.3.0.

## Executed suite

Run `./mvnw.ps1 test '-Dshop.uiTests=true'` to include the native JavaFX workflow. The final release build used `./package.ps1 -VerifyUI`: 34 tests passed with zero failures/errors/skips, including one extensive native-control workflow. Consult target/surefire-reports for the raw results.

The final packaged GroceryShop.exe also ran its isolated --monthly-job smoke check with JAVA_HOME unset and PATH limited to Windows System32. It exited with code 0 and created the SQLite database and consistent backup in target/packaged-smoke. No real shop data or provider was used. The full portable ZIP is dist/GroceryShop-0.2.1-Windows.zip; its checksum is stored alongside it.

| Suite | Tests | Coverage |
|---|---|---|
| InventoryQueueTest | 3 | FIFO, empty reuse, ordered updates, immutable snapshots |
| QuantityTest | 3 | Exact grams/pieces, money precision and invalid inputs |
| InventoryPersistenceTest | 7 | Reopen, duplicate rollback, optional barcode, protected edits, stock reconciliation, deactivation and foreign keys |
| ShopWorkflowTest | 9 | Cash/credit bills, recoveries, advances, supplier accounts, purchases, duplicate finalization, discounted returns, closing, aging, backup/restore and notification lifecycle |
| ExtendedRulesTest | 7 | Batch expiry/returns, purchase cost, packs, durable FIFO order, cancelled reminders, invalid restore rejection, JSON and background backup |
| BoundaryTest | 4 | Windows credential encryption, owner PIN hashing, provider guards and version-one database migration |
| UiWorkflowTest | 1 | Real JavaFX controls across product/customer/supplier creation, sale, purchase, return, account payment, expense, reports, reminders and configuration screens |

The UI test uses temporary databases and synthetic records. It captures rendered scenes in `target/ui-check`. Physical printing, external messaging, file chooser interactions and invoice-provider responses are excluded. The native UI test suppresses automatic printing to avoid sending synthetic receipts to an actual printer.

## UI inspection

Rendered Stock, Billing, customer ledger, Accounts, Reports, Settings, assistant, receipt, batches and reminder screens were inspected during implementation. Billing has a separately scrollable payment area with its primary action pinned below. A minimum-width screenshot is captured after window resize completes. Keyboard focus, labelled fields, SVG icons and named confirmations are present; this is not a certified accessibility audit.

## External verification still required

- Actual scanner input and the selected printer/paper layout.
- A clean second Windows computer without Java installed.
- A selected AI provider/model/key and live image-response compatibility.
- An official WhatsApp/SMS provider, pricing and delivery/retry integration. Only local preparation and assisted WhatsApp opening are implemented.
- Registration/execution of a real Windows scheduled task on the owner's computer; tests do not change Task Scheduler.
- Owner walkthrough with reconciled real opening quantities, costs and account balances.

The app supports one owner workstation. Separate cashier permissions, arbitrary payment reversal and a complete statutory accounting/tax subsystem are not implemented. Posted documents are preserved; returns and stock adjustments are the available correction workflows.
