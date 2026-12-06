# Project Decisions

## Confirmed requirements

| ID | Decision | Basis |
|---|---|---|
| D01 | Build for one grocery shop and one counter | User's shop context |
| D02 | Use Java for the project | DSA taught in Java; revised language direction |
| D03 | Support loose weight and counted goods | Kg/grams and eggs/pieces explicitly requested |
| D04 | Walk-ins need no saved account; regular customers do | User's customer workflow |
| D05 | Proper customer and supplier balances, stock and shop records | Agreed product scope |
| D06 | Barcode and receipt-printer support | User requirement; devices not confirmed |
| D07 | Burgundy light theme | User selected option B |
| D08 | Portable application without separate Java installation | User's distribution requirement |
| D09 | AI API keys allowed | User clarification; paid usage not approved |
| D10 | Monthly reminders on the first for eligible old debt | User accepted the one-calendar-month aging explanation |
| D11 | Professional headings/buttons, no generic promotional subtitles | User's visual/content preference |
| D12 | SVG icons; no emojis | Explicit user instruction |
| D13 | Documentation before application coding | Current authorized scope |
| D14 | Begin the first application milestone | User authorized coding on 4 November 2026 |

## Proposed technical choices

| ID | Proposal | Reason and trade-off |
|---|---|---|
| T01 | JavaFX/FXML/CSS | Flexible desktop UI; Windows appearance is custom rather than native WinUI |
| T02 | SQLite/JDBC | Simple offline single-counter storage; multi-counter needs a different deployment architecture |
| T03 | Maven and bundled runtime | Repeatable dependencies and no Java setup on target PCs; larger app folder |
| T04 | Modular monolith plus worker | Separates concerns without a separate server for core shop work |
| T05 | Weighted-average cost | Practical cost reporting; final valuation rules still need review |
| T06 | Oldest-debt-first payment allocation | Predictable aging and collection; explicit allocations may override |
| T07 | 10:00 Asia/Karachi reminder time | Daytime default; user has not selected a time |
| T08 | English interface labels | Professional label set prepared; owner's language preference unconfirmed |
| T09 | Per-user application-data location | Survives upgrades; full self-contained data mode is a separate decision |

## Open decisions

| ID | Question | Needed before |
|---|---|---|
| O01 | How strictly must Queue own inventory storage, and is database persistence permitted? | Inventory/persistence implementation |
| O02 | Windows version/architecture, RAM, display and available disk space? | Runtime/package selection |
| O03 | Scanner and printer available or to be purchased; exact models/paper width? | Hardware integration |
| O04 | Official automated WhatsApp with possible fees, or assisted sending initially? | Messaging integration |
| O05 | Which Android/SIM gateway device and carrier package, if SMS is required? | SMS integration |
| O06 | AI provider/key, free quota and permitted budget? | AI integration |
| O07 | Shop name, receipt details and interface/reminder language? | Final copy and receipt design |
| O08 | Opening stock costs, debt age dates and customer contact permissions? | Opening data and reminders |
| O09 | Portable program with separate data or an explicit self-contained data mode? | Packaging |
| O10 | Cash-session cutoff, discount permissions, tax requirements and owner/cashier access? | Billing/accounts release |

Open decisions are not blanket blockers for independent work. Ask only when the next authorized step depends on the answer. Never invent confirmation or present a proposal as a user-approved fact.

## Implementation choices recorded on 4 November 2026

JavaFX/FXML/CSS, SQLite/JDBC and Maven are now used in the first foundation. The compiler target is Java 21; the development JDK is Temurin 25.0.2. The generated Windows x64 image includes its runtime. Data defaults to a separate per-user folder. These choices do not close O01 or establish hardware/provider approval.

Initial product scope supports pieces and kilograms with gram precision. Dozen/carton conversions, batches, purchases, payments and role-based access remain future work. Product drafts currently survive navigation within a session, not application restart. Current stock alerts are derived live and do not yet store unread/history state.
