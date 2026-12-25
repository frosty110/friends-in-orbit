# Rules

**Status:** active
**Last reviewed:** 2026-12-25 (Platforms section added for the planned iPhone app; no rule changed). Before that, 2026-10-08 (Design 9 added: no badges, at the owner's word "We should just omit badges in general"; later that day the app icon joined it, with no launcher dot or number, NOTIF-17)
**Canonical for:** the numbered engineering rules cited from source comments

---

Source comments across the app cite this file by number — `rules.md §Design 3`,
`rules.md Code 4`. Those citations are load-bearing: a reader who hits one needs
to land on the rule it names. **Rule numbers are permanent. Never renumber a
rule** — retire it in place (strike it, keep the number) and add a new one at the
end.

This file holds rules that apply to *all* work. Product requirements are
different: they are per-feature and carry their own IDs (`PICK-05`, `ARCH-02`);
see [Citing conventions](#citing-conventions) below.

> **Provenance.** This file was reconstructed on 2026-08-15 after the original
> was lost — the code cited it for months with nothing to resolve to. Rules
> marked **[pinned]** have their numbers fixed by existing citations in source
> and are quoted from the behaviour those call sites actually implement. The
> rest were re-derived from [`design/README.md`](../../design/README.md)
> §"Visual foundations" and from conventions the code states about itself. If
> you have the original and a number disagrees, the original wins — open a PR.

---

## Platforms

Every rule here binds both apps: the Android app in `android/` and the iPhone
app planned in [`ios/`](../../ios/README.md). The rules are worded in Android's
terms because that app came first. What a rule protects is the same on both
platforms; only the mechanism differs. The iOS column below is the starting
point for the iPhone app, written before any Swift exists. Confirm or correct a
row when the first iOS code that relies on it lands, in the same PR, and never
by renumbering a rule.

| Rule | Android | iOS (planned) |
|---|---|---|
| Design 1 | `OrbitTheme.colors / spacing / shapes / type / motion` | One theme read through the SwiftUI environment. Both themes copy their values from `design/colors_and_type.css`. |
| Design 2 | 16sp body, font scale to 200% | 16pt body that scales with Dynamic Type, through the accessibility sizes |
| Design 3 | 48×48dp | 48×48pt. That is above Apple's 44pt minimum, so one number serves both apps. |
| Design 7 | `contentDescription`, what TalkBack reads | `accessibilityLabel`, what VoiceOver reads |
| Design 9 | No badge component, `setShowBadge(false)` on every channel | No `.badge`, never ask for badge permission, never set the icon's count |
| Code 2 | `LazyColumn` / `LazyRow` item `key` | `ForEach` over a stable domain `id`, never indices |
| Code 4 | Timber, `OrbitDebugTree`, no tree in release | `os.Logger` only outside `UI/`, `Domain/`, `Data/`, `Nav/`; the same three layers apply |
| Code 5 | Rethrow `CancellationException` | Rethrow `CancellationError`; never swallow a cancelled `Task` |
| Code 6 | `@ApplicationScope` | Work owned by an app-lifetime object, not a view's `.task` |
| Code 7 | One owner in the composable | One `@State` owner in the view, one writer |
| ARCH-02 | One `@Immutable` UiState via `stateIn(WhileSubscribed(5_000L))` | One observable state value per screen, owned by its model |
| ARCH-04 | `ContextCompat.checkSelfPermission`, refreshed on `ON_RESUME` | The framework's authorization status, read directly, refreshed when the scene becomes active |

`scripts/check-conventions.py` already applies rule citations, Code 4's
call-site layer, requirement IDs and Design 9 to Swift files under `ios/`.

---

## Design

**Design 1 — Tokens only.** Read every colour, space, radius, type style and
duration through `OrbitTheme.colors / spacing / shapes / type / motion`. No
hardcoded hex, `.dp` literals for spacing, or `.sp` literals for type in screen
code. The theme layer is the single resolution point — 562 call sites don't know
which theme is active, and that is what makes themes swappable. See
[`DESIGN.md`](../../DESIGN.md).

**Design 2 — Body text never below 16sp**, and layouts survive system font
scaling to 200%. Prefer `heightIn(min = …)` over a fixed `height` on anything
containing text.

**Design 3 — 48×48dp minimum tap target.** [pinned]
Every interactive element, including quiet ones (a "show ignored" toggle is
still a tap target). Use `Modifier.defaultMinSize(minHeight = OrbitTheme.spacing.tapMin)`.
Where a control genuinely cannot meet the floor — the alphabet fast-scroll rail
is the one accepted case — say so in a comment at the call site and explain why
the gesture is still reliable.

**Design 4 — Contrast is a gate, not a hope.** 4.5:1 for every piece of text,
whatever its size or role: body, secondary and subtle text (`fg`, `fgMuted`,
`fgSubtle`) on every neutral surface, a button label on its fill at rest and
pressed (`accentFg` on `accent` / `accentPress`), the accent used as text, green
status text (`positiveText`, never `positive`), destructive labels, and a
snackbar's text and action on its inverse bar. 3:1 for UI parts that are not
text: the accent against the surface, the outline that marks a text field,
checkbox or unchecked switch. Primary text (`fg`) also clears 7:1 on `bg` and
`surface` (WCAG AAA 1.4.6, UX rubric decision 1). `ThemeContrastTest` fails the build if any curated
theme, the Wallpaper theme at any hue, or the accent dial at any hue misses one
of these in either mode. A new theme ships only when that test passes.
(Tightened 2026-10-05: button labels were held to 3:1, which let white on Warm's
terracotta ship at 3.88:1, and `fgSubtle` was not checked at all. See
[`vision/ux-rubric.md`](../../vision/ux-rubric.md) gate G2.)

**Design 5 — One accent element per screen.** [pinned]
Terracotta (`colors.accent`) is the action tier and is spent once per screen — on
the single thing you most want tapped. Cluster-tier surfaces (selected rows,
active chips) use `colors.accentTint`, never `colors.accent`. If a screen wants a
second accent element, one of them isn't the primary action.

**Design 6 — One accent call action per screen.** A screen has at most one
call control in the accent (Card view's Call button, Contact detail's Call). A
screen that lists people (Browse, Search) may also carry a quiet, muted,
labelled dial button on each person (Home's "Next up" row had one until
2026-10-08, when the owner asked for it to go, HOME-9),
because dialing from a list is the shortest path to the app's job; no other
surface repeats the phone icon. Iconography is Phosphor Regular, 1.5px
stroke, drawn via `PhIcon` from the VectorDrawables in `res/drawable/ph_*.xml`
(generated by `android/scripts/phosphor_to_vector.py`). (Amended 2026-10-05 from
"one phone icon per screen, maximum", UX rubric decision 9.)

**Design 7 — Every interactive element carries a `contentDescription`.**
Decorative images pass `null` deliberately.

**Design 8 — Motion stays calm.** 250–350ms (`motion.durBase` / `motion.durSlow`),
`easeOut` for entrances, `easeInOut` for layout shifts. No spring overshoot above
5%, no infinite animation, no motion on idle surfaces (CORE-09). Screen changes
use the graph-wide `OrbitNavMotion` (a short directional slide and fade), never
Navigation's 700ms default. When the user has turned animations off
(`LocalReducedMotion`, read from the system's animator duration scale), every
transition and decorative animation becomes an instant change (WCAG 2.3.3).
Press feedback is the theme's quiet overlay (`OrbitPressIndication`), not ripple.

**Design 9: No badges.** Nothing tags a row, card, title, avatar, icon or the app
icon with a small marker of status, category, count or recommendation: no
read-only chip or pill, no count bubble, no status dot, no corner tag, no
launcher dot or number (NOTIF-17), and no glyph whose only job is to name a
category. If the user needs the fact, say it in words on a line
the screen already has ("Ignored · Never called", "Every 14 days · 12 people").
If the screen already says it (the app bar, a heading, a control's state),
leave it out. A chip shape is for a control only (`OrbitFilterChip`).
Controls, selection marks, sentences and text lines, headings, avatars and the
rhythm strip's own marks are not badges. There is no badge component to reuse,
and `scripts/check-conventions.py` check G fails a build that brings one back.
Added 2026-10-08 at the owner's word, "We should just omit badges in general",
after Home's due counts (HOME-2), the card's idle hints (CARD-09), its drag
chips (CARD-08), its answer chip (CARD-04) and the Lists "Smart list" chip
(LIST-07) had been removed one at a time.

---

## Code

**Code 1 — Comments explain *why*, not *what*.** The diff already shows what
changed. A comment earns its place by recording the reason a non-obvious choice
was made — the constraint, the bug it prevents, the alternative rejected. Match
the density of the surrounding file.

**Code 2 — Every `LazyColumn` / `LazyRow` item carries a stable `key`.** Use the
domain id (`key = { it.contactId }`), never the list index. Sticky headers need
unique keys too — a folded letter can produce two runs of the same letter.

**Code 3 — No silent fallbacks.** A write that fails, or a dispatch that
short-circuits, surfaces to the user ("Couldn't save that") rather than exiting
quietly. A code path that *cannot* happen gets a loud guard, not a shrug.

**Code 4 — PII never reaches a log line.** [pinned]
Contact names, phone numbers, note bodies and list names are PII. Three layers
enforce this and all three are required (CALL-07):
1. **Call-site discipline** — files holding contact data (ViewModels, screens,
   mappers) make no logging calls at all.
2. **Tree-layer scrubbing** — `OrbitDebugTree` routes every line through
   `PiiSanitizer.scrub`. Call-site discipline alone is not sufficient.
3. **Release silence** — no Timber tree is planted in release builds, so
   `Timber.d(...)` is a no-op.

Infrastructure (workers, schedulers, observers) may log *structured, non-PII*
events — `Timber.tag(TAG).d("gate_dnd_blocking list=%d", listId)`. An id is fine;
a name is not.

**Code 5 — `CancellationException` is rethrown, never swallowed.** A
`catch (t: Throwable)` around suspending work rethrows cancellation before
handling anything else, or it breaks structured concurrency.

**Code 6 — Work that must outlive the screen runs on `@ApplicationScope`.**
A commit that navigates away, a write whose confirmation must survive the pop —
`viewModelScope` cancels those mid-flight. Screen-scoped reads stay on
`viewModelScope`.

**Code 7 — Screen-local UI state has exactly one owner.** Text fields, sheets and
expansion state live in the composable, hoisted high enough to outlive any
conditional branch that renders them, with a single writer. State that flows down
to a ViewModel flows *one way* and is never read back up into the control. Two
writers for one value is the bug, every time — see the search-box note in
`ContactPickerScreen.kt`.

---

## Architecture invariants

These carry `ARCH-` requirement IDs because source cites them that way.

**ARCH-02 — One state contract per screen, config-change survivable.** Each
screen exposes a single `@Immutable` UiState (a `data class`, or a sealed
interface whose every variant is `@Immutable`), published as
`StateFlow` via `combine(...).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), initial)`.
The 5-second window is what carries state across rotation and dark-mode toggle
without recomputing the upstream. Derived values are computed once at
construction, not in a `get()` the screen reads four times per composition.

**ARCH-04 — Permission state is read directly, with no indirection seam.**
`ContextCompat.checkSelfPermission` against the `@ApplicationContext`, refreshed
on `ON_RESUME` and after the permission launcher resolves. No `PermissionSource`
interface, no Hilt binding, no test seam — this is a deliberate, repeated choice,
not an omission to "fix".

---

## Citing conventions

Cite a rule when a reader would otherwise be tempted to "simplify" the code back
into the bug. Two citation forms, and they resolve to different places:

| Form | Means | Resolves to |
|---|---|---|
| `rules.md §Design 3`, `rules.md Code 4` | A global rule | This file |
| `PICK-05`, `BROWSE-06`, `ARCH-02` | A product/architecture requirement | The owning feature spec under [`features/`](../INDEX.md) |
| `Pitfall 3`, `RESEARCH §Pitfall 2` | A hazard found during that feature's research | That feature's research notes |

The example IDs in this file are real, defined ones on purpose.
`scripts/check-conventions.py` treats any `PREFIX-NN` that appears in a Markdown
file under `features/` as defined, so an invented example here would count as
a definition and hide a dangling citation from the ratchet. Until 2026-10-05
the examples were two IDs the picker's code cites (a `PICK-` one for "Select
all matching" and an `ONB-` one for its sort mode) that no spec defined; the
example alone kept them out of the debt count, and the 2026-10-05 lists and
picker work defines them in their specs. Excluding this file from the checker
is not the fix: it legitimately defines `ARCH-02` and `ARCH-04` above.

Adding a requirement ID means adding it to the owning feature's spec in the same
PR. An ID that exists only in a code comment is a dangling citation — the next
reader cannot tell whether the constraint is real.

`scripts/check-conventions.py` checks these; see
[the development cycle](development-cycle.md#verify) for how it runs.

---

## Known documentation debt

Recorded honestly so nobody mistakes silence for "no rule here". These are
tracked by the checker, which ratchets: the counts may fall, never rise.

- **Requirement-ID registry is incomplete.** As of 2026-08-15 the code cites
  **119 distinct IDs across 23 prefixes** (`ONB`, `CONTACT`, `NOTE`, `WIDGET`,
  `LIST`, `IGNORE`, …) that no spec defines. `ARCH-02`, `ARCH-04`, `CALL-07` and
  `CORE-09` are documented here or in feature specs; the rest are not. The
  checker ratchets this number, so it can only fall. Retire the debt
  opportunistically: when you touch a feature, define the IDs that feature's code
  already cites, then run `--update-baseline` in the same PR.
- **Per-feature research notes are missing.** `Pitfall N` citations refer to
  research documents that were never committed. Their content survives only in
  the code comments that cite them — do not invent a replacement; when a pitfall's
  substance is recoverable from the call site, write it into the feature spec and
  update the citation.
- **`.claude/knowledge/` is not in the repo.** [`DESIGN.md`](../../DESIGN.md)
  cited it for token governance; that pointer now goes to this file and
  `design/README.md` instead.
