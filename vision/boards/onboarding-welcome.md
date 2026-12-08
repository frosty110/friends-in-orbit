# Welcome: design board

**Screen:** S01 · Onboarding · `onboard/welcome`
**Page view:** [onboarding-welcome.md](../../features/page-views/onboarding-welcome.md)
**Vision:** [11-onboarding](../11-onboarding/11-onboarding.md)
**Code:** [`screens/onboarding/OnboardingWelcomeScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingWelcomeScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../11-onboarding/actual-onboarding-welcome.png" width="220" alt="Welcome render: the Orbit mark, the wordmark, one line of purpose, three promises and Let us go" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`OnboardingWelcomeScreenPreview`). No change to the screen since.*

Before and after: [Welcome](../before-after/README.md#welcome).

## Where it's going

- Nothing proposed. `ONB-3` (ongoing) holds the whole flow to one idea per screen as features land.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S01**. Drawn states: one state; the mark settles into place once (ONB-31).
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** "Let's go".
- **Shared parts** (`ui/components/`): `OrbitMark` (the animated mark). Onboarding screens share a scaffold and progress line ([`OnboardingScaffold.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingScaffold.kt), [`OnboardingProgress.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingProgress.kt)).
- **Gallery previews:** `OnboardingWelcomeScreenPreview`.

## Open design work

- None open. Keep `ONB-3` in mind when a new feature wants a mention here.
