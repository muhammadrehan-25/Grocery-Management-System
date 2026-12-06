# Data Model

## Record groups

Version 0.2.1 uses schema 4. Physical tables include products, inventory_order/events, product_packs, batches/batch_moves, documents/document_lines, parties, ledger, open_items, cash_entries/sessions, drafts, settings, notices and reminder_jobs. The groups below describe their business roles rather than requiring one physical table per label.

| Group | Principal records |
|---|---|
| Catalogue | Products, categories, product unit conversions, barcodes |
| Parties | Customers, suppliers, contact/reminder preferences |
| Sales | Sale headers, sale items, tender/payment applications |
| Purchases | Purchase headers, purchase items, batches |
| Accounts | Opening entries, payments, allocations, account postings |
| Inventory | Stock movements, batch movements, physical count adjustments |
| Returns | Sale/purchase return headers, items and original-item references |
| Cash | Cash sessions, expenses, owner withdrawals, cash additions |
| Operations | Notifications, reminder runs, outbox jobs and delivery attempts |
| Administration | Users, audit events, settings, migration versions, backup history |

## Units and amounts

Each product has a base unit. Weight uses integer grams, count uses integer pieces, and applicable liquids use integer millilitres. A conversion stores a positive, product-specific multiplier. Fractional pieces are prohibited. Precision below one base unit is outside the initial release and must be explicitly added if needed.

Final financial postings use integer paisa. Rates may need finer precision than one paisa per gram: use explicit scaled rates or decimal text parsed with Java `BigDecimal`, then round only at documented boundaries. Proposed rounding is HALF_UP to paisa per final line; invoice totals are sums of saved lines. Allocation of invoice discounts must preserve the final total exactly. Confirm receipt and rounding examples before implementation.

Cash tendered, payment applied and change are different values. Store each correctly; never inflate cash sales by treating change as retained cash.

## Relationships and constraints

- Stable internal IDs; human-readable document numbers are unique and separate.
- Unique non-empty product barcode; allow a product to have no barcode.
- A document line references its product and saves historical description, unit conversion, price, discount and cost.
- Returns reference original lines and cannot exceed unreturned quantities.
- Payment allocations reference open financial items and cannot exceed available payment/eligible balance.
- Stock movements reference their business document and reason.
- Inactive products/customers remain available in historical documents.
- Referenced posted records cannot be hard deleted.
- Customer/supplier names are not unique identifiers.
- Supplier invoice duplicate handling includes supplier identity and a reviewable invoice reference.

## Ledgers and aging

Account postings are the source for customer and supplier balances. Opening balances are dated postings, not unexplained edits to a balance field. Payment allocations establish which invoices remain unpaid. Proposed policy is oldest debt first unless an explicit reviewed allocation is entered.

Customer advances are credits, not negative unpaid invoices. Returns and reversals must adjust relevant allocations. The first reminder run cannot infer historical debt age from a total alone; an opening receivable needs a confirmed age date.

Stock on hand derives from stock movements. A cached quantity is allowed only if maintained atomically and reconciled. Saleable, damaged and expired quantities must not be conflated.

## Cost and profit

Weighted-average acquisition cost is proposed for sale costing. Save the cost basis on each sale line and preserve enough cost precision to avoid cumulative distortion. A return references original sale cost. Damage and purchase returns need explicit valuation rules. Gross profit and estimated net profit are reports based on recorded costs/expenses, not statutory accounts.

## Notification and outbox integrity

Use one active notification per issue key, such as product + low-stock condition. Separate financial data from delivery status. A monthly customer reminder has a unique customer + period + reminder-type identity. Each attempt records channel, timestamps, result and provider reference where available; a retry is not another financial transaction.

## Time and history

Persist audit instants consistently and display shop time as Asia/Karachi. Retain local business dates for invoices, expiry and calendar-month scheduling. Record actor, reason, original reference and time for corrections. Retention/export policies must exclude credentials and avoid exposing real customer data in the academic repository.
