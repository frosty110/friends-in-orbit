# Orbit — Product Vision

> One file per page (or page-section). Each one says what that piece **is for**, shows what it **is today**, and lays out where it **could go**. This is the "what good looks like" layer — the bridge between `design/` (how it looks) and `features/` (what's specified to build).

This directory is a thinking tool, not a backlog. It exists so that anyone — you, a collaborator, or an AI agent — can open a single screen's file and understand its intent, its current state, and the moves that would make it better, without reverse-engineering all of that from the code.

---

## Why this exists

Orbit's core value is one sentence: **remove the "who should I call?" friction.** The Card View hands you one name at a time with enough context to say yes. Every screen either serves that loop or supports it.

Screenshots and code tell you what the app *does*. They don't tell you what each surface is *trying to achieve*, or where it falls short of that aim. This directory captures that — the product intent and the gap between today and the long-term vision — so improvement is deliberate, not accidental.

The through-line across most suggestions here: **today the app gives you logistics (last called, average length, call count); the vision gives you context (what you last talked about, why now, what to say).** Logistics tell you *whether* to call. Context is what makes you actually pick up the phone. That shift — stats → context — is the spine of the long-term product.

---

## How it's organized

```
vision/
├── README.md            ← you are here: how to use this, the index, the conventions
├── index.html           ← docsify entry: open it over http to read vision/ as a site
├── _sidebar.md          ← docsify nav
├── _prototype/
│   └── theme.css        ← shared design tokens, imported by every page prototype
├── boards/              ← one design board per screen: every picture, prototype and open design move for it
├── flows/               ← every screen and journey as one clickable prototype
│   ├── flows.md         ← screen IDs, flow maps, journeys, docs-vs-code gaps
│   └── prototype/index.html
├── 00-home/             ← one folder per page view
│   ├── 00-home.md       ← the section file (references its actual-* images)
│   ├── actual-home.png          ← screenshot of the SHIPPED app
│   ├── actual-home-postcall.png
│   ├── design-twotone.png       ← screenshot of the PROTOTYPE (where it's going)
│   ├── design-twotone-dark.png
│   ├── design-chip.png
│   └── prototype/
│       └── index.html   ← the interactive design prototype the design-* shots come from
├── 01-card-view/        ← the core loop. start here.
│   ├── 01-card-view.md
│   └── actual-card-view.png …
├── …                    ← 02-contact-detail … 12-widgets, same shape
├── 99-cross-cutting/    ← system-wide moves that aren't tied to one screen
│   └── 99-cross-cutting.md
└── before-after/        ← UX pass renders, before and after, with a README
```

### Folder & image conventions

- **One folder per page view**, numbered to fix ordering (`00-home/`, `01-card-view/`, …). The section file keeps the folder's name (`00-home/00-home.md`).
- **Images are prefixed by what they show:**
  - `actual-<name>.png` — a screenshot of the **shipped app** today. These are the ones the section file's **Today** block references.
  - `design-<name>.png` — a screenshot of a **prototype** (where the page is going). Surfaced under **Where it's going**, never presented as the current state.
- **`prototype/index.html`** — an optional, self-contained interactive mockup for the page. It imports the shared `_prototype/theme.css` (the same tokens as `design/colors_and_type.css`) so every prototype stays visually consistent; the `design-*` images are just screenshots of it. This is where `.planning/sketches/` explorations land once they're worth keeping.

### Anatomy of a section file

Every section file follows the same three-part shape:

1. **Intent** — what this surface is *for*. One short paragraph. The purpose it serves in the product, independent of how it's currently built.
2. **Today** — what it actually is right now, shown with the folder's `actual-*` screenshots. Honest and concrete.
3. **Where it's going** — the suggestions. Each is a discrete, ID'd move with a status and a short rationale tying it back to the mission and the voice. When a redesign has been prototyped, this is where the folder's `design-*` shots (and a link to its `prototype/`) live.

### Reading a suggestion

Each suggestion looks like:

> ### `CARD-1` · Surface the last note on the card face · **Now**
> *The improvement, why it helps the user, and how it stays on-brand.*

- **ID** (`CARD-1`) — stable handle so a move can be referenced in chat, graduated into `features/`, or turned into a `.planning/` phase without losing its lineage.
- **Status** — a rough sequencing signal, not a commitment:
  - **Now** — high impact, small lift. The data or surface already exists; this is mostly assembly.
  - **Next** — clear value, medium lift. Worth a proper design+build pass.
  - **Later** — long-term or exploratory. Directionally right; needs more thought before it's real.

Status is about *sequencing and confidence*, not priority ranking. A "Later" can be more important than a "Now" — it's just less ready.

---

## Index

**Reviewing how the app flows?** Start with [Flows](./flows/flows.md): all 28 screens and 13 journeys as a clickable prototype built from the current code, with a stable ID per screen so feedback can name exactly what it is about.

**Looking at one screen?** Its [design board](./boards/README.md) gathers every render, prototype, shared component and open design move for it on one page, and says which pictures have drifted from the app.

**Judging UX quality?** [ux-rubric.md](./ux-rubric.md) defines what world class means for Orbit, scores the app today against it, and lays out the plan to get there.

| # | Surface | Intent in one line | Headline move | Status |
|---|---------|--------------------|---------------|--------|
| 00 | [Home](./00-home/00-home.md) | The front door: always hand you someone to call | "Next up" on every card and one tap to a call: shipped (`7ba794e`, `a961e2b`). Next: the card opening into Card view as one motion | Shipped |
| 01 | [Card View](./01-card-view/01-card-view.md) | Hand you one name with enough context to say yes | Last note on the face, named Later and Sooner, Call-only dialing: shipped (`468d68d`). Next: "Reached another way" (`CARD-4`) | Shipped; `CARD-4` Next |
| 02 | [Contact Detail](./02-contact-detail/02-contact-detail.md) | The full picture of one person, and where you act and remember | Show "comes up again in ~X" (`CONTACT-1`) | Now |
| 03 | [Browse List](./03-browse-list/03-browse-list.md) | See a whole list as a queue; find and bulk-manage | Legible queue and a visible Select: shipped. Next: display names (`BROWSE-4`) | Shipped; `BROWSE-4` Later |
| 04 | [Search](./04-search/04-search.md) | Jump straight to a person from anywhere | Useful empty state, people not on any list (`SEARCH-1`) | Next |
| 05 | [Call Log](./05-call-log/05-call-log.md) | An honest, calm record of real calls | One person's log and omitted blanks shipped; a list filter (`LOG-2`) remains | Later |
| 06 | [Lists Manager](./06-lists-manager/06-lists-manager.md) | Shape your orbits; order, archive, prioritise | One create control, themed menu, a rhythm per row: shipped | Shipped |
| 07 | [List Config](./07-list-config/07-list-config.md) | Define a list's rhythm and membership in plain terms | One plain-language rhythm summary line (`CONFIG-1`) | Now |
| 08 | [Create List](./08-create-list/08-create-list.md) | Start a new orbit from an intention, not a blank form | Each template names its rhythm: shipped (`df3b41b`). Next: name auto-fill clarity (`CREATE-3`) | Shipped; `CREATE-3` Next |
| 09 | [Pickers](./09-pickers/09-pickers.md) | Add the right people fast; file a person into lists | Smart "people you call but haven't filed" (`PICK-2`) | Next |
| 10 | [Settings](./10-settings/10-settings.md) | Trust and control: appearance, permissions, sync, privacy | Privacy promise said out loud: done. Next: a global quiet-hours summary (`SETTINGS-2`) | Done; `SETTINGS-2` Later |
| 11 | [Onboarding](./11-onboarding/11-onboarding.md) | Earn trust, get permissions, leave with one real list | Carry "context" into the preview (`ONB-1`) | Next |
| 12 | [Widgets](./12-widgets/12-widgets.md) | The loop without opening the app | A widget per list, names optional: shipped 2026-11-09 (`WIDGET-4`). Next: context on the larger widget (`WIDGET-3`); acting from the widget declined | Shipped; `WIDGET-3` Later |
| 99 | [Cross-cutting](./99-cross-cutting/99-cross-cutting.md) | System-wide moves | Warm dropdowns and one vocabulary shipped; display names (`X-3`) | Shipped; `X-3` Next |

---

## Guardrails — every suggestion must stay on-brand

This directory proposes *what* and *why*. The *how* is bound by the existing system. Before any of these becomes code, it must pass the same bars everything else does:

- **Design tokens only.** Colours, type, spacing, radius, motion come from `android/app/src/main/java/app/orbit/ui/theme/` (warm cream `#FAF6F0`, single terracotta accent `#B85338`, Inter, 4dp grid, 250ms base motion, ≤5% overshoot). Source of truth: `design/colors_and_type.css`, kept in step with the Kotlin (`DESIGN.md`). Never hardcode.
- **The voice.** Sentence case, no exclamation marks, no gamification (no streaks/achievements/XP), no shame framing ("you haven't called X in N days" is forbidden), no emoji in product copy, no "due" as a deadline. Pattern language over performance language. See [`features/_foundations/voice.md`](../features/_foundations/voice.md), glossary included: it is canonical for wording and wins over `design/README.md`.
- **The mission filter.** If a move doesn't serve "hand you one name with enough context to say yes" — or clearly support it — it's a distraction, no matter how nice.
- **Accessibility floor.** 16sp minimum body, 48dp minimum touch targets, font-scale safety.

A suggestion that can't be built within these isn't ready — rework it until it can.

---

## From vision → execution

These are not tasks. When a move is ready to build, it graduates:

1. **Vision** (here) — intent + rationale + rough status.
2. **Spec** — promote to a `features/<feature>/` PRD+TECH entry (or extend an existing one) with acceptance criteria.
3. **Plan** — a `.planning/` phase via the GSD flow, then build.

Keep the suggestion's ID through that journey so the lineage stays traceable (`CARD-1` in vision → `CARD-1` referenced in the feature spec → the commit that ships it).

---

## Provenance & maintenance

- **Captured:** the `actual-*` images are JVM gallery renders (`PreviewGalleryTest`, Robolectric with native graphics, light, 411dp, font scale 1.0) at commit `783a964` (2026-10-05), copied from `android/app/build/screenshots/` after `./gradlew :app:testDebugUnitTest -Pscreenshots`; they are not device captures, and each section file's caption names the preview it came from. The code packages that followed on 2026-10-05 change some screens again (Browse's heading and chip, the card's eyebrow and details row, Settings' About line), so each Today block says what differs from its render.
- **Four images are still the June 2026 emulator captures** (2026-06-19 to 06-21, the `orbit` emulator on Android 14, seeded with the synthetic cast): Home's post-call banner, Card view's open menu, the Lists row menu, and the launcher with both widgets. No preview renders those states; each is captioned as stale where the screen has since changed.
- **No real data.** Every image is synthetic by construction: the gallery's previews use fixture names (Avery Quinn, Sam Patel, Kai), and the June captures came from a device seeded with 12 fictional personas and `+1…555…` numbers via `android/scripts/seed-avd.py`. Nothing here surfaces a real contact.
- **This is a living document.** When a screen changes materially, refresh its render (`-Pscreenshots`, copy the light 411dp PNG) and its **Today** section (dated "as of"), and mark any shipped suggestion as shipped in place with the commit, as the files do now. Stale "today" is worse than no doc.
- **Relationship to other dirs:**
  - `.review/` — the dated screenshot timeline + design-compliance scoring. Operational, but tracked in git (nothing in `.gitignore` covers it). Each page folder's `actual-*` images are a *curated, durable* subset of that, not a mirror.
  - `.planning/sketches/` — ephemeral GSD sketch scratch, tracked in git despite that (nothing in `.gitignore` covers it). A prototype graduates out of there into the relevant `vision/<page>/prototype/` once it's worth keeping; the `design-*` screenshots are captured from it.
  - `design/` — how the app looks (tokens, system). Vision defers to it.
  - `features/INDEX.md` — what's specified to build. Vision feeds it.

---

## A note on the location

This lives at the repo root as a **visible** `vision/`, not `.vision/` or under `.planning/`, on purpose: it's a durable, human-read product artifact that belongs next to `design/` and `features/`, not hidden tooling like `.claude/` / `.review/` (working state) or ephemeral GSD phase output in `.planning/`. If you'd rather it were hidden, it's a one-line `git mv vision .vision` — nothing here depends on the path.
