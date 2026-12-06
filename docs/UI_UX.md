# Interface and Interaction

## Design direction

A Burgundy light desktop interface with Windows 11-inspired controls and spacing. JavaFX provides custom styling; the application will not claim native WinUI controls. Keep daily work fast and familiar. No promotional subtitles, decorative slogans, emojis or oversized introductory sections.

The working interface language is concise English, pending the owner's preference. Product names may use local language. Currency, dates and units must remain unambiguous.

## Application shell

Use a collapsible left sidebar, a compact top bar and a task-focused content area. Primary navigation: Billing, Stock, Purchases, Customers, Suppliers, Accounts, Reports. Place Settings at the bottom. Show Notifications in the top bar and provide a full history view.

Top bar: shop name, current screen title, notification bell and user menu. Do not repeat the screen title in a second decorative header. Show a subtitle only when it provides necessary context, such as the reporting period or customer account number.

Proposed baseline: usable at 1366 x 768 and at 1024 x 768 logical pixels, with display scaling tested. Below the preferred width, collapse navigation and stack/collapse the payment summary. Horizontal scrolling may be used inside wide tables, not across the entire application.

## Screen specifications

| Screen | Pattern | Main content | Primary action |
|---|---|---|---|
| Billing | Split pane | Search, cart and payment panel | Save & Print Bill |
| Stock | List/detail | Product table, filters and movement history | Add Product |
| Product | Form | Identity, prices, units and limits | Save Product |
| Purchases | List | Purchase history and supplier filters | Record Purchase |
| Purchase entry | Form/table | Supplier, invoice details and lines | Save Purchase |
| Customers | List | Search, balances and account status | Add Customer |
| Customer account | Detail | Balance, ledger, bills and reminders | Receive Payment |
| Suppliers | List/detail | Payables, purchases and payments | Record Payment |
| Accounts | Tabs | Cash session, expenses and withdrawals | Context-specific action |
| Reports | Analytics | Period filters, totals and tables | Export Report |
| Notifications | Inbox | Unread, active and resolved issues | Action per issue |
| Settings | Settings | Shop, hardware, reminders and backup | Save Changes |

Full billing, purchase and return workflows use pages. Short create/edit tasks may use a side panel. Use dialogs for consequential confirmation or small decisions, not long forms.

## Billing

Search occupies the top of the main pane. Cart columns: Item, Quantity, Unit, Rate, Discount and Amount. Keep numbers right aligned and editable values obvious. Show stock context for the active item.

The payment panel contains Walk-in/customer selection, subtotal, discount, total, payment method, received amount and change/remaining amount. Do not show an account balance for an unnamed walk-in. Show the primary action consistently at the bottom.

After completion, retain the receipt reference and restore search focus for the next bill. Reprint must reference the existing sale. Do not clear a draft after a failed save.

## Keyboard and focus

All actions must be reachable by keyboard. Proposed shortcuts: F2 product search, F4 customer selection, F8 hold bill, Ctrl+Enter review/finalize and Escape close the current temporary surface. Confirm collisions with scanner/printer software before locking shortcuts. Enter selects a highlighted search result; it must not unexpectedly finalize a bill.

Focus is visible and follows a logical order. Opening a dialog moves focus inside; closing it returns focus to the trigger. Scanner keystrokes must not be captured while editing unrelated fields or when a confirmation is open.

## Forms and feedback

Use visible labels, format examples where needed, sensible defaults and persistent drafts. Validate on blur and again on save; clear the relevant error once corrected. Keep the save action available so invalid fields can be explained. For unavailable operations, explain the reason.

Use brief success toasts for routine saves and persistent inline feedback for failed saves. Critical errors and actionable stock/account issues also belong in Notifications. Loading indicators must describe actual work; avoid decorative delay and whole-screen blocking for background tasks.

## Acceptance review

Review real billing, stock and ledger screens with the owner before styling every secondary screen. Check keyboard flow, legibility at actual monitor scaling, partial payments, long product names, empty results and printer failure. Use realistic synthetic records rather than generic dashboard filler.
