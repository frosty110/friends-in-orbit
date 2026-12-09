# Home: design board

**Screen:** S10 · Core loop · `home`
**Page view:** [home.md](../../features/page-views/home.md)
**Vision:** [00-home](../00-home/00-home.md)
**Code:** [`screens/home/HomeScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/home/HomeScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../00-home/actual-home.png" width="260" alt="Home render at 783a964: two full-width list cards with Next up rows, a call button on each, and the 7-day strip" />
<img src="../00-home/actual-home-postcall.png" width="260" alt="June 2026 capture of the old grid Home with the post-call banner" />

*Left: JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`HomeContentPreview`). Right: the June 2026 emulator capture, kept for the post-call banner.*

Drift since the render:
- 2026-10-07: the post-call banner gave way to the calls waiting for a note, one as a card, two or more as a pile (HOME-14). The right-hand picture shows a surface that no longer ships.
- 2026-10-07: the strip's header reads "See your week" with the You and Them key (HOME-13); it read "Last 7 days".
- 2026-10-08: the name and size sit on their own compact row on the band, Next up is its own row on the wash ("Spoke 3 weeks ago"), and the call button is gone (HOME-9).
- Since the render's own round: today's letter on the strip is ink, not the accent (rules.md Design 5).
- 2026-10-08: no glyph marks a smart list (rules.md Design 9).

Before and after, from the October UX pass: [Home](../before-after/README.md#home), [dark](../before-after/README.md#home-dark), [200% text](../before-after/README.md#home-200-text).

## Where it's going

- **The shipped redesign** (two-tone cards, Next up, the rhythm strip), chosen over the chip variant in June:

<img src="../00-home/design-twotone.png" width="200" alt="Home redesign prototype, light: the two-tone card" />
<img src="../00-home/design-twotone-dark.png" width="200" alt="Home redesign prototype, dark" />
<img src="../00-home/design-chip.png" width="200" alt="Home redesign prototype, chip variant (not taken)" />

- **The week row, under review:** alternatives for the 7-day strip (a rolling window that ends on today, horizontal bars with direction in the fill) are in draft PR #21, in `vision/00-home/week-row-alternatives.md` and `vision/00-home/week-row-prototype/`. This board links them once that PR lands.
- **The card opening into Card view as one motion** (`ux-rubric.md` D5): named, not yet designed.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S10**. Drawn states: Lists; Busy days on the strip; A call waiting for a note; Three calls waiting (a pile); The pile, open; Long-press a list; Delete this list?; A day on the strip; No lists yet.
- Home redesign prototype: [`00-home/prototype/index.html`](../00-home/prototype/index.html), with variants and light and dark. Its earlier draft is sketch 001 (see [`ARTIFACTS.md`](../../ARTIFACTS.md)).
- June 2026 UI kit: [`HomeScreen.jsx`](../../design/ui_kits/mobile_app/HomeScreen.jsx). Shows the pre-redesign grid with Surprise me and due counts. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Create your first list" on a fresh install. With lists on the page nothing is in the accent: today's letter is ink, and "Add a note" on a waiting call is Secondary.
- **Shared parts** (`ui/components/`): `Avatar`, `NotesWaitingStack`, `OrbitDropdownMenu` (the long-press list menu), `OrbitButton`, `OrbitSnackbarHost`, `PhIcon`. Screen-local: the day sheet ([`RhythmDaySheet.kt`](../../android/app/src/main/java/app/orbit/ui/screens/home/RhythmDaySheet.kt)). The cards' two tones come from `OrbitTones` (`DESIGN.md`, "Tones derive").
- **Gallery previews:** `HomeContentPreview`, `HomeContentBusyDaysPreview`, `HomeContentNotesWaitingPreview`, `HomeContentLongNamesPreview`, `HomeContentEmptyPreview`, `HomeContentLoadingPreview`, `HomeContentErrorPreview`, `RhythmDaySheetBodyPreview`.

## Open design work

- **Re-render Home.** The render is two months and four design passes behind. `HomeContentPreview` and `HomeContentNotesWaitingPreview` would replace both pictures.
- **The week row** (PR #21): the owner wants a rolling seven days with today last, and liked horizontal bars with direction shown by fill. Pending their pick.
- **A one-list Home** (HOME-5's open question): one card and a long quiet canvas. The composed one-list layout from the UX rubric's plan item 2.1 has not been designed.
- **Card to deck as one motion** (`ux-rubric.md` D5).
