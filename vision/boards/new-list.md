# New list: design board

**Screen:** S33 · Lists · `lists/new`
**Page view:** [new-list.md](../../features/page-views/new-list.md)
**Vision:** [08-create-list](../08-create-list/08-create-list.md)
**Code:** [`screens/lists/newlist/NewListScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/newlist/NewListScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../08-create-list/actual-new-list-sheet.png" width="260" alt="The retired New list sheet: Choose a template over a grid of six templates and a name field" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`CreateListBottomSheetLightPreview`). **This screen is retired.** On 2026-10-07 the template sheet gave way to New list, one decision a step (LIST-28), and the sheet's code is gone.*

**There is no picture of the step-by-step New list.** What it shows (the page view is canonical): "New list" and "Step 1 of 4" over "How do you want to start?", with Start from blank, then Inner orbit, Family and Drifted, each tinted a step along one ramp (warmest for the most often), then "Recently added, not called" under "Smart list" (LIST-29); the chosen tile is outlined in ink with a check. Then Name your list, How often (the number wheel, ADR 0011) and Add people.

## Where it's going

- `CREATE-2`, "from a moment" templates such as Reconnect or New in town (Later). These would be new tiles on step 1.
- `CREATE-3`, make the link between template and name obvious (Next). Written against the sheet; the steps still fill the name from the template, so the question carries over to step 2.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S33**. Drawn states: Step 1: How do you want to start?; Step 1: a template chosen; Step 2: Name your list; Step 3: How often; Step 3 of 3: the list that fills itself; Step 4: nobody chosen yet; Step 4: three people chosen; Create writing: held still; Discard this list?.
- June 2026 UI kit: [`OnboardingCreateListScreen.jsx`](../../design/ui_kits/mobile_app/OnboardingCreateListScreen.jsx). The June template picker, the ancestor of step 1. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** the footer's main button: "Next", "Create list" or "Add people".
- **Shared parts** (`ui/components/`): `OrbitButton`, `OrbitTextField`, `IntervalDaysPicker` (the number wheel, built on `OrbitWheelPicker`), `OrbitSnackbarHost`, `CurtainMask`. Screen-local: step 1's tiles ([`NewListStartWith.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/newlist/NewListStartWith.kt)); the tints come from `rhythmTemplateTints` (`theme/RhythmTints.kt`).
- **Gallery previews:** `NewListStartWithPreview`, `NewListStartWithChosenPreview`, `NewListStartWithSmartPreview`, `NewListStartWithDiscardPreview`, `NewListNamePreview`, `NewListNameBlankPreview`, `NewListNameCurtainPreview`, `NewListHowOftenPreview`, `NewListHowOftenSmartPreview`, `NewListPeopleEmptyPreview`, `NewListPeoplePreview`, `NewListPeopleCurtainPreview`, `NewListCreatingPreview`, `NewListDiscardPreview`.

## Open design work

- **Replace the retired render.** `NewListStartWithChosenPreview` and `NewListHowOftenPreview` would show the two steps that carry the design; the old sheet picture can then leave `vision/08-create-list/`, or stay captioned as history.
- `CREATE-3` (Next): recheck against the steps. `CREATE-2` (Later).
