# Roadmap and Status

Updated: 4 November 2026.

## Current position

Version 0.2.1 connects Billing, Stock, Purchases, Customers, Suppliers, Accounts, Reports, Notifications and Settings to the shared SQLite store. Cash/credit transactions, payments/advances, returns, batch expiry, packs, cash sessions, backup/restore and durable FIFO inventory order are implemented. The optional owner PIN and Windows-protected API credential storage are available.

The suite has 34 automated checks including an extensive real JavaFX-control workflow. Rendered panel screenshots and a minimum-width Billing capture are available under target/ui-check. External service delivery, actual printer/scanner hardware, a clean second PC and owner trial remain unverified. See [Verification results](VERIFICATION.md).

## Milestones

| Milestone | Scope | Completion evidence | Status |
|---|---|---|---|
| M0 Planning | Requirements, architecture, design and tracking | Linked documentation and recorded open decisions | Prepared |
| M1 Decisions | Queue interpretation, hardware, runtime and reminder mode | Updated decisions with owner/teacher input as applicable | Not started |
| M2 Foundations | Build, migrations, application shell and custom Queue | Compilation, migration, FIFO persistence and UI checks | Verified locally |
| M3 Inventory | Products, units, opening stock and purchases | Weight/count, packs, purchase cost, batch/expiry and movements | Verified locally |
| M4 Billing | Cart, cash/credit, printing and drafts | Real controls post bills; duplicate/rollback checks pass; physical printer pending | Implemented; hardware pending |
| M5 Accounts | Customer/supplier ledgers, allocations and returns | Credit, advances, payments and return balances tested | Verified locally; arbitrary payment reversal outside current scope |
| M6 Shop control | Cash, expenses, reports and notifications | Closing, expenses, reports, read/resolved lifecycle and aging tested | Verified locally |
| M7 Reliability | Backup/restore, access and packaging | Restore validation, safety backup, owner hash, protected credentials and bundled image | Implemented; clean-PC and owner trial pending |
| M8 Reminders | Monthly aging, outbox and selected channels | Preparation, revalidation/cancellation and assisted WhatsApp ready | Automatic delivery blocked by absent provider/gateway |
| M9 AI | Invoice drafts, questions, summaries and restock | Configurable API adapter, protected key, reviewed import and background isolation | Live verification blocked by absent provider/key |
| M10 Shop trial | Opening reconciliation and owner walkthrough | Trial findings resolved and handover approved | Not started |

The academic milestone can be prepared from a verified subset of M2-M4 plus the required Queue evidence; it does not wait for all advanced shop integrations. Do not force incomplete account/stock code into live use to meet the academic deadline.

## Academic deadline

Assignment due: 11 November 2026. A detailed delivery calendar remains to be agreed after implementation is authorized and the Queue boundary is resolved. No date commitment for the complete shop release has been made.

- [ ] Inventory Queue CRUD and FIFO trace
- [ ] Runnable GUI demonstration
- [ ] Word report with code, outputs, explanations and conclusions
- [ ] GitHub project without secrets or real customer data
- [ ] Full explanation video on Drive
- [ ] Report contains working repository/video links
- [ ] Classroom submission

## Next actions

1. Run the packaged application on the owner's computer and selected scanner/printer.
2. Reconcile opening products/costs, customer debt dates and supplier balances.
3. Select provider/gateway and costs before automatic WhatsApp/SMS delivery; configure/test AI separately.
4. Confirm teacher acceptance of the implemented Queue persistence boundary.
5. Complete the academic report/video and owner walkthrough.

## Current verification evidence

`./mvnw.ps1 test '-Dshop.uiTests=true'`: domain, persistence, workflow, credential, migration and real-control coverage. The release package runs the same suite with `-VerifyUI`; actual latest counts are in target/surefire-reports. See VERIFICATION.md for the 34-check breakdown.

`./package.ps1 -VerifyUI`: creates the current Windows x64 image in dist/0.2.1/GroceryShop. Earlier target/portable and dist/0.2.0 folders are historical builds. A bundled-runtime smoke test uses an isolated data directory and does not touch real shop records. This does not constitute a clean second-PC check.

## Tracking rules

Use Not started, In progress, Ready for verification, Verified and Blocked. A blocked item names the concrete missing decision or dependency. Each completed milestone links to its verification evidence. Do not mark later milestones complete because a placeholder screen exists.

## Risks

| Risk | Planned response |
|---|---|
| Academic deadline versus full shop scope | Separate submission and live-release gates |
| Strict Queue requirement differs from persistence plan | Resolve before implementing the inventory boundary |
| Fully automatic WhatsApp conflicts with free-only preference | Keep mode/cost decision explicit; do not promise free delivery |
| Unknown printer/scanner behavior | Test actual hardware early |
| Unreconciled opening balances/costs | Validate opening data before live operation |
| PC/gateway off at scheduled time | Catch-up jobs and visible pending status |
| AI quota or incorrect extraction | Optional use, limits and mandatory draft review |
