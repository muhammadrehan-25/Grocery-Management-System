# Verification Plan

## Purpose

Verify business correctness and usable counter workflows before live shop use. Version 0.2.1 has a 34-check suite covering domain, persistence, workflows, boundaries and real JavaFX controls. See [Verification results](VERIFICATION.md) for the current evidence and external checks that remain pending.

## Critical scenarios

| ID | Scenario | Expected result |
|---|---|---|
| V01 | Sell 250 g from 2 kg | 1,750 g remains and price rounds as specified |
| V02 | Sell pieces and dozens | Conversion is exact; fractional pieces rejected |
| V03 | Cash tender exceeds total | Correct change; only retained cash affects drawer |
| V04 | Walk-in sale | No customer account required; no unnamed credit |
| V05 | Partial-payment sale | Paid amount and credit post once with correct balance |
| V06 | Old debt recovery and excess payment | Oldest debt allocation and advance handled correctly |
| V07 | Credit purchase and supplier payment | Stock, cost and payable reconcile |
| V08 | Return after an earlier return | Cannot exceed original remaining quantity |
| V09 | Damaged return | No increase to saleable stock |
| V10 | Double click/retry finalization | One bill, one payment and one stock effect |
| V11 | Printer failure | Saved bill stays valid; reprint has no new stock effect |
| V12 | Mid-save failure | No partial financial or inventory posting |
| V13 | Restart after editing/holding | Draft recovery; no posted sale inferred from a draft |
| V14 | Low/zero stock transitions | One active stock issue; proper escalation/resolution |
| V15 | 20 Nov debt on 1 Dec and 1 Jan | First run excludes; second includes unpaid eligible balance |
| V16 | Partial recovery before reminder dispatch | Latest eligible amount used; paid debt not reminded |
| V17 | Monthly job runs twice or catches up | One reminder identity per customer/period/type |
| V18 | Provider accepts but response is lost | Uncertain state; no blind duplicate/fallback |
| V19 | Unknown channel/no number/no permission | Review or skip; no unauthorized automatic sending |
| V20 | AI returns wrong unit/amount or times out | Draft remains reviewable; no stock/account mutation |
| V21 | Cash closing | Cash/digital separation and recorded variance correct |
| V22 | Restore backup on another compatible PC | Records/totals restored; no separate Java install |
| V23 | Inventory Queue edge cases | FIFO, empty, update order and front/rear behavior correct |
| V24 | Price change after a past sale | Historical bill, cost and totals unchanged |
| V25 | UI and worker write concurrently | Controlled retry/locking; no duplicate or corrupt record |

## Test layers

Use focused automated tests for arithmetic, units, allocations, aging, Queue operations and transactional invariants. Use temporary SQLite databases for integration tests. Use manual hardware and UI checks for scanning, receipt layout, keyboard flow and real display scaling. Avoid tests that only restate implementation without validating business outcomes.

External delivery is tested with a dry run and a consenting test number before bulk operation. Never use real debtors as test recipients. Provider delivery receipts and assisted-mode confirmations are tested separately.

## UI review

Check every implemented screen against [UI and UX](UI_UX.md), [Design system](DESIGN_SYSTEM.md) and [Interface language](CONTENT_GUIDE.md). Review populated, empty, filtered-zero, loading and failed states. Verify readable Burgundy contrast, SVG icons, no emojis, no decorative subtitles, focus visibility and no clipped controls at supported scaling.

## Release gates

Academic gate: verified custom Queue CRUD, synthetic outputs, explanations, report and video. Shop gate: verified opening data, money/stock/credit invariants, restore, hardware, corrections and owner trial. Messaging gate: selected provider/mode, verified contacts/preferences, controlled test and delivery recovery. AI gate: credential handling, quota limits and safe manual fallback.

Record results, build/version, environment and remaining failures in the roadmap when implementation begins. Do not mark a feature verified based solely on code being present.
