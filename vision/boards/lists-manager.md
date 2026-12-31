# Lists: design board

**Screen:** S30 · Lists · `lists`
**Page view:** [lists-manager.md](../../features/page-views/lists-manager.md)
**Vision:** [06-lists-manager](../06-lists-manager/06-lists-manager.md)
**Code:** [`screens/lists/ListsManagerScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/ListsManagerScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../06-lists-manager/actual-lists-manager.png" width="260" alt="Lists, empty: No lists yet and a centred New list button" />
<img src="../06-lists-manager/actual-lists-overflow.png" width="260" alt="June 2026 capture of the old row menu on a lavender Material surface" />

*Left: JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`ListsManagerContentPreview`, which is the empty state). Right: the June 2026 row menu, stale: the menu is Orbit-themed and reads Rename, List settings, Pause nudges, Move up, Move down, then Archive below a divider.*

**There is no picture of Lists with lists on it.** What a row shows (the page view is canonical): the rows form one card; each has the name, a second line of what the list does and who is on it ("Every 14 days · 12 people", "Recently added · 30 days · 4 people"), and a three-dots button whose menu leads with Add people; press and hold a row to move it (LIST-34; until 2026-12-30 a drag handle and a "+" sat on each row). No count pill and no Smart list chip since 2026-10-08 (rules.md Design 9).

Before and after: [Lists](../before-after/README.md#lists).

## Where it's going

- `LISTS-4`, a light health hint when a list has drifted (Later). The bar it sets: information, never guilt, never a badge or a count of people "due". If it cannot be calm, it stays out.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S30**. Drawn states: Lists; Row menu; Rename list; Archived open; Delete this list?; No lists yet.
- June 2026 UI kit: [`ListsManagerScreen.jsx`](../../design/ui_kits/mobile_app/ListsManagerScreen.jsx). Rows with rule names the app no longer uses. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** the "New list" button, floating when lists exist and centred when there are none (LIST-20).
- **Shared parts** (`ui/components/`): `OrbitButton`, `OrbitIconButton`, `OrbitListSkeleton`, `OrbitSnackbarHost`, `PhIcon`. Screen-local: [`ListRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/ListRow.kt), [`ArchivedListRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/ArchivedListRow.kt), [`RenameListDialog.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/RenameListDialog.kt), [`DeleteListDialog.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/DeleteListDialog.kt).
- **Gallery previews:** `ListsManagerContentPreview`, `ListsManagerReadyPreview`, `ListsManagerLoadingPreview`, `ListsManagerErrorPreview`, `ListRowPreviewLightStatic`, `ListRowPreviewDarkSmart`, `ArchivedListRowPreviewLight`, `ArchivedListRowPreviewDark`, and the rename and delete dialog previews.

## Open design work

- **Render Lists with lists.** `ListsManagerReadyPreview` now exists; its PNG would be the first picture of the screen most people see.
- **Render the open row menu** so the June capture can go.
- `LISTS-4` (Later).
