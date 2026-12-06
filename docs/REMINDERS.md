# Reminders and Notifications

## Monthly collection policy

On the first day of each month, identify regular customers with unpaid receivables at least one calendar month old. The user accepted this aging rule after it was explained. Reminder creation does not require the customer to have made a purchase during the immediately previous month.

Proposed run time: 10:00 Asia/Karachi, configurable and not yet confirmed. Compare the scheduled business date with each open item's eligible date. A 20 Nov debt is not eligible on 1 Dec; it is eligible on 1 Jan if still unpaid. For dates at month end, clamp the one-month anniversary to the last valid day of the following month. Opening debts require an explicit age date.

Payments allocate oldest debt first by default; see [Data model](DATA_MODEL.md). Show overdue eligible amount separately from the current total balance. Recheck allocations immediately before sending. Cancel if nothing eligible remains. Do not remind customers with zero balance or an advance.

## Contact and channel preferences

Save a normalized phone number, WhatsApp availability (Yes/No/Unknown), reminder permission, preferred channel and whether SMS fallback is permitted. Confirm recipient details before enabling reminders. No phone number means a review item, not a failed send attempt.

Known WhatsApp availability selects WhatsApp when enabled. Known absence selects SMS when enabled. Unknown availability enters review. A network failure or unread WhatsApp message does not establish that WhatsApp is unavailable. Do not send both channels automatically for the same reminder without an explicit fallback rule and a known result.

## Delivery modes

| Mode | Behavior | Limit |
|---|---|---|
| Assisted WhatsApp | Prepare text and open an official chat link | User sends; opening the chat does not prove delivery |
| Official automated WhatsApp | Send using an approved provider integration | Account setup, templates/permissions and charges may apply |
| Own-SIM SMS | Send through a supported phone/gateway | Requires compatible hardware/connectivity and carrier balance/package |

The user wants automatic monthly reminders. That requirement remains a target; the automatic WhatsApp provider and its cost have not been approved. Assisted mode is a fallback option, not a claim of complete automation. An AI API key does not provide WhatsApp/SMS access.

## Reliable processing

1. Claim/create the monthly run without duplicating an existing period.
2. Calculate eligible unpaid items and create one customer reminder identity per period/type.
3. Review required recipient/channel gaps and capture the message draft.
4. Revalidate balance and preferences immediately before dispatch.
5. Record channel attempts and provider references.
6. Retry known temporary failures with bounded delays; route permanent failures to review.
7. Treat timeouts after submission as uncertain until reconciled. Do not blindly resend or switch channels.
8. Publish a summary to Notifications with prepared, submitted, delivered, failed and review counts.

Support a dry run and a single consenting test recipient before bulk enablement. A job missed while the PC is off is caught up on the next available run without duplicating the period. Exactly-timed sending needs the computer, connectivity and channel hardware available.

## Message content

Use a neutral private account reminder: configured shop name, customer name, statement date, eligible outstanding amount and shop contact. Distinguish total balance if included. Render amounts from verified records using templates, not AI-generated arithmetic. Final wording/language is pending owner review. Do not expose balances in general desktop notification previews.

## Notifications Center

| Issue | Action and resolution |
|---|---|
| Low stock | View Stock; resolve when stock exceeds threshold |
| Zero stock | View Stock; replace/escalate the same stock issue rather than duplicate it |
| Predicted depletion | Review Restock; display history window and limited-data warning |
| Near expiry | View Batch; resolve when removed/returned or no saleable batch quantity remains |
| Overdue credit | View Account; resolve from remaining eligible debt |
| Credit limit | Review Account; refresh with balance/limit changes |
| Backup failure | Create Backup; retain failure history |
| Cash variance | Review Closing; preserve recorded variance after review |
| Reminder failure | Review Reminder; link to attempt history |

Support unread/read, active/resolved, category filters and snooze where appropriate. Read does not mean resolved. Persist issue keys to avoid repeated active alerts on every launch.

## References

- [WhatsApp pricing](https://business.whatsapp.com/products/platform-pricing)
- [Official click-to-chat behavior](https://faq.whatsapp.com/5913398998672934)
- [Open-source Android SMS gateway example](https://github.com/textbee/textbee)
- [Windows Task Scheduler](https://learn.microsoft.com/en-us/windows/win32/taskschd/about-the-task-scheduler)

Verify provider terms, current pricing and SIM suitability when selecting integrations.
