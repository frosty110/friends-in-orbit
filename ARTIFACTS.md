# Artifacts

Every prototype, preview and screenshot set that exists for Orbit, where it
lives, and which source it is built from. Checked against the repo and the
owner's claude.ai artifacts on 2026-12-08.

The rule underneath all of this: **the repo is the source**. A published copy is
a mirror of a file here, never the other way round. When the two differ, the
repo wins and the copy is republished.

## Published on claude.ai

There are two, and each mirrors one file.

| Artifact | Link | Mirrors | Who can open it |
|---|---|---|---|
| Orbit Flow Prototype | https://claude.ai/artifact/XVatbjrA7kJ2VzvvwkWimp | [`vision/flows/prototype/index.html`](vision/flows/prototype/index.html) | The owner only, until shared |
| Orbit week row alternatives | https://claude.ai/artifact/Dg5DHbHVuqUYnhSbxbPDsw | [`vision/00-home/week-row-prototype/index.html`](vision/00-home/week-row-prototype/index.html) | The owner only, until shared |

Its state on 2026-12-08: in step with this branch. It draws Home's new week row
(HOME-15: seven day rows, today last, a segment per call), the alternative design
built in PR #21, which was still open when this was published (version
`1796752941-0efb`). Earlier the same day one line had lagged `main` (S51's drift
note from PR #19) and was synced. Notes left on the published page are saved to
the page, not to the repo. How to read it and the screen IDs:
[`vision/flows/flows.md`](vision/flows/flows.md).

**Standing rule (the owner, 2026-12-08: "Keep this up to date"):** when a
screen's design changes in the app, Home first among them, redraw that screen in
the flows prototype in the same piece of work, republish the artifact, and update
the date above. A copy that lags the repo shows the owner a screen the app no
longer has.

## In the repo

Grouped by what each one is for. All are self-contained HTML or images; none
needs a build step.

### The current app, clickable

| What | Path | Built from |
|---|---|---|
| Flows prototype: 28 screens, 13 journeys, light and dark, with review notes | [`vision/flows/prototype/index.html`](vision/flows/prototype/index.html) | The Compose source and `strings_*.xml`; [`flows.md`](vision/flows/flows.md) names each commit it was re-derived at |

### Product vision

| What | Path | Built from |
|---|---|---|
| Vision site (docsify, renders the `vision/` Markdown) | [`vision/index.html`](vision/index.html) | `vision/**/*.md` |
| Per-screen renders of the shipped app (`actual-*.png`) | `vision/<NN-page>/` | JVM preview gallery (`PreviewGalleryTest`); see [`vision/README.md`](vision/README.md), Provenance |
| Home week row alternatives, options A to I (published, see above) | [`vision/00-home/week-row-prototype/index.html`](vision/00-home/week-row-prototype/index.html), [`vision/00-home/week-row-alternatives.md`](vision/00-home/week-row-alternatives.md) | Option I is what HOME-15 built |
| Home redesign prototype and its shots (`design-*.png`) | [`vision/00-home/prototype/index.html`](vision/00-home/prototype/index.html) | Graduated from sketch 001 below |
| Design boards: one page per screen gathering its renders, prototypes, parts and open design work | [`vision/boards/`](vision/boards/README.md) | Links into the rows above; no pictures of its own |
| Before and after pairs from the UX pass | [`vision/before-after/`](vision/before-after/README.md) | JVM gallery renders at `df3b41b` and `2cf083b` |

### Design system

Reference only. [`DESIGN.md`](DESIGN.md) governs and the Kotlin theme is ground
truth; [`design/HANDOFF_README.md`](design/HANDOFF_README.md) explains why.

| What | Path | Built from |
|---|---|---|
| Token and component preview cards (18 pages) | [`design/preview/`](design/preview/) | Claude Design export, June 2026 |
| Mobile app UI kit | [`design/ui_kits/mobile_app/index.html`](design/ui_kits/mobile_app/index.html), `standalone.html` | Claude Design export, June 2026 |
| Tokens and type | [`design/colors_and_type.css`](design/colors_and_type.css) | Canonical for token values |
| Logo, icons, Inter fonts | [`design/assets/`](design/assets/), [`design/fonts/`](design/fonts/) | |
| Screenshots from the June 2026 handoff (no doc links to them) | [`design/screenshots/`](design/screenshots/) | |

### Working state

Kept in git, but dated scratch rather than reference.

| What | Path |
|---|---|
| Home redesign sketch 001 (an earlier draft of the `vision/00-home` prototype; the two files differ) | [`.planning/sketches/001-home-redesign/index.html`](.planning/sketches/001-home-redesign/index.html) |
| Screenshot review timeline, June 2026 (Home and Settings) | [`.review/`](.review/) |

## Keeping this file true

- Adding, moving or deleting any of the above: update this file in the same commit.
- Publishing a new claude.ai artifact for Orbit: add a row under Published, with
  the repo file it mirrors. An artifact with no repo source is not a source of
  truth; put its content in the repo first.
