# Shop Workflows

## Initial setup

Configure shop name, contact details, receipt layout, Pakistan timezone and storage location. Add products and unit conversions. Enter opening quantities with cost, customer opening receivables and supplier opening payables as dated opening transactions. Reconcile opening totals before live trading.

Keep demonstration data separate from the real shop database. Import previews must identify invalid rows and duplicates before any commit.

## Sale

1. Start with Walk-in selected and focus in product search.
2. Scan a barcode or select a search result. An unknown barcode offers Add Product without abandoning the draft.
3. Enter quantity and unit. Repeated scans increase an existing compatible cart line.
4. Show saleable stock and line totals. Reject invalid conversions and insufficient stock.
5. Select a customer for credit or partial payment. Apply permitted discounts.
6. Review total, tendered amount, applied payment, change and credit.
7. Finalize once in a database transaction. Generate the receipt from the saved document.
8. Print afterward. A printer error offers Reprint Receipt without creating another sale.

Held bills are drafts, not completed sales. Proposed rule: they do not reserve stock; revalidate stock and prices when resumed, and make price changes explicit before finalization.

## Customer payment

Find the customer, review the balance, enter amount and payment method, then review allocation. Allocate to the oldest eligible unpaid items by default. Excess becomes customer advance. Save the payment, allocation and account postings together. Print or reprint the payment receipt using the same transaction reference.

No automatic conversion of excess cash tendered on a normal bill into customer advance: offer change unless the user explicitly chooses an advance deposit for a saved customer.

## Purchase and supplier payment

Select supplier, invoice number/date and items. Enter quantity, purchase rate, optional batch/expiry and payment. Review totals, then post stock, supplier payable and payment together. Flag a repeated supplier/invoice-number combination for review.

Changing purchase cost does not silently change the selling price. Supplier payments reference the account and optionally allocate to specific purchases. Supplier advances remain distinct from payable balances.

## Returns

Find the original sale/purchase and select remaining returnable quantities. Enter the reason and stock condition. Sale returns create either a refund or account credit; stock only becomes saleable if the item is suitable. Purchase returns reduce stock and supplier payable or create a refund receivable.

Already returned quantities cannot be returned again. Preserve original documents. Corrections must have an actor, time, reason and reference.

## Stock count and loss

Record a physical count against current stock. Preview the difference before posting an adjustment. Require a reason for damage, expiry and manual corrections. Show quantity, cost effect and responsible user in stock history.

## Cash closing

Expected drawer cash = opening cash + cash sales applied/tender retained + cash recoveries + other cash introduced - cash refunds - supplier cash payments - cash expenses - owner withdrawals.

Count actual cash, show the variance, capture a note and close the session. Digital payments are reported separately. Define day/session cutoffs before implementation; do not assume midnight always equals shop closing.

## Monthly collection

Use [Reminders](REMINDERS.md) for aging, allocation, channel selection and delivery. Payment receipt, reminder creation and reminder delivery are distinct events. Reminders do not change a customer's financial balance.
