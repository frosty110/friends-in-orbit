# Ignored: design board

**Screen:** S41 · Settings & data · `settings/ignored`
**Page view:** [ignored-contacts.md](../../features/page-views/ignored-contacts.md)
**Vision:** [10-settings](../10-settings/10-settings.md) (`SETTINGS-3`, shipped)
**Code:** [`screens/settings/ignored/SettingsIgnoredScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/ignored/SettingsIgnoredScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

**No render.** What it shows (the page view is canonical): everyone you have ignored, each with Unignore and Undo, and the reassurance that their history is kept. `SETTINGS-3` made it read as a choice you can take back, and shipped on 2026-10-05 (`0e58d7f`).

## Where it's going

- Nothing proposed.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S41**. Drawn states: Two ignored; Nothing ignored.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** none.
- **Shared parts** (`ui/components/`): `Avatar`, `OrbitButton`, `OrbitListSkeleton`, `OrbitSnackbarHost`, the privacy curtain.
- **Gallery previews:** `SettingsIgnoredContentPreview`, `SettingsIgnoredReadyPreview`, `SettingsIgnoredLoadingPreview`, `SettingsIgnoredErrorPreview`.

## Open design work

- **Add a render** from `SettingsIgnoredReadyPreview`, into `vision/10-settings/` as `actual-ignored.png`.
