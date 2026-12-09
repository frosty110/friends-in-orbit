# List settings: design board

**Screen:** S31 · Lists · `lists/{listId}/config`
**Page view:** [list-config.md](../../features/page-views/list-config.md)
**Vision:** [07-list-config](../07-list-config/07-list-config.md)
**Code:** [`screens/lists/ListConfigScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/ListConfigScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../07-list-config/actual-list-config-cadence.png" width="200" alt="List settings render, top: a Name field, Rhythm radio rows and the How often slider" />
<img src="../07-list-config/actual-list-config-schedule.png" width="200" alt="List settings render, the nudge schedule: seven day circles and a 10am time row" />
<img src="../07-list-config/actual-list-config-members.png" width="200" alt="List settings render, the members: three people and Add people" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`ListConfigContentPreview`, cropped in three).*

Drift since the render (this is the most changed screen on any board):
- 2026-10-07: the title is the rename control (LIST-26); the Name field and the Rhythm section are gone; "How often" applies to every list (LIST-30); "Add people" sits in the People header (LIST-27).
- 2026-10-08: How often is a number wheel, not a slider (ADR 0011); Time of day is gone and "When to nudge" alone sets the days and times (LIST-25). With nudges off, the line reads "Nudges paused" and the pill under it is gone.

So the first picture shows two sections and a control the screen no longer has. Before and after: [List settings](../before-after/README.md#list-settings).

## Where it's going

- `CONFIG-1`, one plain-language summary at the top: "You'll see each person about every 2 days, with a nudge on weekdays at 10am." (Now).
- `CONFIG-2`, tuck When to nudge behind an Advanced reveal for a first list (Next).
- `CONFIG-4`, a live preview of who the settings would surface (Later).
- `CONFIG-5`, room for the short end of the interval scale (Next). Written against the slider; the wheel may have answered it, which is worth checking before anyone designs it again.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S31**. Drawn states: Regular list; Renaming from the title; A Late night list (every 3 days); Time picker; Time picker, typing; Smart list; Make this a regular list?.
- June 2026 UI kit: [`ListConfigScreen.jsx`](../../design/ui_kits/mobile_app/ListConfigScreen.jsx). Rule templates, an interval and active hours: three ideas the app has since dropped or folded. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Done" in the app bar (LIST-21). Day toggles, switches and wheels use ink or the soft tint.
- **Shared parts** (`ui/components/`): `OrbitSwitch`, `OrbitTextField`, `SectionLabel`, `IntervalDaysPicker`, `OrbitWheelPicker`, `CurtainMask`. Screen-local: the shared body ([`ListConfigBody.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/ListConfigBody.kt), also used by Make your first list), [`NudgeScheduleSection.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/NudgeScheduleSection.kt), [`SmartRuleEditor.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/SmartRuleEditor.kt), [`MembersPreview.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/MembersPreview.kt), [`TimePickerDialogOrbit.kt`](../../android/app/src/main/java/app/orbit/ui/screens/lists/TimePickerDialogOrbit.kt).
- **Gallery previews:** `ListConfigContentPreview`, `ListConfigScreenStaticReadyLightPreview`, `ListConfigScreenStaticLateNightPreview`, `ListConfigScreenSmartReadyDarkPreview`, `ListConfigRenamingPreview`, `ListConfigNudgesPausedPreview`, `ListConfigNoRhythmPreview`, `ListConfigNotFoundPreview`, `ListConfigErrorPreview`, plus the nudge schedule, smart rule, members and convert dialog previews.

## Open design work

- **Re-render first.** No design review of this screen should start from the current pictures.
- `CONFIG-1` (Now), `CONFIG-2` (Next), `CONFIG-5` (Next, may be answered), `CONFIG-4` (Later).
