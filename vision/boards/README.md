# Design boards

One board per screen. A board is where you go to **see** a screen: every
picture of it, every prototype that draws it, the parts it is built from, the
one accent it spends, and the design work still open on it. It adds no
requirement and restates no behaviour. It points.

## Why boards exist

The design material for any one screen is spread over six places, each built
for a different job:

| Layer | Answers | Lives in |
|---|---|---|
| Intent and design moves | What is this screen for, and where could it go? | [`vision/<NN-page>/`](../README.md) |
| What it owes the user | What does it show and do, in every state, word for word? | [`features/page-views/`](../../features/PAGE_VIEWS.md) |
| The clickable app | How do you get here, and what does each state look like? | [Flows prototype](../flows/flows.md), by screen ID (`S10`, `S11`, ...) |
| Renders of the shipped app | What does it look like today? | `actual-*.png` in `vision/<NN-page>/`, pairs in [`vision/before-after/`](../before-after/README.md) |
| The design system | Which tokens and shared parts may it use? | [`DESIGN.md`](../../DESIGN.md), [`design/`](../../design/README.md) |
| The code | Which Compose file draws it, and which previews render it? | `android/app/src/main/java/app/orbit/ui/` |

Before boards, answering "what does Contact detail look like, and what is
left to design on it?" meant opening all six. A board puts the answer on one
page, so a design review, a redesign or a fresh render starts from the whole
picture instead of the first file someone found.

## How a board is laid out

Every board has the same headings, in this order:

```
# <Screen name>: design board

**Screen:** flows ID · group · route
**Page view:** what it owes the user
**Vision:** the page folder it belongs to
**Code:** the Compose file
**Last reviewed:** YYYY-MM-DD

## The look today
## Where it's going
## Prototypes
## Building blocks
## Open design work
```

- **The look today:** the latest renders, each with where it came from and
  what has changed on the screen since. A render that no longer matches the
  app says so; a screen with no render says that too. Stale pictures are
  worse than none, so the caption carries the drift.
- **Where it's going:** redesign shots (`design-*.png`), alternatives under
  review, and the vision moves that would change how the screen looks.
- **Prototypes:** the flows prototype's screen ID and its drawn states, any
  page prototype, and the June 2026 UI kit mock where one exists (reference
  only: it predates the June redesign and the October UX pass).
- **Building blocks:** the shared components from `ui/components/` the
  screen uses, the screen's one accent element (rules.md Design 5), and the
  gallery previews that render it (`PreviewGalleryTest`, run with
  `./gradlew :app:testDebugUnitTest -Pscreenshots`).
- **Open design work:** the moves still open in vision, and gaps on the board
  itself, such as a missing or stale render.

The page view stays the authority on behaviour and copy, and the vision file on
intent. Where a board and either of them disagree, they win and the board is
fixed.

## The boards

Grouped as [`PAGE_VIEWS.md`](../../features/PAGE_VIEWS.md) groups the screens,
one board per page view, with the same file name.

| Board | Flows ID | Render today | Open design work |
|---|---|---|---|
| **Onboarding** | | | |
| [Welcome](onboarding-welcome.md) | S01 | 2026-10-05 | `ONB-3` (ongoing) |
| [Permission: Contacts / Call log](onboarding-permissions.md) | S02, S03 | 2026-10-05, Contacts only | No Call log render |
| [Reading your call history](onboarding-sync.md) | S05 | None | No render |
| [Preview your first list](onboarding-preview.md) | S06 | 2026-10-05 | `ONB-1` |
| [Make your first list](onboarding-first-list.md) | S07 | None | No render |
| [Done](onboarding-done.md) | S08 | 2026-10-05 | `ONB-2` |
| **Core loop** | | | |
| [Home](home.md) | S10 | 2026-10-05, drifted | Week row alternatives (PR #21), HOME-5's open question |
| [Card view](card-view.md) | S11 | 2026-10-05, drifted | `CARD-4`, `CARD-7`, `CARD-8` |
| [Browse people](browse.md) | S13 | 2026-10-05, drifted | `BROWSE-4` |
| [Your week](week.md) | S12 | None | No render |
| **People** | | | |
| [Contact detail](contact-detail.md) | S20 | 2026-10-05, drifted | `CONTACT-1`, `CONTACT-2`, `CONTACT-4`, `CONTACT-5` |
| [Your call (the post-call note page)](post-call-note.md) | S23 | None | No render |
| [Search](search.md) | S22 | 2026-10-05, drifted | `SEARCH-1` |
| [Add to lists](picker-lists.md) | S21 | 2026-10-05, drifted | No open move |
| **Lists** | | | |
| [Lists](lists-manager.md) | S30 | 2026-10-05, empty state only | `LISTS-4`; no render with lists |
| [New list](new-list.md) | S33 | Retired screen only | `CREATE-2`, `CREATE-3`; no render of the steps |
| [List settings](list-config.md) | S31 | 2026-10-05, drifted | `CONFIG-1`, `CONFIG-2`, `CONFIG-4`, `CONFIG-5` |
| [Add people](picker-contacts.md) | S32 | 2026-10-05, drifted | `PICK-2`, `PICK-3` |
| **Settings & data** | | | |
| [Settings](settings.md) | S40 | 2026-10-05, drifted | `SETTINGS-2` |
| [Ignored](ignored-contacts.md) | S41 | None | No render |
| [Call history](call-history.md) | S42 | 2026-10-05, drifted | `LOG-2` (list filter) |
| [Widget settings](widget-settings.md) | none | None | No render; not in the flows prototype |

"Drifted" means the screen has changed since the render; the board's caption
says how. The cross-cutting moves (`X-3`, `X-7` and the rest) touch every
board and live in [`99-cross-cutting`](../99-cross-cutting/99-cross-cutting.md).

## What has no board

Surfaces outside the app have no page view, so they have no board: the home
screen widgets (S51; the [Widget settings](widget-settings.md) board shows
them, since that screen configures them), the list nudge and the notification
after a call (S50, S54; [`notifications/README.md`](../../features/notifications/README.md)),
the privacy curtain in the app switcher (S52) and the phone app (S53). Their
pictures are in the flows prototype and in [`12-widgets`](../12-widgets/12-widgets.md).

## Keeping boards true

- **A screen changes how it looks:** refresh its render and its board's
  caption in the same commit as the change. The render command and the
  provenance rules are in [`vision/README.md`](../README.md), Provenance.
- **A screen is added, renamed or retired:** its page view changes (see
  `PAGE_VIEWS.md`); add, rename or retire its board in the same commit, and
  this table with it.
- **A prototype, shot or artifact is added:** link it from the board it draws
  and list it in [`ARTIFACTS.md`](../../ARTIFACTS.md).
- **A vision move ships or is dropped:** take it out of the board's Open design
  work in the same commit that marks it in the vision file.
