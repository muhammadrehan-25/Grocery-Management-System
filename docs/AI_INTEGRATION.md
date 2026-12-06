# AI Integration

## Scope

API keys may be used. Choose a provider after checking current free quotas, cost, invoice-image support, privacy and Java HTTP compatibility. No provider, model or recurring spend is approved yet. AI is optional; shop records and billing must work without it.

## Features

| Feature | Input | Output and boundary |
|---|---|---|
| Invoice reading | Reviewed supplier invoice image | Editable purchase draft; no automatic posting |
| Shop questions | User question and narrowly scoped verified query results | Answer with date range and source references |
| Daily summary | Calculated totals and operational exceptions | Brief explanation; totals remain deterministic |
| Restock assistance | Stock, sales history and lead-time assumptions | Suggestions with reasoning; owner creates the purchase |

Low/zero-stock rules and depletion estimates must work without AI. Use deterministic sales calculations as the source and AI only to explain or assist where useful.

## Trust boundary

Treat invoice text and model output as untrusted content. Validate structured results, amounts, product matches, units and dates. Highlight unmatched products and uncertain extraction. Require review before saving a purchase.

For questions, use approved read-only query functions, not arbitrary model-written SQL. Bound result sizes. Explain missing history and distinguish estimates from posted facts. AI cannot finalize sales, change balances, delete records, send reminders or modify stock directly.

## Privacy and credentials

Use a dedicated key per provider stored outside source control, preferably protected by Windows credential facilities. Never place keys in logs, reports or screenshots. Document key replacement and removal.

Send the minimum information needed. Prefer aggregated numbers and internal references over customer names/phone numbers. Invoice uploads require an explicit configured permission because they leave the computer. Record request status and safe usage metadata without retaining secret payloads by default.

## Failure and cost controls

Set timeouts, bounded retries, request size limits and configurable usage caps. Avoid automatic unlimited retry loops or sending the same image repeatedly. Provider refusal, exhausted quota, invalid key, timeout and offline states have clear recovery actions. Manual entry remains available.

Monthly messaging has separate credentials, costs and terms; an AI key does not enable automatic WhatsApp delivery.

## Provider decision checklist

Before implementation, verify available free access, billing requirements, per-request limits, image support, retention settings and error semantics from the provider's current official documentation. Test with synthetic invoices first. Keep the provider interface replaceable without changing billing rules.
