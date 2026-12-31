# Design principles

**Status:** active
**Last reviewed:** 2026-12-17
**Canonical for:** how a screen should feel and what to check before calling it done, where the tokens, components and rules leave a choice open
**Ground truth:** enforced by review, with the checks named under each principle

[`rules.md`](rules.md) says what code must do, [`voice.md`](voice.md) how words read, and
[`DESIGN.md`](../../DESIGN.md) where each token and component lives. This file is the layer above
them: the principles a screen follows when the components allow more than one answer, so the
choice goes the same way every time. The [UX rubric](../../vision/ux-rubric.md) scores the result.

They were extracted on 2026-12-17, at the owner's request, from the design principles of two of
the owner's other products. Only the principles came over; their tokens,
components and looks did not. Each principle below says what it means in Orbit and names a place
in this app where it was applied, so it can be checked against something real.

---

## The principles

Each one has a rule, a test that takes under a minute, and an Orbit example.

### 1. Every word is a cost

**Rule.** Words compete with the one thing a screen is for: a name, a call, a choice. A label
names; it does not explain. Say a fact once per screen.

**Test.** Delete the sentence. If nobody loses something they need to act, it stays deleted.

- A sentence that describes a control ("Pick a color that feels like you" under six labelled
  swatches) goes. Settings' Appearance lost it on 2026-12-17.
- A fact that every row repeats is said once, or not at all. Call history said "from Book
  club" on every row while every row was on that list; it now names a list only when the rows
  differ in it (LOG-06).
- A hint for a gesture that cannot happen goes until it can: Lists says "Press and hold a list to move it" only
  once there are two lists (LIST-33).
- Helper text is one line, and only where a control is genuinely ambiguous.

### 2. One thing to look at first

**Rule.** A screen answers one question and offers one primary action
([rules.md Design 5](rules.md)). Everything else steps back.

**Test.** Blur the screen. The first thing you can still make out is the answer or the primary
action.

- Colour is a budget: the accent once, tints only for a selection, status colour only for status.
- Emphasis comes from position and weight before size. A disclosure is never larger than the
  things it sits under: Lists' "Archived" header was the largest text on its screen until
  2026-12-17.

### 3. Calm hierarchy

**Rule.** At most three levels of text in a group (title, body, meta), and no more than four type
sizes on a screen. Space inside a group is smaller than the space between groups.

**Test.** Imagine every border gone. The groups still read as groups.

- Group with space first, a line second and a box last. No card inside a card: inside a card, a
  tinted well with no shadow and no border (Card view's "Usually answers") is the most a group gets.
- A button that acts on a group sits inside that group's spacing (`spacing.x3`), not the spacing
  between groups (`spacing.x6`). Better still, the group's own line is the control: Contact
  detail's lists line opens Add to lists (CONTACT-11; a full-width button under it until 2026-12-30).
- Spare height is shared out, not pooled. Card view's face spreads into three tiers (who, when
  they answer, the numbers) instead of leaving a blank third under the pattern (CARD-12).

### 4. One look per pattern

**Rule.** The same kind of thing looks the same everywhere. When a pattern changes, it changes in
the one component that draws it, so every screen changes together.

**Test.** Put two screens that show the same kind of thing side by side. Nothing differs that
does not mean something.

- Settings had five private copies of its row; three led with an icon (18 and 20dp), and the
  rest did not. They are one `SettingsNavRow` now, and no row leads with an icon (SET-15).
- Contact detail's section headings ("On these lists", "Stats", "Notes", "Custom schedule",
  "Recent calls") are all `SectionLabel`; Notes alone wore a pencil.
- The same call reads the same way on every screen: "Incoming · 11 min" on a person's page and in
  Call history (LOG-06).
- One family of abbreviations for a length: "45 sec", "14 min", "1 hr 5 min". A log once showed
  "1h 13m" beside "25 min".
- The same stat has one value everywhere. An average length is stated from three measured calls
  on the card and on the person's page alike (`statedAvgLength`, CONTACT-02); the card once said
  "6 min" where the page said "Not enough calls yet", and "Not enough calls yet" for a total the
  page counted as 0.

### 5. Show what a choice means before it is made

**Rule.** Keep the current state visible, and say beside a control what changes when it moves,
in everyday words. Supporting detail goes behind a disclosure.

**Test.** Cover the rest of the screen. From the control and its line alone, can someone predict
the result?

- "How often" says what the rhythm asks of the whole list: "That's about 9 calls a day" for 64
  people every week (LIST-31). Before, a wheel set to "every day" over 64 people put all 64 "Up
  now" in Browse, and nothing on screen said why.
- Name the outcome. A button's verb says what happens next ("Add to lists", "Make it regular"),
  never "OK" or "Submit".

### 6. Give each thing one home

**Rule.** Group things the way people think of them. A control lives beside the thing it
changes; a setting has one place.

**Test.** For each control, ask "what does this change?" The answer is the thing right next to it.

- Changing the lists starts from "On these lists", not from under the stats (CONTACT-11).
- A switch and the settings it governs share a card: "Send nudges" and "When to nudge" were two
  cards under two headings, and are one "Nudges" card now (LIST-32).
- LIST-25 is the precedent: two sections deciding one nudge time became one.

### 7. Every row earns its height

**Rule.** Compact and tidy reads as more finished than loose. A row that holds only a lone label,
an empty disclosure or a count of zero is merged away or left out.

**Test.** For each row: if it vanished, would anyone miss it right now?

- "Archived (0)" is not drawn; the header appears when something is archived (LIST-33).
- An icon sits beside its title on one row (the media object), never on a row of its own, except
  for the one centred icon an empty state or onboarding step is about.

### 8. Real data, every state

**Rule.** Design loading, empty, error and the longest real content before the happy path, with
data the app can actually produce.

**Test.** Could this exact screen appear for a real person on their first day, or their
three-hundredth?

- Real phone books are messy: "Mia (Work)", "(Big) Theo", "Leo, Ines & Sam". Initials skip
  punctuation, so they read "MW" and "BT", not "M(" and "(B" (`avatarInitials`).
- A label never breaks mid-word: "Wallpaper" under its swatch wrapped to "Wallpap / er" in a
  fixed 56dp cell, and the cell now grows to its word.
- A number there isn't the history to state says so in words ("Not enough calls yet"), never a
  dash or a zero standing in for it. A count that is zero is a fact, and says 0.

### 9. Familiar or better

**Rule.** A screen should feel at least as finished as the everyday apps people already trust.

**Test.** Before calling a screen done, put it beside how a well-known app lays out the same thing
(the phone's own contacts, call log or settings), in light and dark, at 360dp and at 200% text.
Anything that looks less finished is a finding.

- Settings rows follow the phone's own settings: a title, a grey line under it, a caret when the
  row opens something, and no icon that only repeats the title (SET-15).

---

## Mistakes machine-made screens keep making

The tells to look for in a review. Add a row when a review finds a new one.

| Mistake | The tell | Instead |
|---|---|---|
| Explaining the screen on the screen | A sentence that describes the control it sits under | Delete it |
| Saying it twice | One fact on every row, or one stat with two values on two screens | Say it once, from one definition |
| A control that can do nothing | A reorder hint with one list; "Archived (0)" | Draw it when it can act |
| Seasoning on everything | An icon on some rows of a group and not others; tints with no meaning | One treatment, one meaning |
| A disclosure shouting | A collapsed header larger than the content around it | Body weight, under the content |
| Designing for tidy data | Initials, names and labels tested only with "Kai Nakamura" | Test with the owner's real phone book shapes |
| Advice the state cannot use | A setting whose effect only shows on another screen | Say the effect beside the control |

## The review pass

Run it on every screen a change touches, before landing it.

1. **Words.** Read every string aloud and cut what principle 1 cuts.
2. **Focus.** Blur test: one focal point, one accent.
3. **Groups.** Borders off in your head: the groups hold, and no card sits in a card.
4. **Patterns.** Every element matches its twin on the other screens.
5. **Choices.** Every control says what it changes, where it is.
6. **States.** Loading, empty, error and longest-content exist (THEME-05's previews).
7. **Room.** 360dp, 200% text, light and dark: nothing clips, wraps mid-word or overlaps.
