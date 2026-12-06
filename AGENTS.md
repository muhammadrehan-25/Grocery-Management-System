# Project Instructions

Use Java, JavaFX/FXML/CSS and SQLite/JDBC for this Windows single-counter shop application. Read README.md and docs/ROADMAP.md before changing scope. Preserve existing shop data and use forward schema migrations.

Keep database work and network work off the JavaFX thread. Stock, financial postings and applied payments belong in one transaction. Use integer base quantities and paisa with explicit BigDecimal rounding. Preserve historical prices and document references. Do not hard-delete posted financial records or treat printing/delivery failures as failed sales.

Active inventory uses the custom linked-node Queue and persisted FIFO order. Dequeue deactivates the front record; it must retain stock and history. Arbitrary deactivation is a separate operation. Reactivation joins the rear.

Use the Burgundy light tokens, SVG icons, visible input labels, clear keyboard focus and professional action labels. No emojis, decorative slogans, generic promotional subtitles or invented dashboard data. Keep billing usable while external assistance waits.

Do not claim an external message was sent/delivered without evidence. The owner has no WhatsApp/SMS gateway or AI provider yet. Local reminder preparation and assisted WhatsApp opening are distinct from automatic delivery. API keys use protected local storage, never source control or ordinary database backups.

After a business change, run `./mvnw.ps1 test`. For presentation/workflow changes run `./mvnw.ps1 test '-Dshop.uiTests=true'` in a desktop environment and inspect target/ui-check. Use synthetic data and temporary databases. Never send test reminders to real customers or submit synthetic jobs to a physical printer.

The current release is dist/0.2.1/GroceryShop; target/portable/GroceryShop is obsolete. Package with `./package.ps1 -VerifyUI`, preserving prior generated releases. Copy the entire runtime/app folder for portability. Do not include real databases or credentials in release archives. Update the roadmap, guide and verification record when behavior changes.
