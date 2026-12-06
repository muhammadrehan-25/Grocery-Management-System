# Interface Language

## Voice

Use direct, professional and familiar words. Headings name the task or record. Buttons state the action. Avoid slogans, promotional subtitles, exaggerated claims and filler introductions. Do not place development details, model names or architecture terminology in ordinary shop screens.

Use the configured shop name. Do not invent a brand. No emojis; use the SVG policy in [Design system](DESIGN_SYSTEM.md).

## Approved headings and actions

| Context | Heading | Main action | Supporting action |
|---|---|---|---|
| Sale | Billing | Save & Print Bill | Hold Bill |
| Product list | Stock | Add Product | View Movements |
| Product form | Add Product / Edit Product | Save Product | Discard Changes |
| Purchase | Record Purchase | Save Purchase | Add Item |
| Customer | Customer Account | Receive Payment | Print Statement |
| Supplier | Supplier Account | Record Payment | View Purchases |
| Return | Sale Return / Purchase Return | Record Return | Find Bill |
| Expense | Record Expense | Save Expense | Discard Changes |
| Closing | Cash Closing | Close Session | Review Transactions |
| Backup | Backup & Restore | Create Backup | Restore Backup |
| Alerts | Notifications | Context-specific action | Mark as Read |
| Reminder review | Payment Reminders | Review Reminders | View History |

Use sentence case consistently. Avoid generic OK, Submit, Proceed, Click Here and Get Started. Use Delete only for deletable drafts/unreferenced records; use Deactivate, Reverse Payment or Cancel Bill when those describe the actual operation.

## Terminology

- Bill: saved customer sale; receipt: printable copy of a completed transaction.
- Outstanding balance: amount the customer owes. Advance: money held in the customer's favour.
- Received amount: payment being recorded. Change: cash returned from tender.
- Low stock and Out of stock are different states.
- Submitted, Delivered and Read are different delivery states; only show evidence-supported statuses.
- AI assistance is labelled where a generated draft or explanation needs review. Do not present generated content as verified shop data.

## Example messages

| Situation | Copy |
|---|---|
| Sale saved | Bill saved. |
| Printing failed | Bill saved. The receipt could not be printed. Check the printer and select Reprint Receipt. |
| Save failed | The bill could not be saved. Your draft is still available. Try again. |
| Insufficient stock | Only 2.5 kg is available. Reduce the quantity or review stock. |
| Credit needs account | Select a customer to record the remaining amount as credit. |
| No customer records | No customers added. Add a customer to manage credit and payments. |
| No search matches | No products match this search. Change the search or clear filters. |
| Backup failed | The backup could not be created. Check the selected location and try again. |
| AI unavailable | Assistance is unavailable. Continue with manual entry or try again later. |
| Delivery uncertain | Delivery could not be confirmed. Check the message status before sending again. |

## Confirmations

Name the affected record and consequence. Example: heading Cancel bill G-1024? Body: This will reverse its stock and account entries. The original bill will remain in history. Actions: Cancel Bill / Keep Bill.

Do not ask for confirmation on every routine save. Use explicit review for financial reversals, restore, bulk actions and sending reminders when operating in review mode.

## Formatting

Use Rs with grouped amounts and up to two decimal places where needed. Show units beside quantities. Display dates as 03 Nov 2026 rather than an ambiguous numeric date. Use a consistent receipt width/layout after hardware selection. Avoid placeholder-only labels and unexplained abbreviations.
