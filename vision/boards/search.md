# Search: design board

**Screen:** S22 · People · `search`
**Page view:** [search.md](../../features/page-views/search.md)
**Vision:** [04-search](../04-search/04-search.md)
**Code:** [`screens/browse/GlobalSearchScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/browse/GlobalSearchScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../04-search/actual-search.png" width="260" alt="Search render: two results for maya, each with list chips and Add to list" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`GlobalSearchResultsPreview`).*

Drift since the render:
- 2026-10-05: "Add to lists", not "Add to list".
- 2026-10-08: a result's lists are one muted line, "On Inner orbit, Late night", not chips (rules.md Design 9).

## Where it's going

- `SEARCH-1`, a useful empty state: before you type, "People you've called who aren't on a list" in place of a bare "Find someone" (Next). This is the screen's one visual change in view.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S22**. Drawn states: Before typing; Results; No matches.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** none. The dial buttons are muted (rules.md Design 6).
- **Shared parts** (`ui/components/`): `OrbitSearchField`, `BrowseRow`, the shared on-lists line (`OnListsLine`), `OrbitListSkeleton`, `OrbitInlineNotice`.
- **Gallery previews:** `GlobalSearchContentPreview`, `GlobalSearchResultsPreview`, `GlobalSearchNoMatchesPreview`, `GlobalSearchCallLogDeniedPreview`, `GlobalSearchLoadingPreview`, `GlobalSearchErrorPreview`.

## Open design work

- **Re-render** to replace the chips with the on-lists line.
- `SEARCH-1` (Next). It shares an idea with `PICK-2` on [Add people](picker-contacts.md): design the two together.
