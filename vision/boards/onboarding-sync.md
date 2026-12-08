# Reading your call history: design board

**Screen:** S05 · Onboarding · `onboard/sync`
**Page view:** [onboarding-sync.md](../../features/page-views/onboarding-sync.md)
**Vision:** [11-onboarding](../11-onboarding/11-onboarding.md)
**Code:** [`screens/onboarding/OnboardingSyncScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingSyncScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

**No render.** What it shows (the page view is canonical): "Reading your call history", 3 of 4, a calm gate with a live count, the import range to choose, and graceful empty, skipped and failed states. Continue is live once the reading is done.

## Where it's going

- Nothing proposed.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S05**. Drawn states: Reading; Slow phone (after 10 s); Finished; No calls found; Failed; Failed after a retry; No call log access.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** "Continue", once the reading is done.
- **Shared parts** (`ui/components/`): `ImportRangeChipGroup` (shared with Settings), the onboarding scaffold.
- **Gallery previews:** `OnboardingSyncScreenPreview`, `OnboardingSyncSucceededPreview`, `OnboardingSyncEmptyPreview`, `OnboardingSyncSkippedPreview`, `OnboardingSyncFailedPreview`, `OnboardingSyncFailedTwicePreview`.

## Open design work

- **Add a render** from `OnboardingSyncScreenPreview` (reading) and `OnboardingSyncSucceededPreview`.
