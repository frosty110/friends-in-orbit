# Card view: design board

**Screen:** S11 · Core loop · `card/{listId}`
**Page view:** [card-view.md](../../features/page-views/card-view.md)
**Vision:** [01-card-view](../01-card-view/01-card-view.md)
**Code:** [`screens/card/CardViewScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/card/CardViewScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../01-card-view/actual-card-view.png" width="260" alt="Card view render at 783a964: the hero card for Avery Quinn with Later, Call and Sooner" />
<img src="../01-card-view/actual-card-list-actions.png" width="260" alt="June 2026 capture of the old list-actions menu on a lavender Material surface" />

*Left: JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`CardViewContentPreview`). Right: the June 2026 capture of the list menu, stale: the menu is Orbit-themed now and reads Browse people, Add people, List settings.*

Drift since the render:
- 2026-10-08: no list chip on the face (the app bar names the list), no "Good time to call" chip, no idle hints; the why line reads "Spoke 3 weeks ago." without "You" (rules.md Design 9, the owner's third pass).
- 2026-10-08: after Later or Sooner the snackbar names only the person ("Kai moved to later."). Since 2026-11-10 a move is 1 day on a list of up to 10, 3 days on a bigger one (CARD-02).

Before and after: [Card view](../before-after/README.md#card-view), [dark](../before-after/README.md#card-view-dark), [200% text](../before-after/README.md#card-view-200-text).

## Where it's going

- No redesign shots yet. The screen is what the June vision asked for; what remains changes what the card *says*, more than how it looks.
- `CARD-4`, "Reached them another way": a text or a visit counts, which needs a way to say so from the card (Next).
- `CARD-8`, a gentle conversation prompt on the face when there is a hook (Later).
- `CARD-7`, ordering the deck by who is likely to pick up now (Later, rethink). No visual cue of a deck's length: there is no bottom.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S11**. Drawn states: Ready; After a short call: Called Kai; Log a connection; After logging: the deck moved on; More actions menu; Call log permission off; No one in this list; All quiet for now.
- June 2026 UI kit: [`CardViewScreen.jsx`](../../design/ui_kits/mobile_app/CardViewScreen.jsx). Drag to swipe with tilt; no named Later and Sooner, no last note, a next-card peek the app does not have. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** the Call button, the only control that dials (CARD-01, rules.md Design 6).
- **Shared parts** (`ui/components/`): `Avatar`, `OrbitButton`, `LogConnectionSheet`, `StatStrip` (the three stats, shared with Contact detail since 2026-12-30), `OrbitDropdownMenu`, `OrbitInlineNotice`, `InfoTip`, `OrbitSnackbarHost`, `PhIcon`. Screen-local: the swipe frame ([`CardSwipeFrame.kt`](../../android/app/src/main/java/app/orbit/ui/screens/card/CardSwipeFrame.kt)).
- **Gallery previews:** `CardViewContentPreview`, `CardViewContentLongNamesPreview`, `CardViewContentNeverCalledPreview`, `CardViewContentNoMembersPreview`, `CardViewContentSmartNoMembersPreview`, `CardViewContentNothingEligiblePreview`, `CardViewContentCallLogDeniedPreview`, `CardViewContentLoadingPreview`, `CardViewContentErrorPreview`, `CardViewContentBadLinkPreview`, `NotEnoughCallsPanelPreview`, `CardSwipeFramePreview`.

## Open design work

- **Re-render the card.** The render still shows the list chip and the hour chip that went on 2026-10-08.
- **Render the open menu** so the June capture can go. No preview draws it today.
- `CARD-4` (Next), `CARD-8` (Later), `CARD-7` (Later, rethink).
