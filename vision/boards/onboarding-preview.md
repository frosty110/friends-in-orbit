# Preview your first list: design board

**Screen:** S06 · Onboarding · `onboard/preview`
**Page view:** [onboarding-preview.md](../../features/page-views/onboarding-preview.md)
**Vision:** [11-onboarding](../11-onboarding/11-onboarding.md)
**Code:** [`screens/onboarding/OnboardingPreviewScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingPreviewScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../11-onboarding/actual-onboarding-preview.png" width="220" alt="Preview render, 4 of 4: people you have been in touch with, all ticked, with Start blank and Make this my first list" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`OnboardingPreviewScreenPreview`).*

## Where it's going

- `ONB-1`, carry context into the preview: where a note exists, show it beside the recency line, so the first list already says why, not only when (Next). The activation moment of the whole app.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S06**. Drawn states: one state, from the suggestions.
- June 2026 UI kit: [`OnboardingCreateListScreen.jsx`](../../design/ui_kits/mobile_app/OnboardingCreateListScreen.jsx). A template picker: the June idea of a first list, before suggestions from your own calls. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Make this my first list". In the error state, Try again.
- **Shared parts** (`ui/components/`): `OrbitCheckbox`, `OrbitButton`, `OrbitScreenMessage`, the privacy curtain.
- **Gallery previews:** `OnboardingPreviewScreenPreview`, `OnboardingPreviewLoadingPreview`, `OnboardingPreviewErrorPreview`.

## Open design work

- `ONB-1` (Next).
