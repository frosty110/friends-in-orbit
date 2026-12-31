# Orbit — Design System Map

> One page. This file is the **map**, not the source. It answers "where does each design decision live?" and "how do user-selectable themes work?" — then points you at the authoritative file. When two sources disagree, the priority order below decides.

Orbit is warm, quiet, unhurried. The design language: a calm neutral surface (warm cream / warm charcoal) with **one** warm accent doing the emotional work. Users can now pick a personality theme and fine-tune the accent — but the calm surface and the accessibility floor never move. See `design/README.md` §"Visual foundations" for the full rationale and voice.

---

## Sources of truth (priority order)

| What | Lives in | Authority |
|---|---|---|
| **Token values** (color/type/shape/spacing/elevation/motion) | `design/colors_and_type.css` | Canonical design definitions |
| **What the app renders** | `android/app/src/main/java/app/orbit/ui/theme/*.kt` | Ground truth at runtime (Android). The planned iPhone app copies the same CSS values into its own theme; see [`ios/README.md`](ios/README.md). |
| **Numbered design rules** (tap targets, accent budget, motion, no badges) | [`features/_foundations/rules.md`](features/_foundations/rules.md) §Design | The rules source comments cite |
| **Rationale / voice / layout rules** | `design/README.md` §"Visual foundations" | Why the system is the way it is |
| **Design principles and the review pass** | [`features/_foundations/design-principles.md`](features/_foundations/design-principles.md) | How to choose where the tokens and rules leave a choice open, and what to check before a screen is done |
| **Handoff prototypes** (HTML/CSS from Claude Design) | `design/HANDOFF_README.md` + `design/preview/` | Reference only — not production |

When Kotlin and CSS disagree: either the CSS was updated and Kotlin must catch up, or the CSS is stale. Resolve in a single commit; never leave them divergent.

---

## The theme layer (the Kotlin files)

Every screen reads color through `OrbitTheme.colors.X` and tonal families through `OrbitTheme.tones.X` — **562 call sites, none of which know which theme is active**. The palette is resolved at exactly one point, so themes are swapped centrally:

```
ThemeSettings (themeId, darkMode, accentHue)   + wallpaper hue (Wallpaper theme only)
        │  OrbitThemes.resolve(settings, isDark, deviceHue)
        ▼
ResolvedTheme(colors, tones) ──provided──▶ LocalOrbitColors / LocalOrbitTones ──▶ every screen
```

| File | Responsibility |
|---|---|
| `Color.kt` | `OrbitPrimitives` (raw hex) + `OrbitColors` semantic slots + base `LightColors`/`DarkColors` |
| `Tones.kt` | `OrbitTones` (avatar / rhythm / heat ramp / Home A-B) + `deriveOrbitTones` |
| `ThemeRegistry.kt` | `OrbitThemeId`, `OrbitDarkMode`, `ThemeSettings`, the 5 curated themes + Wallpaper, `OrbitThemes.resolve` |
| `DeviceAccent.kt` | `deviceAccentHue(context)`: the wallpaper's accent hue for the Wallpaper theme |
| `ColorMath.kt` | HSL ⇆ RGB, WCAG contrast, contrast-safe `accentForHue` (the accent dial) |
| `Theme.kt` | `OrbitTheme { }` composable: resolves + provides the CompositionLocals, maps every Material 3 colour, type and shape slot to Orbit tokens, installs the press indication and `LocalReducedMotion` |
| `PressIndication.kt` | `OrbitPressIndication`: the quiet press / hover / focus overlay every clickable gets instead of ripple |
| `Type.kt` `Shape.kt` `Spacing.kt` `Motion.kt` `Elevation.kt` | Non-color tokens (theme-independent) |
| `WidgetColors.kt` `WidgetTheme.kt` | Glance widget theming — `orbitWidgetColorProviders(settings)` |
| `ThemeSettingsSnapshot.kt` | The appearance choice read once, for surfaces drawn outside the app's composition (widgets, a nudge's face) |

## How theming works (2026-06-22)

- **Curated packs, Wallpaper, and an accent dial.** Five curated themes: **Warm** (terracotta, the original identity), **Cool**, **Forest**, **Plum** (generated from a hue via the contrast-safe generator), and **Mono** (authored neutral). A sixth, **Wallpaper** (stored as `device`, added 2026-10-05), takes only the *hue* of the wallpaper's Material You accent and runs it through the same generator, so it feels native on Android 12+ and still cannot fail contrast; a grey wallpaper falls back to Warm's hue.
- **Neutrals are shared.** Themes differ only in their **accent family** + **five tonal "personality hues"**; the cream/charcoal surfaces stay constant. This is deliberate — it keeps the app calm and on-brand and makes a new theme ~23 colors to author (or one hue to generate).
- **Tones derive.** Avatar palettes, rhythm bars, the heat ramp, and the Home A/B cards all derive from a theme's accent + personality hues (`deriveOrbitTones`), so they track the chosen accent instead of being locked to terracotta.
- **The accent dial is unbreakable.** `accentForHue` moves lightness until the accent clears 4.5:1 both as a button fill under its label and as text on the page: darker with a white label in light mode, lighter with a warm-ink label in dark mode. A user can never select an inaccessible primary. When the dial is set, the accent-derived tonal surfaces regenerate to track it.
- **Persistence + live apply.** `AppPrefs` stores `color_theme` / `dark_mode` / `accent_hue` (raw primitives — no UI dependency in the data layer). `AppViewModel` maps them to a `ThemeSettings` StateFlow; the splash holds until it loads (no flash) and the whole app retints live on change. `MainActivity` passes it to `OrbitTheme`.
- **Widgets follow.** Both home-screen widgets build their Glance colors from the chosen theme; Settings changes trigger `WidgetUpdateScheduler`. Every widget colour is a day and night pair, so a widget follows the phone into dark mode without a redraw, and the widgets and a nudge's large icon draw the app's own avatar (`avatarInitials`, `OrbitTones.avatarPalette`; `features/widgets/README.md`, WIDGET-11).
- **Accessibility is a gate, not a hope.** `ThemeContrastTest` fails the build if any text token misses 4.5:1 on a surface it sits on (button labels, subtle text and the Home card's tinted band and wash included), any UI part misses 3:1, a snackbar's action misses 4.5:1 on its inverse bar, or the dial or Wallpaper theme can generate an inaccessible accent for any hue. The card's band is derived from the accent tint so it can carry text for any hue (`accentListTone` in `Tones.kt`); the raw tint could not. See `rules.md` §Design 4.
- **Material parts look like Orbit.** `OrbitTheme` maps every Material 3 colour slot (menus, snackbars, dialogs, sheets, the time picker, checkboxes, chips, text fields), sets Material's type scale in Inter and its shape scale to Orbit's radii. Before 2026-10-05 only ten colour slots were mapped and the rest showed default lavender.
- **Press, not ripple.** `OrbitPressIndication` is the default indication: a quiet overlay in the foreground colour (10% pressed, 4% hovered) plus a 2dp outline under keyboard focus.
- **Motion.** Screen changes slide a short way in the direction of travel over 250 to 350ms (`nav/NavMotion.kt`); predictive back is on. With the system's animations turned off, `LocalReducedMotion` makes every transition instant.
- **System bars follow the in-app choice.** `MainActivity` sets status and navigation bar icon colours from the resolved light or dark mode, and tells the system (`UiModeManager.setApplicationNightMode`) so the splash screen matches next launch.

### Adding a theme

1. Add an `OrbitThemeId` entry.
2. Either call `generatedDef(id, hue)` (easiest) or author an `OrbitThemeDef` (accent family + 5 tonal triples, light + dark).
3. Add it to `OrbitThemes.all`.
4. Run `ThemeContrastTest` — it must pass before the theme ships.

### Why Wallpaper takes only the hue

Material You's dynamic schemes repaint every surface. Orbit's calm comes from its constant cream and charcoal, and its accessibility promise from the generator, so the Wallpaper theme borrows the one thing that makes a phone feel like *yours* (the hue) and keeps everything else.

---

## Shared components that carry the rules (2026-10-05, completed 2026-10-06)

Reach for these before building a one-off; each exists because one-offs drifted. The table is the inventory: a component in `ui/components` that is not here is not yet a rule-bearer, and a screen-local layout that does the job of one of these is the drift this table exists to stop.

There is no badge component to reach for (rules.md Design 9, 2026-10-08). The read-only `OrbitChip`, `ListContextChip` and `CountBadge` were retired: a fact one of them carried is said in words on a line the screen already has, or left out where the screen already says it. `scripts/check-conventions.py` check G fails a build that brings one back.

Two requirements sit above the table because every screen meets them, and they are what lets the preview gallery audit the components below in place (defined here on 2026-10-06; seven preview comments cited them and no spec defined them):

- **THEME-04: Every screen has a stateless `*Content` composable.** It takes the screen's UiState and its callbacks and nothing else, so a preview renders it without a ViewModel, a Hilt graph or a database; the `*Screen` composable only resolves the ViewModel, collects the state and hands over.
- **THEME-05: One preview per state.** Loading, Ready, empty, Error, NotFound and each sheet or dialog get their own `@Preview` over the `*Content` composable, so `PreviewGalleryTest`'s accessibility and curtain audits see every state a user can reach, not only the one the fixture happens to show.

| Component | Use it for | The rule it carries |
|---|---|---|
| `Avatar(name, size, photoUri)` | Every person, everywhere | Photo with initials fallback, always a circle, hidden from TalkBack (the name is beside it), initials sized in dp so they fit at 200% |
| `OrbitButton` / `OrbitIconButton` | Actions | 48dp, `Role.Button`, Primary is the screen's one accent, press overlay on every variant; disabled (`enabled = false`) dims to 40%, takes no press and is heard as disabled |
| `OrbitSwitch` | On/off rows (`onCheckedChange = null` inside a `toggleable` row) | Announced as a switch; ink when on, so toggles never spend the accent |
| `OrbitWheelPicker` | Any whole number: days, counts, percentages | A horizontal row of values that flings and snaps to the centre band; one write per gesture; a haptic tick per value; TalkBack hears one adjustable control with its value in words; landmark words under familiar values; a stored value outside the range widens it rather than being clamped (ADR 0011); `enabled = false` dims it to 40%, takes no drag, tap, key or TalkBack adjustment, and stops a fling already coasting |
| `IntervalDaysPicker` | The keep-in-touch interval (List settings, New list, Contact detail) | "Aim for every 14 days" over the day wheel, 1 to 60 days; one composable so the two screens cannot drift |
| `OrbitSlider` | Continuous values only (the accent hue) | Ink track, round thumb, and a `valueDescription` TalkBack reads in words. Not for whole numbers: those use the wheel |
| `OrbitTextField` | Every boxed text field (search is `OrbitSearchField`, and the post-call note page's writing area is the page itself, ADR 0012) | Label above, inside the field's tap target and TalkBack node; `fgSubtle` outline at 3:1 over `bgSubtle`, ink ring on focus, `danger` ring and message on error; ink cursor; sentence case and Done by default; stays above the keyboard (`keepAboveKeyboard`, ADR 0012) |
| `OrbitSearchField` | Search boxes (Browse, Search, the picker) | The whole 48dp pill is the field; the placeholder is its TalkBack label while empty; clear control has its own 48dp target |
| `OrbitAppBar` | Every screen's top bar | The title is a heading and the screen's pane title, so TalkBack announces each new screen; grows for two-line titles at 200%. `titleContent` puts a control in the title's place while `title` stays the pane title: List settings' rename (LIST-26), a "Rename list, {name}" button that is still the heading and becomes a field (2026-10-07) |
| `OrbitSnackbarHost` / `OrbitSnackbar` | Every snackbar | Material's snackbar, themed, with its action (Undo) held to 48dp; the default was 40dp |
| `OrbitScreenMessage` | The one message a screen shows in place of its content: nothing here yet, nothing matches, no permission, couldn't load | Title, body and one action, Secondary unless it is the only thing to do on the screen (it never spends a second accent); an optional Ghost secondary action for a state with two honest ways forward; every error state offers Try again, every empty state the next step (rubric D6); scrolls rather than clips at 200% |
| `OrbitListSkeleton` | A list of people while it loads | A static placeholder shaped like the rows (no shimmer, Design 8) with one TalkBack "Loading" node; a screen never shows a false empty state while it waits |
| `OrbitInlineNotice` | A persistent strip above a list with one fix ("Orbit can't see your calls" / "Open settings") | `bgSubtle` row, meta text and a 48dp text action with `Role.Button`; dismiss-free, so the honest state stays until it is fixed |
| `OrbitDropdownMenu` / `OrbitMenuAction` | Every options and overflow menu | Everyday actions first in the caller's order, destructive last behind a divider in `danger`; leading icons are all-or-none within a menu; the menu dismisses itself before the action runs; a checked option for menus of choices |
| `OrbitFilterChip` | Every filter, single choice and chip-shaped menu trigger. A chip shape is always a control: nothing read-only takes it, so a list name or a status is a line of text (Design 9) | Selected fills `accentTint` and shows a check, never `accent` (Design 5); a 48dp touch target around the pill; Checkbox, RadioButton or Button semantics by role; the label never breaks mid-word at 200%, so chips live in a scrolling or flow row |
| `ImportRangeChipGroup` | How far back Orbit reads the call log, on Settings' import range row and onboarding's sync step | The four windows ("1 month" to "1 year") as `OrbitFilterChip`s with RadioButton semantics in one `selectableGroup` inside a FlowRow, so the setting announces as one radio group and wraps at 200% |
| `OrbitCheckbox` | The mark on a multi-select row | Display only: the row is the control and carries the checked state for TalkBack, so the mark has one owner (Code 7); ink with a cream tick, an outline at 3:1 |
| `PauseDurationSheet` | "Pause for how long?" wherever a pause starts (Contact detail, a Browse row, Pause all) | One sheet, not a sheet and a dialog: 1 week, 1 month and "Until you unpause", the same words as the status line and the snackbar; the title is a heading, the options one group of radio rows |
| `LogConnectionSheet` | "Log a connection" wherever it is offered (Contact detail, the card under its Call button) | One sheet and one write (`LogConnectionUseCase`), so every screen logs alike: "We connected" or "Couldn't reach them" as one tab pair, Today / Yesterday / Pick a date as radio rows, an optional note, and one Primary confirm; the caller decides who it is for before opening it and the sheet shows no name. Moved from Contact detail on 2026-10-07 when the card started logging too (CARD-10) |
| `BrowseRow` | A person in Browse and Search | `onTap = null` when the caller owns the gesture (a clickable here consumed the parent's press, which is how rows once ignored taps); a muted, labelled dial per row (Design 6); "Call {name}" and "Open details" as TalkBack actions, and a caller's own (Browse's "Move up" / "Move down") added to that one list through `extraActions`, never set on an ancestor, which would replace "Call"; for Browse's order (2026-10-07): the number at the list's edge with no row insets of its own (`leadingCell`; a grip and "Reorder {name}" until 2026-12-31, when the row itself took press and hold, BROWSE-08) and "when" opening the second line ("Up now · Last call: 3 days ago"); the card's person's row opens its second line with "On your card" instead ("On your card · Last call: 3 days ago"); paused and ignored rows sit under their "Paused" and "Ignored" headings with the name muted and no word beside it; a name wraps by word. The row marks nothing and spends no accent: the due dot, the "On your card" chip and the "Paused" word went on 2026-10-08 (Design 9) |
| `onListsLine` (`OnListsLine.kt`) | The lists a person is on, in words, on their row in Search and the Add people picker | One meta line, never chips: "On Inner orbit, Late night", and past three "On Inner orbit, Late night, Family and 2 more"; under the privacy curtain only the count, "On 2 lists" (PRIV-03); nothing when there are none, where Search says its own "Not on any list". One definition, so the two screens cannot drift (2026-10-08, Design 9) |
| `NotesWaitingStack` | Home's calls waiting for a note (HOME-14): one card ("You called Kai", "14 min · 2 hours ago", "Add a note", "Dismiss"), or a pile of two or more that opens into rows with "Dismiss all" | Stateless, the screen owns whether it shows and whether the pile is open (Code 7); spends no accent ("Add a note" is Secondary); the closed pile is one TalkBack button that says how many and "Collapsed"; each call's buttons name the person; reads the curtain itself; open and close are instant with animations off. Replaced `PostCallBanner` on 2026-10-07 |
| `StatStrip` | A person's headline stats side by side: Card view's stat row and the top of Contact detail's stats | "Last call", "Average length", "Total calls", a label over each value, in equal shares; a stat with nothing to say says so in words ("Not enough calls yet", "Never called"), never a dash, and one Orbit cannot know is left out |
| `ContactStatsPanel` | The stats under the strip on Contact detail, as label-and-value rows ("Longest gap") | The glossary's labels only; the same words, never a dash |
| `PressLength` | A row that moves on press and hold (Lists, LIST-34; Browse, BROWSE-08) | How far the finger went from where it came down (in the root's space, via the row's `coordinates`), whether it was lifted or cancelled, and how long the press in progress has been held, read from the pointer events in the Initial pass and reset on the release's Final pass; the row's click refuses a press held as long as a long press, so a hold is never also a tap, and a click with no touch (TalkBack, a keyboard) is never judged by an earlier hold |
| `PhIcon` | Every icon | Phosphor Regular only, from the generated VectorDrawables in `res/drawable/ph_*.xml`; decorative, the control that owns it carries the label (Design 7); an unknown name fails loudly instead of drawing a blank |
| `OrbitAppBarTextAction` | Done in the app bar's trailing slot (List settings) | A 48dp `Role.Button` in the accent; Done exits a screen that has already saved on every change, it never saves |
| `SectionLabel` | The small label over a group | A heading for TalkBack navigation |
| `SettingsNavRow` (`ui/screens/settings`) | Every Settings row that opens a screen, a dialog or a link | Title, an optional line under it (it wraps at large text sizes), a 48dp floor, a caret only when it opens something; no leading icon; the title goes muted when disabled. Five drifted copies became this one on 2026-12-17 (SET-15) |
| `InfoTip` | "What does this mean?" | Tappable (not long-press only), 48dp, Phosphor "info" |
| `OrbitMark` | Brand moments | Drawn from tokens, settles once, static with animations off |
| `OrbitScreen` | Every full screen | Insets (bars, cutouts, keyboard) and the 640dp content cap for wide windows |
| `LocalPrivacyCurtain`, `CurtainMask` | Any name of a person or list: text, fields, titles, TalkBack labels | Read the curtain and show "Contact" or "List"; a text field draws the mask over its buffer (`CurtainMask`) and never saves it. The gallery's curtain mode checks every preview (PRIV-03) |
| `UiText` (`ui/util`) | Text a ViewModel or worker produces | Copy lives in resources; only user data is plain |
| `formatSpan` / `formatRelative` / `formatClockTime` (`ui/util`) | Any duration or time | One wording for "time since", the phone's 12/24-hour setting |
| `comesUp` (`ui/util/ComesUp.kt`) | When someone next comes up | One set of buckets (later today, tomorrow, a weekday, a span) for the card's Log a connection snackbar (CARD-10) and All quiet line (CARD-05) and Browse's rows; each screen words them in its own strings. The card's Later and Sooner say no "when" (CARD-02, 2026-10-08) |
| `lastSpokeAt` / `isConnection` (`domain/model/LastSpoke.kt`) | When you last spoke | A call that connected or a connection logged by hand; never an attempt (no answer, a voicemail). One definition for Home's "Spoke 3 weeks ago", Card view's why line and Contact detail's "Last call", so an unanswered dial never reads as "Spoke today" anywhere (2026-11-10) |

## Known gaps

- ~~**Inter is not bundled.**~~ Resolved 2026-10-05: Inter Regular, Medium, SemiBold and Bold ship as subset `.ttf` files in `res/font/` (SIL OFL 1.1, licence in `design/fonts/OFL.txt` and the in-app licences dialog). Numbers that change or line up (stats, the timeline axis) use tabular figures.
- **Shadows** are a 2-scale Compose approximation of the CSS's 5-scale set (`orbitCardShadow` / `orbitHeroShadow`) — intentional simplification.
