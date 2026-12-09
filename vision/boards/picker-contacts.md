# Add people: design board

**Screen:** S32 · Lists · `pick/contacts`
**Page view:** [picker-contacts.md](../../features/page-views/picker-contacts.md)
**Vision:** [09-pickers](../09-pickers/09-pickers.md)
**Code:** [`screens/picker/ContactPickerScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/ContactPickerScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../09-pickers/actual-picker-contacts.png" width="260" alt="Add people render: search, Sort, filter chips, letter headings and rows, one checked, with an A to Z rail" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`ContactPickerContentPreview`).*

Drift since the render:
- 2026-10-06: the commit button names what it adds; since 2026-10-08 it reads "Add" (TalkBack: "Add 3 people to In touch").
- 2026-10-08: "Recently added" is a filter chip again; "Show ignored" is an eye toggle beside Sort, and an ignored row is muted with no checkbox, its line opening "Ignored · " (PICK-08).

## Where it's going

- `PICK-2`, "People you call but haven't filed" at the top (Next). The same idea as `SEARCH-1` on [Search](search.md).
- `PICK-3`, offer to clean up a name that holds a note (Later; part of `X-3`).

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S32**. Drawn states: Alphabetical; Three picked; Filter applied; Sort menu; Row menu; No matches; Before contacts access; Contacts access off; No contacts on the phone; Re-link mode; Collect mode (New list); Showing ignored people; An ignored row's menu: Unignore.
- June 2026 UI kit: [`OnboardingBulkAddScreen.jsx`](../../design/ui_kits/mobile_app/OnboardingBulkAddScreen.jsx). The June bulk add picker with phone-group filters. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** the commit button.
- **Shared parts** (`ui/components/`): `OrbitSearchField`, `OrbitDropdownMenu`, `SectionLabel`, `OrbitListSkeleton`, `PhIcon`. Screen-local: [`PickerContactRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/PickerContactRow.kt), [`FilterChipsRow.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/FilterChipsRow.kt), [`AlphabetRail.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/AlphabetRail.kt), [`BatchCounter.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/BatchCounter.kt), [`RationaleCard.kt`](../../android/app/src/main/java/app/orbit/ui/screens/picker/RationaleCard.kt), and the empty states.
- **Gallery previews:** `ContactPickerContentPreview`, `ContactPickerReadyPreviewLight`, `ContactPickerReadyPreviewDark`, `ContactPickerShowingIgnoredPreview`, `ContactPickerCollectPreview`, `ContactPickerRelinkPreview`, `ContactPickerCommittingPreview`, `ContactPickerRationalePreviewLight`, `ContactPickerDeniedPreviewLight`, and ten more for each empty and error state, plus the row, rail, chip and counter previews.

## Open design work

- **Re-render** for the "Add" button and the eye toggle.
- `PICK-2` (Next), with `SEARCH-1`. `PICK-3` (Later).
