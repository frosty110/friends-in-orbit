# Contact detail: design board

**Screen:** S20 · People · `contact/{contactId}`
**Page view:** [contact-detail.md](../../features/page-views/contact-detail.md)
**Vision:** [02-contact-detail](../02-contact-detail/02-contact-detail.md)
**Code:** [`screens/contact/ContactDetailScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/contact/ContactDetailScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

<img src="../02-contact-detail/actual-contact-detail-top.png" width="260" alt="Contact detail render, top: face, name, number, Call and Log a connection, an Inner orbit chip" />
<img src="../02-contact-detail/actual-contact-detail-bottom.png" width="260" alt="Contact detail render, lower part: stats, Add to lists, the notes field" />

*JVM gallery render (`PreviewGalleryTest`, light, 411dp, font scale 1.0) at `783a964`, 2026-10-05 (`ContactDetailContentPreview`, cropped in two).*

Drift since the render:
- 2026-10-06: the overflow menu (View all calls, Pause or Unpause, Open in Contacts, Ignore or Unignore) and a status line under the number ("Paused until 12 Oct", "Ignored", "Archived").
- 2026-10-08: "On these lists" is one line of names, not chips; Recent calls have no direction icon, and a phone call reads "Outgoing · 11 min" (CONTACT-09, rules.md Design 9).
- 2026-12-30: the lists line is one row that opens Add to lists ("Change"), replacing the button under it (CONTACT-11); Last call, Average length and Total calls sit side by side in the card's `StatStrip`, then Longest gap and Usually; Recent calls lists the five newest, then "All calls" (CONTACT-12).

Before and after: [Contact detail](../before-after/README.md#contact-detail).

## Where it's going

- No redesign shots. The open moves close loops and lower the cost of remembering:
- `CONTACT-1`, a quiet "Comes up again in about 2 weeks" line beside the pause line's slot (Now).
- `CONTACT-2`, one-tap note chips above the field: "Texted instead", "Left voicemail", "Good chat" (Next).
- `CONTACT-4`, note a call from its Recent calls row (Next).
- `CONTACT-5`, light relationship context: how you know them, a date that matters (Later).

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S20**. Drawn states: Ready; Note field focused; More actions; Log a connection; Pause for how long?; Paused indefinitely; More actions while paused; Pause just ended; Custom schedule open; Opened from a call; Deleted from the phone.
- June 2026 UI kit: [`ContactDetailScreen.jsx`](../../design/ui_kits/mobile_app/ContactDetailScreen.jsx). Hero avatar, call button, a stats grid, history, notes. Reference only; the [kit's README](../../design/ui_kits/mobile_app/README.md) lists what is stale.

## Building blocks

- **The one accent:** "Call" (rules.md Design 6). In the not-found state, "Go back".
- **Shared parts** (`ui/components/`): `Avatar`, `OrbitButton`, `LogConnectionSheet`, `PauseDurationSheet`, `StatStrip`, `ContactStatsPanel`, `OrbitTextField`, `OrbitDropdownMenu`, `InfoTip`, `OrbitInlineNotice`, `SectionLabel`, `OrbitSnackbarHost`. Screen-local sections in [`screens/contact/sections/`](../../android/app/src/main/java/app/orbit/ui/screens/contact/sections/), among them the notes and the unpause banner.
- **Gallery previews:** `ContactDetailContentPreview`, `ContactDetailNewPersonPreview`, `ContactDetailIgnoredPreview`, `ContactDetailOrphanedPreview`, `ContactDetailCurtainPreview`, `ContactDetailCallLogDeniedPreview`, `ContactDetailNotFoundPreview`, `ContactDetailErrorPreview`, `EmptyContactShellPreview`, and the notes, unpause banner and rule override section previews.

## Open design work

- **Re-render** to drop the list chip and the call icons.
- `CONTACT-1` (Now), `CONTACT-2` and `CONTACT-4` (Next), `CONTACT-5` (Later).
