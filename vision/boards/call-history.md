# Call history: design board

**Screen:** S42 · Settings & data · `call-log`
**Page view:** [call-history.md](../../features/page-views/call-history.md)
**Vision:** [05-call-log](../05-call-log/05-call-log.md)
**Code:** [`screens/calllog/CallLogScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/calllog/CallLogScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../05-call-log/actual-call-log.png" width="260" alt="Call history render: All, Incoming and Outgoing chips, day headings, and rows with direction icons by the time" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`CallLogContentPreview`).*

Drift since the render:
- 2026-10-08: no icon for a call's kind: the words "Outgoing", "Incoming", "Logged" and "Attempted" say it (rules.md Design 9). An ignored person's name has no "(ignored)" suffix; "Ignored · " opens their second line.
- 2026-11-10: one person's log says "Ignored · " too (IGNORE-09).

Before and after: [Call history](../before-after/README.md#call-history).

## Where it's going

- `LOG-2`'s remaining half, a filter to one list ("just my Family calls"), waits for someone to ask: it adds a control to a calm screen (Later).

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S42**. Drawn states: All calls; Incoming only; One person (Calls with Nia); One ignored person (Calls with Jordan); More actions on a row; Call log access off; No calls yet.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** none on the page; the denied state's "Open settings" and the error's Try again carry their own.
- **Shared parts** (`ui/components/`): `Avatar`, `OrbitFilterChip`, `OrbitDropdownMenu`, `SectionLabel` (the sticky day headings), `OrbitListSkeleton`, `OrbitInlineNotice`.
- **Gallery previews:** `CallLogContentPreview`, `CallLogPersonPreview`, `CallLogPersonIgnoredPreview`, `CallLogFilteredEmptyPreview`, `CallLogEmptyPreview`, `CallLogEmptyEveryonePreview`, `CallLogPermissionDeniedPreview`, `CallLogDeniedWithHistoryPreview`, `CallLogLoadingPreview`, `CallLogErrorPreview`, `CallLogPersonErrorPreview`.

## Open design work

- **Re-render** without the icons; add one person's log (`CallLogPersonPreview`), which has no picture.
- `LOG-2`, the list filter (Later).
