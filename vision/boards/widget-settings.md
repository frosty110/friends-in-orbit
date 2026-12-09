# Widget settings: design board

**Screen:** none (not drawn in the flows prototype) · Settings & data · opened by the launcher for one placed widget
**Page view:** [widget-settings.md](../../features/page-views/widget-settings.md)
**Vision:** [12-widgets](../12-widgets/12-widgets.md)
**Code:** [`widget/settings/WidgetSettingsScreen.kt`](../../android/app/src/main/java/app/orbit/widget/settings/WidgetSettingsScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

**No render of this screen.** It shipped on 2026-11-09 (WIDGET-12 to WIDGET-16): each placed widget gets its own settings, every list or one list, and whether it shows names and faces, with "Done" at the foot.

The widgets it configures, as last pictured:

<img src="../12-widgets/actual-widgets.png" width="260" alt="June 2026 launcher capture with the 2x2 and 4x2 widgets, square initials and a bare phone glyph" />

*The June 2026 device capture, stale: the shipped widgets draw a round face, a labelled Call button and a card in the theme's surface colour. Current renders come from `PlatformSurfacesGalleryTest` (`-Pscreenshots`), light and dark at every breakpoint, and are not copied into the repo.*

## Where it's going

- `WIDGET-3`, the why-now line or last note on the larger widget (Later). A note body on the home screen needs the same privacy judgement as names, which this screen's names-and-faces choice now governs.

## Prototypes

- Not in the [flows prototype](../flows/flows.md): its S51 draws only the every-list widget with names shown, and notes the drift.
- June 2026 UI kit: [`WidgetGallery.jsx`](../../design/ui_kits/mobile_app/WidgetGallery.jsx). Five widget states on a wallpaper, from before WIDGET-11. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Done" at the foot.
- **Shared parts** (`ui/components/`): `Avatar`, `OrbitButton`, `OrbitIconButton`, `OrbitSnackbarHost`, `PhIcon`, the privacy curtain. The widgets themselves are Glance, not Compose UI: [`widget/`](../../android/app/src/main/java/app/orbit/widget/), with their colours in `theme/WidgetColors.kt` and `theme/WidgetTheme.kt`.
- **Gallery previews:** `WidgetSettingsEveryListPreview`, `WidgetSettingsOneListNamesHiddenPreview`, `WidgetSettingsNoListsPreview`, `WidgetSettingsSourceMissingPreview`.

## Open design work

- **Add a render** of this screen (`WidgetSettingsEveryListPreview`) and **replace the June widget capture** with a `PlatformSurfacesGalleryTest` render, both into `vision/12-widgets/`.
- **Draw it in the flows prototype**, so the place-a-widget journey can be reviewed end to end.
- `WIDGET-3` (Later).
