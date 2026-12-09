# Done: design board

**Screen:** S08 · Onboarding · `onboard/done`
**Page view:** [onboarding-done.md](../../features/page-views/onboarding-done.md)
**Vision:** [11-onboarding](../11-onboarding/11-onboarding.md)
**Code:** [`screens/onboarding/OnboardingDoneScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingDoneScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../11-onboarding/actual-onboarding-done.png" width="220" alt="Done render: a sage check, You are set up, a mini card between Later and Sooner, the nudge ask and Open Orbit" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`OnboardingDoneContentPreview`). No change to the screen since.*

Before and after: [Onboarding done](../before-after/README.md#onboarding-done).

## Where it's going

- `ONB-2`, end on the loop: let the first thing out of onboarding be one card, not Home (Later).

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S08**. Drawn states: Asking about nudges; System dialog; Nudges allowed; Nudges declined.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** "Open Orbit", disabled until your setup is saved.
- **Shared parts** (`ui/components/`): `OrbitButton`, `PhIcon`.
- **Gallery previews:** `OnboardingDoneContentPreview`, `OnboardingDoneNudgesOnPreview`.

## Open design work

- `ONB-2` (Later).
