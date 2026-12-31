# Your week: design board

**Screen:** S12 · Core loop · `week/{listId}`
**Page view:** [week.md](../../features/page-views/week.md)
**Vision:** [00-home](../00-home/00-home.md) (the Week screen opens from Home's strip; HOME-13)
**Code:** [`screens/week/WeekScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/week/WeekScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

**No render.** The screen shipped on 2026-10-07, after the 2026-10-05 renders, and no picture of it is in the repo. The flows prototype draws it (below).

What it shows, in brief (the page view is canonical): a list's calls as seven day columns over only the hours they fall in, 9am to 9pm at least (HOME-16, 2026-12-31; midnight to midnight until then), each call a block at its start time and as tall as it lasted, in the person's colour with the strip's direction mark. Today's column head is ink and heavier type, never the accent.

## Where it's going

- Nothing proposed yet. The week row alternatives in PR #21 (`vision/00-home/week-row-alternatives.md`) change Home's strip, which opens this screen; a new strip should still read as the same week this screen draws.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S12**. Drawn states: This week; An earlier week; A week with no calls; A day's sheet; Loading; Couldn't load (Try again); List gone (Go back).
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** none (rules.md Design 5).
- **Shared parts** (`ui/components/`): `OrbitButton`, `OrbitIconButton`, `PhIcon`, the privacy curtain. Screen-local: the block layout ([`WeekLayout.kt`](../../android/app/src/main/java/app/orbit/ui/screens/week/WeekLayout.kt)). The day sheet is Home's ([`RhythmDaySheet.kt`](../../android/app/src/main/java/app/orbit/ui/screens/home/RhythmDaySheet.kt)).
- **Gallery previews:** `WeekContentPreview`, `WeekContentEarlierWeekPreview`, `WeekContentEmptyPreview`, `WeekContent24HourPreview`, `WeekContentLargeTextPreview`, `WeekContentCurtainPreview`, `WeekContentLoadingPreview`, `WeekContentErrorPreview`, `WeekContentGoBackPreview`.

## Open design work

- **Add a render.** Copy `WeekContentPreview`'s light 411dp PNG into `vision/00-home/` as `actual-week.png` and show it here.
- Keep the Week screen and Home's strip saying the same thing if PR #21 changes the strip.
