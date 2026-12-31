# Browse people: design board

**Screen:** S13 · Core loop · `browse/{listId}`
**Page view:** [browse.md](../../features/page-views/browse.md)
**Vision:** [03-browse-list](../03-browse-list/03-browse-list.md)
**Code:** [`screens/browse/BrowseListScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/browse/BrowseListScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../03-browse-list/actual-browse.png" width="260" alt="Browse render at 783a964: Up next with three numbered rows, accent dots, and Everyone else" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`BrowseContentPreview`).*

Drift since the render:
- 2026-10-07: one sequence in the card's order under "Next up", each row saying when, then the Paused and Ignored groups; drag handles that move a person (BROWSE-07, BROWSE-08). Opened from the card, the card's person is first, "On your card" (BROWSE-09).
- 2026-10-08: no accent dot, and no "Paused" or "Ignored" words beside names: the second line says when ("Up now · Last call: 11 days ago"). Browse now spends no accent.

- 2026-12-31: no drag handle; press and hold a row to move it, or let go where it is for the quick actions; the row's own side insets went, so most second lines fit one line (BROWSE-08).

Before and after: [Browse](../before-after/README.md#browse).

## Where it's going

- No redesign shots. The legibility gaps the vision named (what the number means, where multi-select lives, a dead dial) are closed.
- `BROWSE-4`, display names for messy source names, would change what a row shows (Later; part of `X-3`).

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S13**. Drawn states: The order, opened from the card; After a drag; Two drops in a row; Filter on; Long-press a row; Pause one person; Multi-select; More batch actions; Pause all; Move to which list?; Copy to which list?; Call log permission off; No search matches; Empty list.
- June 2026 UI kit: [`BrowseListScreen.jsx`](../../design/ui_kits/mobile_app/BrowseListScreen.jsx). A searchable list with a chevron per row. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** none. The dial buttons are muted (rules.md Design 6), the first number is ink, and active filters and selected rows use the quiet tint.
- **Shared parts** (`ui/components/`): `BrowseRow`, `OrbitSearchField`, `OrbitFilterChip`, `OrbitCheckbox`, `OrbitDropdownMenu`, `PauseDurationSheet`, `SectionLabel`, `OrbitListSkeleton`, `OrbitInlineNotice`, `OrbitSnackbarHost`. Screen-local: [`MultiSelectActionBar.kt`](../../android/app/src/main/java/app/orbit/ui/screens/browse/MultiSelectActionBar.kt), [`MultiSelectOverflowMenu.kt`](../../android/app/src/main/java/app/orbit/ui/screens/browse/MultiSelectOverflowMenu.kt), [`ListSelectorSheet.kt`](../../android/app/src/main/java/app/orbit/ui/screens/browse/ListSelectorSheet.kt).
- **Gallery previews:** `BrowseContentPreview`, `BrowseCardPersonMovedPreview`, `BrowseNoCardPersonPreview`, `BrowseMultiSelectPreview`, `BrowseSmartListPreview`, `BrowseSmartListEmptyPreview`, `BrowseEmptyPreview`, `BrowseFilteredEmptyPreview`, `BrowseNoMatchesPreview`, `BrowseCallLogNoticePreview`, `BrowseCallLogDeniedPreview`, `BrowseLoadingPreview`, `BrowseErrorPreview`, `BrowseBadLinkPreview`, plus the bar, menu and sheet previews.

## Open design work

- **Re-render Browse.** The render shows the accent dots and the pre-BROWSE-07 grouping; `BrowseCardPersonMovedPreview` would show the sequence as it ships.
- `BROWSE-4` (Later).
