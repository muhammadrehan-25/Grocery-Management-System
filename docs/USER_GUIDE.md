# Shop Guide

## Start

Open `dist/0.2.1/GroceryShop/GroceryShop.exe`. Keep the application, app and runtime folders together. Java does not need a separate installation. The first launch creates a local database. With no products, Stock opens first; after setup Billing opens by default.

The shop database normally lives at `%LOCALAPPDATA%\GroceryShop\shop.db`. An application copy and a data transfer are separate actions. Close other copies before using this single-counter system.

## Set up the shop

In Settings, enter the shop name/contact and choose daily backups. Set an optional owner PIN to require access on the next launch. PINs contain 6 to 12 digits and are stored as salted hashes. Remember the PIN; the interface lock is not database encryption. Separate cashier roles are not available in this version.

Add products in Stock. Purchase/sale prices are per kg for weight goods and per piece for count goods. Enter 0.250 kg for 250 grams. Enter opening stock once, with its cost. Later changes to counted stock use Adjust Stock and require a reason. Editing the product does not rewrite stock quantity.

Configure product-specific packs in Settings. For example, an egg carton may contain 30 pieces. Dozen always means 12 counted pieces. In Billing/Purchases choose Stock unit, Gram, Dozen or Pack; the rate remains per kg or per piece.

## Customers and suppliers

Use Add Customer / Add Supplier. Phone/address are optional for ordinary accounts. Enter an opening debt and its actual age date. Credit limit 0 means no configured limit. Enable reminders only for customers who agreed and have a correct contact number. Store WhatsApp availability explicitly.

Open an account to view the running ledger, receive/pay money, record a reference, print or export a statement. Excess payments become advances. Customer balances and supplier payables come from the ledger rather than independent panel totals.

## Billing

Select a product or scan/search its barcode, enter quantity/unit and add it. Select a saved customer for credit; walk-in bills must be fully paid. Set discount and cash/digital amounts. Pay Exact Cash fills the remaining cash amount. Excess cash tender is returned as change; it does not inflate retained cash.

Save & Print Bill commits once, then opens the saved receipt and print dialog. If printing fails, use the same saved receipt to reprint. Stock, payments and account entries are committed together. Held bills do not reserve stock; stock and limits are checked again at save.

Draft items, account and payment fields survive reopening. Only one active sale draft and one purchase draft are maintained. Product creation/editing drafts remain session-only.

## Purchases and expiry

Open Purchases, choose Record Purchase, select a supplier and add items at the acquisition rate. Batch/expiry fields apply to the product being added. Record distinct batches in separate purchases. The supplier invoice reference helps detect repeated invoices. Paid and unpaid parts update cash and supplier balance together.

Purchases update weighted-average cost. Sale prices remain unchanged. Batches are consumed by earliest valid expiry first. Expired tracked quantities cannot be sold. Use Batch Expiry in Reports and remove expired/damaged goods through a reasoned stock adjustment.

## Returns

Find the original sale/purchase in Bill History and select Record Return. Choose the line and return quantity, reason, condition and settlement. The system prevents returning more than the unreturned quantity. Customer goods suitable for resale increase saleable stock. Damaged returns do not.

Outstanding debt is reduced first; any remaining refund uses cash/digital or stays as account credit. Walk-in returns need cash/digital settlement. Original bills remain saved.

## Cash and reports

Open a cash session with the counted opening drawer amount. Record expenses, owner withdrawals and cash additions with descriptions. Digital payments are separate from drawer cash. At closing, enter actual cash; the confirmation shows expected cash and variance.

Reports include dated sales/purchases, returns, gross profit, expenses, estimated net profit and cash/digital movement. Customer/supplier outstanding totals are current balances and are labelled accordingly. Stock Report and Batch Expiry use current inventory. Profit is based on recorded costs/expenses and is not a statutory accounting report.

## Notifications and reminders

Notifications includes stock, eligible credit and expiry issues. Read and resolved are separate. Low/zero stock, changed quantities and resolved conditions are refreshed from the database. Depletion estimates require at least seven days of sales history and are labelled estimates.

Payment Reminders prepares one customer reminder per monthly period, for debt at least one calendar month old. Payments allocate oldest debt first. The latest unpaid amount and consent are checked again before opening a WhatsApp draft. Paid jobs are cancelled. Use international numbers such as 923001234567.

Open WhatsApp Draft opens a prepared message for manual sending. It does not prove sending or delivery. SMS messages can be copied for manual use; there is no connected automatic delivery gateway. No provider account currently exists, so unattended WhatsApp/SMS delivery is not activated.

Enable Monthly Preparation registers a current-user Windows task at 10:00 on the first day. It runs preparation/backup, not provider delivery. Open the packaged application to configure this task; do not move the application without updating the task. Missed periods are caught up when the application opens.

## AI assistance

Configure AI in Settings using an HTTPS chat-completions-compatible endpoint, a supported model and API key. The key is protected using Windows CurrentUser DPAPI in a separate credentials folder and is not included in database backups. A transferred app/data backup needs a key configured under the new Windows user.

Ask Assistant in Reports sends calculated summary/catalogue context, not full customer ledgers. Selecting an invoice does not upload it until Request Assistance is confirmed. Invoice responses are editable drafts. Review product IDs, units, quantities and prices before Import Reviewed Items; saving the purchase remains a separate action. Unknown/malformed items are rejected.

No provider/key is supplied. The API adapter has not been verified against a live provider, and quotas/costs depend on that provider. Billing works without AI.

## Backup and restore

Create Backup produces a consistent SQLite snapshot. Automatic daily backups are created when the app opens if enabled. Keep another copy on a separate physical device. Ordinary backups do not contain protected API credentials.

Restore Backup validates integrity, schema and record references, creates a safety copy of the current database and replaces it using a staged file. The earlier data is retained in the safety backup. Restore with other application copies and scheduled jobs stopped.

## Inventory Queue

View Inventory Order shows active FIFO order. New/reactivated products join the rear. Dequeue Front Product deactivates the front product while preserving its stock and financial history. Arbitrary deactivation is a separate action. Inventory order and events survive a restart. Teacher acceptance of this durable integration still needs confirmation.
