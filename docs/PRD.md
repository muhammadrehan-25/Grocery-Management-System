# Product Requirements

## Purpose

Provide a dependable Windows application for a family grocery shop while satisfying a Java DSA assignment. The owner should enter a transaction once and have stock, cash and account records updated together.

## Operating context

- One shop, one counter and a Windows computer.
- Barcode scanner and receipt printer support required; models remain unconfirmed.
- Products include loose goods sold by weight and items sold by count.
- Walk-in cash customers do not need accounts. Regular customers have saved accounts.
- Core shop work must operate offline. AI and remote messaging need their respective connectivity.
- Light Burgundy theme, professional English labels proposed, SVG icons and no emojis.
- Portable Windows distribution with a bundled runtime; no separate Java installation.
- Prefer free software. AI API access is allowed; recurring usage cost has not been approved.

## Users

The owner manages the shop, accounts, reports and settings. An optional cashier role may process routine sales and receipts with restricted correction permissions. Multi-counter operation is outside the first release.

## Functional requirements

| ID | Requirement | Acceptance condition |
|---|---|---|
| P01 | Product catalogue | Add, find, update and deactivate products; reject duplicate non-empty barcodes |
| P02 | Units and packaging | Support grams/kg, pieces/dozens and product-specific packing conversions without stock drift |
| P03 | Billing | Scan/search, edit cart, discount, hold/resume, finalize and reprint a bill |
| P04 | Payments | Cash, digital, credit and mixed payment; correct change and remaining balance |
| P05 | Customer accounts | Optional contact details, opening balance, ledger, advance and printable statement |
| P06 | Credit collection | Receive payment once; update customer account and payment records together |
| P07 | Suppliers and purchases | Record cash/credit purchases, supplier payments and payable balances |
| P08 | Stock movements | Track opening stock, purchases, sales, returns, damage, expiry and counted adjustments |
| P09 | Returns and corrections | Reference original records; prevent excess returns and retain correction history |
| P10 | Cash and expenses | Separate cash from digital payments; record opening/closing, expenses and owner withdrawals |
| P11 | Reports | Sales, recoveries, credit, purchases, expenses, stock, expiry, balances and estimated profit |
| P12 | Notifications | Central unread/resolved alerts with relevant actions and no duplicate unresolved issue |
| P13 | Monthly reminders | Apply the aging and channel rules in [Reminders](REMINDERS.md) |
| P14 | AI assistance | Invoice drafts, questions, summaries and restock assistance with human review where required |
| P15 | Backup and restore | Rotating consistent backups; verified restore with a pre-restore safety copy |
| P16 | Access and audit | Owner controls, protected credentials and attributable corrections |
| P17 | Queue coursework | Custom Java Inventory Queue and CRUD demonstration as specified in [Queue requirements](QUEUE_REQUIREMENTS.md) |
| P18 | Portability | Run on a compatible clean Windows PC using a copied complete application folder |

## Data and calculation rules

- A completed sale is atomic: header, items, stock movements, payments and ledger postings succeed or roll back together.
- Save historical item descriptions, prices, discounts and sale cost on documents. Changing the catalogue must not rewrite a past bill.
- Store final amounts in integer paisa and stock in integer base units. Use explicit decimal arithmetic for rates and conversions.
- Never use binary floating point for financial calculations. Define rounding before implementation.
- Maintain balances from posted transactions. Any cached balance must reconcile with its ledger.
- Do not allow negative saleable stock in the initial release.
- Finalized financial records are reversed or corrected with references; they are not silently overwritten.
- Walk-in credit requires creation/selection of a saved account.

## Quality requirements

Routine scanning and payment entry must not wait for AI, printing or remote messaging. Save drafts after meaningful edits. Surface database/save failures before showing success. Prevent duplicate finalization and duplicate payments caused by repeated input.

Use keyboard access, visible focus, readable amounts and errors attached to the relevant action. Empty, filtered-zero, loading, failure and success states must be designed.

## Release boundaries

The academic milestone includes a working Java Queue, inventory CRUD, a GUI demonstration, report, GitHub source and video. The shop release requires verified stock, credit, cash, returns, backup and installation flows. Academic readiness does not imply live shop readiness.

Multiple branches, concurrent counters, direct electronic scale integration, payroll, e-commerce and a complete statutory accounting/tax system are outside the initial release. Any tax or invoice compliance requirements need separate confirmation.

## Success conditions

The owner can complete cash and credit sales, receive old debt, enter a purchase, return an item, close cash and restore a backup without duplicate entry. The student can explain FIFO and demonstrate the required operations in Java. Message delivery and AI limitations remain visible rather than being presented as guaranteed capabilities.
