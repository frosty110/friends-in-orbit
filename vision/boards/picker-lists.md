# Add to lists: design board

**Screen:** S21 · People · `pick/lists`
**Page view:** [picker-lists.md](../../features/page-views/picker-lists.md)
**Vision:** [09-pickers](../09-pickers/09-pickers.md)
**Code:** [`screens/picker/ListPickerScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/ListPickerScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../09-pickers/actual-picker-lists.png" width="260" alt="Add Sarah Levin to lists: four rows with checkboxes, two tagged Already added, and a docked Add to 2 lists bar" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`ListPickerScreen`'s ready preview).*

Drift since the render:
- 2026-10-08: "Already added" is a muted second line under the list's name, not a filled tag, and that row cannot be picked (BULK-06, rules.md Design 9). The bar's button reads "Add" (TalkBack: "Add to 2 lists"). No smart list is offered.

## Where it's going

- Nothing proposed. The vision's picker moves are on [Add people](picker-contacts.md).

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S21**. Drawn states: Lists; One list picked; No lists yet; New list dialog.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** the docked bar's "Add" (PICK-06).
- **Shared parts** (`ui/components/`): `OrbitCheckbox`, `OrbitButton`, `OrbitTextField` (the new list dialog), `OrbitListSkeleton`, `CurtainMask`.
- **Gallery previews:** `ListPickerContentPreview`, `ListPickerReadyPreviewLight`, `ListPickerReadyPreviewDark`, `ListPickerNoListsPreview`, `ListPickerLoadingPreview`, `ListPickerErrorPreview`, `ListPickerNotFoundPreview`, `CreateListNameDialogPreview`.

## Open design work

- **Re-render** to replace the "Already added" tag with its line.
- No open design move.
