# Design System

## Theme

Burgundy Light is the selected direction. Shared tokens control every screen. Colour samples are a design baseline; verify contrast and actual rendering before approval.

| Token | Value | Use |
|---|---|---|
| background | #F7F4F1 | Application background |
| surface | #FFFFFF | Forms, tables and panels |
| accent | #7A263A | Primary actions and active navigation |
| accent-pressed | #611D2E | Pressed/strong hover state |
| selection | #F3E7EA | Selected row and subtle accent surface |
| text | #292326 | Main text |
| text-secondary | #6F666A | Supporting text |
| border | #E4DCDF | Surface separation |
| focus | #7A263A | Visible keyboard focus |
| success | #25633F | Completed/success state |
| warning | #805100 | Attention state |
| danger | #A12635 | Error and destructive action |

Use ivory/white across most of the interface. Burgundy should identify actions and selection, not fill every panel. Semantic colours always accompany a label or recognizable icon. Form-control boundaries needing contrast may require a stronger border token than decorative separators.

## Typography and spacing

Use the Windows system font, with suitable fallback for local-language text. Proposed scale: 12 px captions, 14 px body/table, 16 px section labels, 22 px screen titles and 28 px billing total. Prefer normal and semibold weights. Test 125% and 150% display scaling without clipping.

Use spacing steps 4, 8, 12, 16, 24 and 32 px. Default control height 36 px; counter-critical controls 40-44 px. Use restrained 6-8 px radii. Prefer borders to shadows; reserve soft elevation for menus and dialogs. Respect reduced-motion preferences with minimal/instant transitions.

## SVG icon policy

- Use actual SVG assets from one consistent, licence-reviewed icon set.
- No emojis, decorative character glyphs or mixed icon families.
- Default icons: 16-20 px, with consistent stroke weight and optical alignment.
- Label important actions. Icon-only controls require accessible names and tooltips; show shortcut hints where applicable.
- Icons inherit semantic/text colours and must render in JavaFX using a verified SVG path/rendering approach. Do not assume a browser SVG API exists in JavaFX.
- Track source and licence in the future asset inventory. Do not create an icon dependency until implementation is authorized.

## Components

| Component | Variants and required behavior |
|---|---|
| Buttons | Primary, secondary, text, icon and split; one prominent primary action per task |
| Inputs | Text, password, search, money, quantity/unit, select, date and notes; visible labels |
| Tables | Numeric alignment, sorting, search, selected row, long-name handling and bounded scrolling |
| Tabs | Related sections within one context; selected and keyboard-focus states |
| Side panel | Short forms/details; explicit close behavior and draft protection |
| Confirmation | Named action, consequence and safe alternative |
| Toast | Brief routine result; no sole reliance for a critical failure |
| Status badge | Text plus colour; separate balance, stock and delivery meanings |
| Notification item | Severity, issue, timestamp, action and resolved state |
| Summary card | Compact operational number; only when it helps a decision |
| Empty state | Relevant explanation and a direct action; no cartoon illustration |
| AI review panel | Original source, extracted draft, corrections and Save Purchase |

Shop-specific components: Product Search, Quantity and Unit, Customer Selector, Payment Summary, Account Balance, Ledger Entry and Receipt Preview.

## State coverage

Buttons: default, hover, focus, pressed, disabled and loading. Inputs: empty, filled, focus, invalid, disabled and read-only. Tables: populated, selected, loading, empty, filtered-zero and failed. Notifications: unread, read and resolved. External operations: pending, processing, completed, failed and uncertain where applicable.

Hover and keyboard focus are distinct. Active and disabled are not interchangeable. Disabled controls retain readable text and an explanation when the reason is not obvious.

## Accessibility checks

Target WCAG AA contrast as a design benchmark: 4.5:1 for normal text and 3:1 for large text and relevant non-text boundaries. Verify JavaFX accessible roles/names and keyboard traversal. Avoid relying on colour, hover or motion alone. No unverified accessibility compliance claim before testing.
