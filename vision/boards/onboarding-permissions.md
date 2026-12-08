# Permission: Contacts / Call log: design board

**Screen:** S02, S03 · Onboarding · `onboard/permissions/contacts`, `onboard/permissions/call-log`
**Page view:** [onboarding-permissions.md](../../features/page-views/onboarding-permissions.md)
**Vision:** [11-onboarding](../11-onboarding/11-onboarding.md)
**Code:** [`screens/onboarding/OnboardingPermScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingPermScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../11-onboarding/actual-onboarding-permission.png" width="220" alt="Contacts permission render, 1 of 4: the reason, a Stays on your device card, Continue without it and Allow access" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`OnboardingPermContactsScreenPreview`). Only the Contacts step is pictured; Call log is the same layout with its own words.*

The legacy Notifications step (`onboard/permissions/notifications`, flows S04) is out of the flow since ONB-30 and kept only so a saved resume step lands; it needs no design.

## Where it's going

- Nothing proposed.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S02 and S03**. Drawn states: Asking; System dialog; Allowed; Blocked in settings; Skip for now?.
- June 2026 UI kit: [`OnboardingPermissionsScreen.jsx`](../../design/ui_kits/mobile_app/OnboardingPermissionsScreen.jsx). One screen asking for both permissions; the app asks one at a time. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Allow access".
- **Shared parts** (`ui/components/`): `PhIcon`, the shared onboarding scaffold. Each step is a thin wrapper ([`OnboardingPermContactsScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingPermContactsScreen.kt), [`OnboardingPermCallLogScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingPermCallLogScreen.kt)) over one layout; "Skip for now?" is [`OnboardingSkipDialog.kt`](../../android/app/src/main/java/app/orbit/ui/screens/onboarding/OnboardingSkipDialog.kt).
- **Gallery previews:** `OnboardingPermScreenPreview`, `OnboardingPermScreenGrantedPreview`, `OnboardingPermScreenResumedPreview`, `OnboardingPermContactsScreenPreview`, `OnboardingPermCallLogScreenPreview`, `OnboardingSkipDialogPreview`.

## Open design work

- **Add the granted state's render** (`OnboardingPermScreenGrantedPreview`): the card turning green is the step's reward and has no picture.
