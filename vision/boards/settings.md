# Settings: design board

**Screen:** S40 · Settings & data · `settings`
**Page view:** [settings.md](../../features/page-views/settings.md)
**Vision:** [10-settings](../10-settings/10-settings.md)
**Code:** [`screens/settings/SettingsScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/SettingsScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../10-settings/actual-settings.png" width="260" alt="Settings render, top: Appearance with six theme swatches, Light and dark, the Accent dial, then Permissions" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`SettingsContentPreview`, top of the scroll).*

Drift since the render:
- 2026-10-06: the page is regrouped into seven groups (Appearance, Permissions, Contacts, Call history, People, Data, About), and three lines are reworded ("Open phone settings", "Export your data", "No one ignored").
- 2026-10-08: Light, Dark and System are one radio group; "Groups when adding people" is a number wheel.

Before and after: [Settings](../before-after/README.md#settings).

## Where it's going

- `SETTINGS-2`, a global quiet-hours and "what will nudge you, when" summary (Later). It would be a new group, and the place a calm app turns its volume down.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S40**. Drawn states: Settings; Groups when adding people; Export your data; Open your backup; Restore this backup?; Reset Orbit?; Open source licenses.
- June 2026 UI kit: [`SettingsScreen.jsx`](../../design/ui_kits/mobile_app/SettingsScreen.jsx). Grouped rows with minimal mode and biometric toggles, both removed in April 2026. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** none. Sync now is secondary; the dialogs' confirming buttons carry their own.
- **Shared parts** (`ui/components/`): `ImportRangeChipGroup`, `OrbitIconButton`, `OrbitSnackbarHost`, `PhIcon`. Screen-local sections: [`AppearanceSection.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/AppearanceSection.kt), [`PermissionsRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/PermissionsRow.kt), [`CallSyncStatusRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/CallSyncStatusRow.kt), [`PickerThresholdsRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/PickerThresholdsRow.kt), [`AboutSection.kt`](../../android/app/src/main/java/app/orbit/ui/screens/settings/AboutSection.kt), and the export and import sheets in [`settings/export/`](../../android/app/src/main/java/app/orbit/ui/screens/settings/export/).
- **Gallery previews:** `SettingsContentPreview`, `SettingsContentGrantedSyncingPreview`, `SettingsContentResettingPreview`, `SettingsContentLoadingPreview`, `SettingsContentErrorPreview`, plus the appearance, permissions, about, thresholds, licenses, import confirm and passphrase sheet previews.

## Open design work

- **Re-render** for the seven groups. One crop shows only Appearance; a second, lower crop would show the rest.
- `SETTINGS-2` (Later).
