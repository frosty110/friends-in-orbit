# Make your first list: design board

**Screen:** S07 · Onboarding · `onboard/first-list/{listId}`
**Page view:** [onboarding-first-list.md](../../features/page-views/onboarding-first-list.md)
**Vision:** [11-onboarding](../11-onboarding/11-onboarding.md)
**Code:** [`screens/onboarding/OnboardingFirstListScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingFirstListScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

**No render.** The step uses List settings' own body ([`ListConfigBody.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/ListConfigBody.kt)), so its look follows the [List settings](list-config.md) board, including that board's drift: How often is a number wheel and Time of day is gone (LIST-25, 2026-10-08). "Done" and "Add another list" sit at the foot.

## Where it's going

- Anything designed for List settings (`CONFIG-1`, `CONFIG-2`) lands here too. `CONFIG-2` matters most here: a first list is where the full stack of controls is most intimidating.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S07**. Drawn states: From the suggestions; Started blank (gated).
- June 2026 UI kit: [`OnboardingBulkAddScreen.jsx`](../../design/ui_kits/mobile_app/OnboardingBulkAddScreen.jsx). The June bulk add step, which this screen replaced. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Done".
- **Shared parts** (`ui/components/`): `OrbitScreenMessage`, and through the shared body: `OrbitSwitch`, `OrbitTextField`, `IntervalDaysPicker`, `SectionLabel`. The nudge line uses `NudgeScheduleSection`'s onboarding summary.
- **Gallery previews:** `OnboardingFirstListScreenPreview`, `OnboardingFirstListContactsDeniedPreview`, `OnboardingFirstListLoadingPreview`, `OnboardingFirstListNotFoundPreview`, `OnboardingFirstListErrorPreview`, `OnboardingNudgeSummaryLightPreview`, `OnboardingNudgeSummaryDarkPreview`.

## Open design work

- **Add a render** from `OnboardingFirstListScreenPreview`.
- `CONFIG-1` and `CONFIG-2`, through the shared body.
