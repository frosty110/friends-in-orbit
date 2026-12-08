# Your call (the post-call note page): design board

**Screen:** S23 · People · `note/{contactId}`
**Page view:** [post-call-note.md](../../features/page-views/post-call-note.md)
**Vision:** [02-contact-detail](../02-contact-detail/02-contact-detail.md) (notes) and [00-home](../00-home/00-home.md) (the calls waiting for a note)
**Code:** [`screens/note/PostCallNoteScreen.kt`](../../android/app/src/main/java/app/orbit/ui/screens/note/PostCallNoteScreen.kt)
**Last reviewed:** 2026-12-08

---

## The look today

**No render.** The page shipped on 2026-10-07 (NOTE-04), after the 2026-10-05 renders. The flows prototype draws it (below).

What it shows, in brief (the page view is canonical): "Your call with Kai" with a timer that counts up while the page is open, one page-style field with an ink cursor, and "Save note" above the keyboard. It is opened by "Add a note" on Home, by the notification after a call (S54), or by itself after a call of a minute or more placed from the card.

## Where it's going

- Nothing proposed. `CONTACT-2`'s note chips would belong here as much as on Contact detail, if they are taken up.

## Prototypes

- [Flows prototype](../flows/flows.md), screen **S23**. Drawn states: Ready, nothing written; Words written; Opened by itself after a call from the card; A call they made; Discard this note?; Not in Orbit anymore; Couldn't load this person.
- The notification that opens it: flows **S54**.
- No UI kit mock: the June 2026 kit predates this screen.

## Building blocks

- **The one accent:** "Save note", disabled while the field is blank (rules.md Design 5).
- **Shared parts** (`ui/components/`): `OrbitButton`, `OrbitIconButton`, `OrbitSnackbarHost`, the privacy curtain and `CurtainMask`.
- **Gallery previews:** `PostCallNoteContentEmptyPreview`, `PostCallNoteContentWritingPreview`, `PostCallNoteContentIncomingPreview`, `PostCallNoteContentDiscardPreview`, `PostCallNoteContentCurtainPreview`, `PostCallNoteContentLoadingPreview`, `PostCallNoteContentNotFoundPreview`, `PostCallNoteContentErrorPreview`.

## Open design work

- **Add a render.** `PostCallNoteContentWritingPreview` shows the page in use; it would sit in `vision/02-contact-detail/` as `actual-note-page.png`.
- `CONTACT-2` (Next), if note chips are taken up.
