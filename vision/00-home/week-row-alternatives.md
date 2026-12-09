# Home: alternate designs for the week row

> **Status:** decided 2026-12-08: option I, days as rows, without the counts, specified as HOME-15 in [`features/home/README.md`](../../features/home/README.md). Opened 2026-12-08 at the owner's ask ("come up with alternate designs for this row").
> **The row:** the 7-day rhythm strip under each Home list card, headed "See your week" with the "You" / "Them" key (HOME-7, HOME-8, HOME-13 in [`features/home/README.md`](../../features/home/README.md)).
> **Parent:** [`00-home.md`](./00-home.md). Nothing here is a requirement; an option that is chosen graduates into the feature spec under its existing HOME IDs.

---

## What the row is today

<img src="./actual-week-row-2026-12-08.png" width="420" alt="The Inner orbit card's lower half: See your week with a chevron, a You and Them key on the right, then seven day columns M to S. Monday has one tall bar with a pink rim and an orange fill. Tuesday and Thursday are a small dot. Wednesday has two short stacked bars, teal over pink, with grey and olive fills. Friday has a tall teal-rimmed grey bar, Saturday a short pink-rimmed bar, Sunday a teal-rimmed bar, and its letter S is bold in the accent colour." />

*Owner's screenshot, 2026-12-08, dark theme.*

Per day, one bar per call of 3 minutes or more. Each bar carries three things at once:

| Channel | Encodes | How |
|---|---|---|
| Height | How long the call ran | Relative to the list's busiest day, 14dp floor, 48dp column |
| Fill colour | Which person | `OrbitTones.rhythmBarForId`, five tones that repeat across a list |
| Rim colour | Who started it | 3dp pink (you) or teal (them), then a 1.5dp near-black ring |

A day is 48dp wide on a 360dp phone (12dp margins, 7 columns), so every design below has to live in a 48 x ~48dp cell, or justify taking more height.

## What the row has to say, from first principles

Strip the row back to the question a person has when their eye lands on it for under two seconds on the way to a call. From the spec and the owner's reviews, it is three questions, in this order:

1. **Have I been in touch with this list lately?** Presence. Which days had a real conversation, which were quiet.
2. **Who reached out?** Direction. Am I always the one calling, or do they call me too (HOME-8's reciprocity question).
3. **Who was it?** Identity. Already answered one tap away by the day sheet and the Week screen.

And a fourth thing it has to avoid: it must never read as a score (HOME-7's guards). No counts, no averages, no streaks, no "below the line".

Checked against those, today's row has three costs:

- **The fill spends a whole colour channel on a question it cannot answer.** Five tones repeat across a 12 person list and nothing on the card says which tone is whom, so the fill reads as decoration. It is also what forced the near-black ring, which exists only to stop the rim melting into the fill.
- **Direction rests on colour alone, on a 3dp line.** The owner's first review (`vision/flows/owner-review-2026-10-07.md`, item 1) was "can't tell who called whom". The fix made the rim thicker and added the ring. That works, but the mark is now rim, ring and fill on a 26dp bar, and it still needs a key to decode.
- **The key is the tell.** A row that needs "You" / "Them" swatches to be read is asking the user to learn an encoding. The best version of this row would make the key redundant, or at least confirm what the shape already says.

Duration (height) earns its place: "a fuller mark is a longer talk" is the one quantity HOME-7 kept on purpose, and it reads without a key.

## How each option is judged

| Criterion | Source |
|---|---|
| Answers presence and direction in one glance, without the key | This doc |
| Direction survives colour vision deficiency and greyscale | HOME-8 |
| Both directions drawn with equal weight; nothing reads as a deficit | HOME-8 guards |
| No number, count or badge on the card surface | HOME-7, rules.md Design 9 |
| A day with calls stays a 48dp tap target; 200% text does not clip | rules.md Design 3, Design 2 |
| No accent spent (Home has none while it shows lists) | rules.md Design 5 |
| Safe under the privacy curtain | PRIV-03 |
| Cost to build, and what it breaks (Week screen, day sheet, legend share the mark) | `directionMark`, `rhythmBars` |

---

## Option A. Above and below the line

Direction moves from colour to **position**. A thin baseline runs across the strip. A call you made rises above it; a call they made hangs below. Height is still duration.

```
        M     T     W     T     F     S     S
You    ███          ▅                 ▂
     ───────·─────────────·──────────────────
Them               ▃           ███         ▆
```

- **Fill:** one direction colour per half (pink up, teal down), no rim, no ring, no per-person tone. Colour now repeats what position says, so it survives greyscale.
- **Key:** can shrink to two small words at the start edge of each half, or stay where it is. The shape teaches itself.
- **Quiet day:** the baseline alone, so no dot is needed.

**For.** Position is the strongest visual channel there is, far stronger than hue. "Am I always the one calling?" becomes a shape: a strip that is all top-heavy says it at once. The mark drops from three layers to one, which is calmer. Mirrored halves are symmetric by construction, which is HOME-8's guard drawn rather than asserted.

**Against.** A baseline with things below it borrows the look of a profit-and-loss chart, and "below the line" can read as negative. Mitigation: no zero label, the same colour weight on both halves, and the word "Them" rather than any minus framing. Each half gets 24dp instead of 48dp, so a busy one-sided day has half the room (four calls the same way would get under 4dp each); the `rhythmBars` fit logic carries over but per half. The per-person tone leaves the strip, so the Week screen's blocks and the strip no longer share a look unless the Week screen follows.

**Cost.** Medium. `rhythmBars` splits by direction and fits each half; `directionMark` is retired on the strip; the key and the day sheet's avatar rims need a decision (keep the rim on avatars, where there is no fill to fight).

## Option B. Filled for you, outlined for them

Keep the bar. Swap the colour encoding for a **shape** one: a call you made is a solid bar, a call they made is the same bar drawn as an outline only.

```
   M     T     W     T     F     S     S
  ███         ┌─┐         ┌─┐
  ███         └─┘         │ │   ▆▆    ┌─┐
  ███         ▅▅▅         └─┘   ▆▆    └─┘
```

- **Fill:** one neutral ink tone for "you"; "them" is a 2dp outline in the same tone, with an empty centre.
- **Key:** a solid and a hollow swatch, the same as today's but with no colour to learn.

**For.** Filled versus hollow is readable in greyscale, at any CVD, and at a glance. It needs no new colour slots at all, so it cannot collide with a theme accent (the reason the direction colours had to be semantic slots). Smallest change to the layout code: same heights, same stacking, same fit.

**Against.** Solid looks heavier than hollow, so "you" visually outweighs "them", which bends HOME-8's equal-weight rule. A hollow bar on a 14dp floor is a small rounded rectangle that can read as empty or failed. Loses the per-person fill (same trade as A).

**Cost.** Small. A new draw for the bar, the key's swatches, and `ThemeContrastTest` holding the outline at 3:1 on every wash.

## Option C. One dot per call

Drop duration. Each call is a dot, stacked up the day column; a call you made is a filled dot, one they made is a ring.

```
   M     T     W     T     F     S     S
               ○           ○
   ●     ·     ●     ·     ○     ●     ○
```

**For.** The purest "presence over metrics" reading of HOME-7: who was there, not how long. Dots fit a busy day better than bars (six 6dp dots fit in 48dp with room). The quietest option on the page.

**Against.** Throws away duration, the one quantity HOME-7 kept on purpose ("a fuller mark is a longer talk"); a two-minute catch-up and a two-hour call look the same. Dots stacked up a column are one short step from a tally, which drifts towards a count on the card surface. Filled and hollow have the same weight problem as B.

**Cost.** Small to build; a spec change to HOME-7, since it drops a guarded quantity.

## Option D. Faces, not colours

Answer "who" on the strip itself. Each call is a small avatar (initials or photo, 20dp) in the day column, wearing a direction mark: the existing rim on the avatar, which is where it already works in the day sheet.

```
   M     T     W     T     F     S     S
  (KN)       (SC)        (AK)  (KN)  (JL)
             (MR)
```

**For.** Closes the gap the fill pretends to fill: you see *who*, without a tap. The day sheet and the strip would finally share one mark (the rimmed avatar). Warmest option, people rather than bars, which is the vision's "stats to context" spine.

**Against.** Two 20dp avatars fill a 48dp column; a third does not fit, and a "+1" is a count badge (Design 9). Overlapping them in a pile hides who. Initials at 20dp fall under legibility at 200% text. Under the curtain every face becomes "S" for Someone, and the row turns into seven columns of the same letter. Duration is gone. Most of the "who" value is already one tap away.

**Cost.** Medium to high; also needs a story for busy days that is neither a count nor a crop.

## Option E. A single bar per day, split by direction

One bar per day instead of one per call. Its height is the day's total talk time; it is split into two segments, the part you started and the part they started.

```
   M     T     W     T     F     S     S
  ▓▓▓         ░░          ░░░
  ▓▓▓         ▓▓          ░░░   ▓▓    ░░
```

**For.** Busy days stop being a layout problem: there is always exactly one bar, so the whole fit logic (`rhythmBars`, the floors, the thinning rim) goes away. The direction split reads as a proportion, which is exactly the reciprocity question.

**Against.** A proportion is one step from a ratio, and HOME-8 rules out a "balance score". A day of one long call and three short ones looks like one big talk. It loses the per-call grain the day sheet then has to restore.

**Cost.** Small, and it deletes more code than it adds; the spec trade is the ratio risk.

## Option F. A sentence instead of a chart

Replace the bars with one line of words, in the voice the rest of the card uses:

> This week: you called Kai and Sam. Ana called you.

Quiet weeks read "A quiet week". Past three names: "you called Kai, Sam and 2 others".

**For.** No encoding to learn, no key, nothing to tell apart by colour. TalkBack already reads days this way. Names make it context, not logistics. Masks cleanly under the curtain ("you called 2 people. Someone called you." is still meaningful).

**Against.** Drops *when* entirely, which is half of what "See your week" promises. "2 others" puts a number on the card surface. A sentence a person has to read is slower than a shape they can glance at, and Next up's line sits right above it, so the card would become two lines of prose. At 200% text it wraps to three or four lines.

**Cost.** Small; strings and a voice review. Could be paired with a dot row (C) rather than replace it.

## Option G. Take the row off the card

Keep only "See your week" as a quiet link on the card, and let the Week screen carry the chart.

**For.** Home's spec calls itself "a launchpad, not a dashboard"; the strip is the most dashboard-like thing on it. Cards get shorter, so more lists fit above the fold. Every encoding problem above stops being Home's.

**Against.** The strip is the only part of Home that shows the relationship moving, and HOME-7 and HOME-8 were both built at the owner's ask. Without it, the reciprocity nudge needs a tap to see, which in practice means it is not seen.

**Cost.** Smallest to build; the largest product change.

## Option H. Keep today's bar, drop the person tone

The least change. Keep the rim as the direction mark, and paint every fill the card's neutral tone instead of a person colour. The near-black ring goes, because there is no fill to insulate the rim from.

**For.** Removes the one channel that carries no meaning at a glance, and with it the ring. Everything else (heights, fit, legend, day sheet, Week screen) is unchanged. Low risk, quick to try.

**Against.** Direction still rests on colour alone. It answers the owner's "can't tell who called whom" no better than the thicker rim did, just with less noise around it.

**Cost.** Small.

---

## Option I. Days as rows (from the owner's sketch)

Added 2026-12-08 from the owner's mock-up ("Summary counts + stacked bars per day"), which they liked. The chart turns on its side: seven rows, one per day, under Next up, with today the last row (the days roll, exactly as the app's strip does: the seven days ending today). Each call is a segment in its direction's colour, pink for you and teal for them, and its length is how long you talked.

```
Wed 2   ████████████████████
Thu 3   ····················
Fri 4   ████ ██████
Sat 5   ····················
Sun 6   ████████████████
Mon 7   ██
Today   ██████████
```

**For.** Length reads as time, the most natural mapping there is, and a row has about four times the room a 48dp column has, so a 5-minute call and a 40-minute one finally look different. Direction is the fill itself: no rim, no ring, no person tone. Each call keeps its own segment. Rows can carry a real label ("Wed 2", "Today") instead of an ambiguous letter.

**Against.** Seven rows make the card about three times taller than today's strip. A row of about 24dp is under the 48dp tap floor (Design 3), so the rows cannot each be a target; the chart as a whole opens the Week screen or the day sheet. Direction still rests on colour, though the colour now fills a whole bar rather than a 3dp line, which is far easier to see.

**As sketched, with two changes.** The sketch also put "4 your calls" and "5 their calls" in coloured boxes on the card face. Those are count badges (rules.md Design 9) and the scoreboard HOME-8's guard keeps off the card ("counts appear only inside the sheet the user opened on purpose"); the bars already show the balance. And it set Next up and the chart side by side, which leaves the chart about 170dp on a 360dp phone and breaks at large text, so here the rows run full width under Next up. The prototype draws both, with and without the counts.

**Cost.** Medium. A new row layout replaces `DayColumn` and `rhythmBars`' column fitting (a row of segments needs only a least width); `directionMark` leaves the strip; TalkBack keeps one node per day, now a row.

## Side by side

| | Direction without the key | CVD and greyscale safe | Equal weight both ways | Keeps duration | No count on card | Busy days | Cost |
|---|---|---|---|---|---|---|---|
| Today | No | Partly (lightness gap) | Yes | Yes | Yes | Fitted, thins the mark | |
| A. Above and below | **Yes** | **Yes** | **Yes** | Yes | Yes | Half the room per side | Medium |
| B. Filled vs outlined | Mostly | Yes | No | Yes | Yes | As today | Small |
| C. Dots | Mostly | Yes | No | No | Drifts to a tally | Easy | Small |
| D. Faces | Yes (rim) | Partly | Yes | No | Needs "+1" | Two per day | Medium to high |
| E. One split bar | No | Partly | Yes | Yes | Yes | Solved | Small |
| F. Sentence | Yes | Yes | Yes | No | "2 others" | Wraps | Small |
| G. Off the card | n/a | n/a | n/a | n/a | Yes | n/a | Smallest |
| H. Neutral fill | No | Partly | Yes | Yes | Yes | As today | Small |
| I. Days as rows | Yes (fill) | Partly | Yes | **Yes, 4x the room** | Yes, without the counts | Segments share a row | Medium |

## Recommendation

**Update, 2026-12-08: the owner chose I, days as rows, without the counts (HOME-15).** It keeps what A was recommended for (direction readable at a glance, both directions drawn alike) and adds the room to show length properly. What follows is the reasoning before I was drawn, kept as the record.

**Prototype A, with H as the fallback.**

A is the only option that answers both questions the row exists for, presence and direction, without the user learning anything: up is you, down is them. It also makes HOME-8's fairness rule a property of the drawing rather than a promise in the spec. Its one real risk, that "below" reads as negative, is something a prototype answers in seconds, and is worth looking at with the owner before any code. If it does read as a deficit, H keeps every piece of today's layout and still removes the channel that says nothing.

D is the most tempting and the one to resist on the card: it answers "who" on the surface, but busy days force either a count or a crop, and the day sheet already answers "who" one tap away.

**Prototype.** All the options and today's row are drawn side by side from one shared week in [`week-row-prototype/index.html`](./week-row-prototype/index.html) (open it in a browser): switch between the screenshot's week, a busy week, an all-one-way week and a quiet week, light or dark, and large text, and tap a day to see its calls. Published for review as "Orbit week row alternatives" (https://claude.ai/artifact/Dg5DHbHVuqUYnhSbxbPDsw), owner only until shared; the repo file is the source, so republish it when the file changes. Only after a pick does anything move into `features/home/README.md`.

## Questions for the owner

1. Is the per-person colour on the bars something you read, or something you would not miss? Options A, B, C, E and H all drop it.
2. Does a call hanging below a line feel like "they called" or like "something is missing"?
3. Is duration worth keeping on the card, or is "we talked that day" enough?
