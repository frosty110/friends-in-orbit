# Contact detail

**Route:** `contact/{contactId}`. Optional `focusNote=1` puts the cursor in the note field once the page settles (NOTE-02); optional `scrollToCallEventId={id}` scrolls to that call and offers "Add note to this call" under it (LOG-03)
**Group:** People
**Status:** active
**Last reviewed:** 2026-12-30 (CONTACT-11 amended, CONTACT-12, CONTACT-02's strip)
**Spec:** [contact-detail](../contact-detail/README.md): CONTACT-01 to CONTACT-08, CONTACT-11, CONTACT-12, LIST-24 and LIST-30 in [orbit-lists](../orbit-lists/README.md), CONTACT-09 (defined this round), NOTE-01, NOTE-02; LOG-03 and LOG-04 in [call-history](../call-history/README.md); PRIV-03, PRIV-05 and PRIV-07 in [privacy-and-lock](../privacy-and-lock/README.md)

---

## Reached from

- Card view: the card face or "Open details"; "Add a note" on the Called snackbar (note field focused)
- Browse: tap a row
- Search: tap a row
- Home: a row on the rhythm day sheet. (Until 2026-10-07 the post-call banner's "Add a note" opened this page with the note field focused; Home's waiting calls open the note page now, NOTE-04)
- Call history: tap a row, or "Open details" (scrolled to that call, with "Add note to this call" under it)

## What the user sees

- App bar: Back and "More actions for {name}"; no title (the hero carries the name, which is also the pane title TalkBack announces; a page with no person is announced by its message heading)
- When a timed pause has run out, a banner at the top: "{Name} is unpaused" / "They'll come up again on their lists.", with a dismiss control (CONTACT-05)
- The hero: photo or initials, the name, the number (tappable; TalkBack: "Call {number}"), and a status line where one applies: "Paused until 12 Oct", "Paused until you unpause", "Ignored", "Archived"
- "Call" and "Log a connection"
- "On these lists": one line naming every list that isn't archived (LIST-24), joined by commas, "Inner orbit, Late night" (CONTACT-01), or "Not on any list yet", as one row ending "Change" ("Add to lists" with none) and a caret, which opens Add to lists (CONTACT-11; until 2026-12-30 a full-width "Add to lists" button sat under the line, and before 2026-12-17 after the stats). Until 2026-10-08 a chip per list; a read-only chip is a badge (rules.md Design 9)
- "Stats": "Last call", "Average length" and "Total calls" side by side, as on the card, then "Longest gap" and "Usually" (the part of the day you talk: "Mornings", "Evenings", with an info tip) as rows (until 2026-12-30 all five were rows); a stat without enough history says "Not enough calls yet" (CONTACT-02)
- "Notes", a heading like the others with no icon: a field ("Add a note") with "Add", then every note, newest first, with when it was written (NOTE-01)
- "Custom schedule", for someone on two or more lists that aren't archived, or anyone with a schedule saved (so it can always be seen and reset): "Comes up every 14 days, like the rest of {list}." ("Follows the rhythm of {list}." when the list's rhythm cannot be read) with "Set a schedule for this person"; once set, List settings' "How often" day wheel ("Aim for every 14 days", "Aim for every day" at one day; ADR 0011) and "Reset to default" (CONTACT-03; no rhythm choice since LIST-30)
- "Recent calls": each call says its kind in words, then how long ago: "Outgoing · 12 min" or "Incoming · 12 min" for a phone call, "Logged" for a connection you logged by hand, "Attempted" for one that did not connect. The five newest, then "All calls" to this person's Call history (CONTACT-12; until 2026-12-30 every call was listed); "View all calls" in the overflow goes there too. Arriving at an older call from Call history lists the calls down to it. No icon names the kind (until 2026-10-08 an icon led each row; it went at the owner's choice, rules.md Design 9)
- The one accent element: "Call" (rules.md Design 6)

## Actions and menus

- "Call", or tapping the number: opens the dialer with the number filled in; Orbit never places the call itself (PRIV-05)
- "Log a connection" opens a sheet for a call or visit Orbit couldn't see: "We connected" or "Couldn't reach them" ("A voicemail or no answer: you reached out but didn't connect."), "Today" / "Yesterday" / "Pick a date", "Add a note (optional)", then "Log connection" or "Log attempt"; the same sheet and the same write as the card's "Log a connection" (CARD-10 in [card-view](../card-view/README.md)); confirmed by "Logged." or "Attempt logged."; the call row reads "Logged" or "Attempted", and an attempt stays out of the stats (CONTACT-09)
- "More actions for {name}", in order: "View all calls", "Pause" (or "Unpause" while paused), "Open in Contacts" (when the person is in your phone's contacts), then "Ignore" (or "Unignore" while ignored)
  - "Pause" opens "Pause for how long?" with "1 week", "1 month", "Until you unpause"; then "Paused {name} for 1 week", "Paused {name} for 1 month" or "Paused {name} until you unpause", with Undo (CONTACT-04). "Unpause": "Unpaused {name}"
  - "Ignore": "Ignored {name}" with Undo. "Unignore": "Unignored {name}" with Undo. Pause is not offered while the person is ignored
  - "Open in Contacts": hands them to your phone's contacts app
- The unpause banner's dismiss closes it
- The lists row ("Change", or "Add to lists" for someone on no list): opens the Add to lists picker (CONTACT-11)
- "All calls", under the five newest calls: opens Call history for this person (CONTACT-12)
- Notes: "Add" saves ("Note saved"). Each note's "More actions for this note" offers "Edit" and "Delete" ("Note deleted" with Undo); a long-press edits and a swipe deletes, as shortcuts to the same menu. Tapping a note's time switches between "3 days ago" and the date
- Arriving from Call history: "Add a note about this call" sits under that call with "Add note to this call", and the note is dated to the call (LOG-03)
- Custom schedule: "Set a schedule for this person", then the day wheel saves as you go (settling where it started saves nothing); "Reset to default" returns to the list's rhythm
- The orphan banner: "Re-link" opens the Add people picker in Re-link mode; it returns here with "Re-linked to {phone contact}" and Undo (Undo splits them again), or "Couldn't save that" with nothing changed (CONTACT-07). "Archive": "Archived {name}" with Undo
- A write that fails says so: "Couldn't add note", "Couldn't log that", "Couldn't pause {name}", "Couldn't ignore {name}", "Couldn't archive {name}", "Couldn't undo"

## States

- Loading: a quiet placeholder shaped like the hero
- Not found: "This person isn't in Orbit anymore" / "They may have been removed from your phone's contacts." with "Go back" (the accent of that state)
- Error: "Couldn't load this person" / "Nothing is lost. Try again in a moment." with Try again, which re-subscribes every source (CONTACT-08)
- Orphaned (the phone contact was deleted, CONTACT-06): a banner "This contact was deleted from your phone" / "History stays here. Re-link to a phone contact, or archive to remove from lists." with "Re-link" and "Archive"; the name, number, lists, stats, calls and notes stay readable, and "All calls" and the overflow's "View all calls" still open Call history; the lists row only states the lists (no "Change"); Log a connection, Add to lists and the custom schedule wait until the person is re-linked
- Paused: the status line, and "Unpause" in the overflow
- Ignored: the status line "Ignored", "Unignore" in the overflow, no Pause. Archived: the status line "Archived"
- Call log access off: a notice above the stats, "Orbit can't see your phone calls" with "Open settings"; "Never called", "Not enough calls yet" and "No calls yet." are not claimed, while "Total calls" and any calls or connections already recorded stay
- Empty parts: "Not on any list yet", "No notes yet.", "No calls yet."
- Privacy curtain: the name and title read "Contact", the number reads "Number hidden" and does not dial (PRIV-07), the lists line says only how many, "2 lists" or "1 list" ("its list" in the schedule sentence), note bodies "Note hidden", and no photo is shown (PRIV-03)

## Leads to

- The dialer ("Call", the number)
- Call history for this person ("All calls" or the menu's "View all calls"); Back returns here (LOG-04)
- The Add to lists picker; it returns here with "Added to 2 lists" and Undo
- The Add people picker in Re-link mode; it returns here
- Settings ("Open settings" on the call log notice)
- Your phone's contacts app ("Open in Contacts")
- Back returns to whichever screen opened the page

## Tests that pin it

- `ContactDetailViewModelTest` (archived lists not named, counted or followed; a saved schedule shows on one list; Ready, Error and recovery, Orphaned with its notes, the ignored and archived flags, pause and unpause, ignore and undo, archive, logging a connection and an attempt, notes, focusNote, scrollToCallEventId, the lapsed-pause banner, failure snackbars)
- `ContactOverflowMenuTest` (the overflow's order and its Pause/Unpause, Ignore/Unignore and Open in Contacts variants)
- `ContactDetailCurtainTest` (every name, the number and the pane title under the curtain)
- `RecentCallKeysTest` (added 2026-12-30: the five newest calls, all of them at five or fewer, every call down to a deep link's target)
- `ContactDetailScreenTest` (added 2026-12-30: the lists line opens Add to lists; five calls, then "All calls"; added this round: arriving scrolled to a call shows that row and "Add note to this call"; the pane title is the name, or the message heading when there is no person; added 2026-10-08: the lists line names every list and draws no chip, "2 lists" and "1 list" under the curtain, "Not on any list yet" with none; a call row reads "Outgoing · 12 min", "Incoming · 12 min", "Logged" or "Attempted", the same under the curtain, with no description carrying the direction)
- `NotesMenuTest` (added this round), `OrphanBannerTest` and `UnpauseBannerTest` (on the JVM from this round), `RuleOverrideSectionTest`
- Use cases: `PauseContactUseCaseTest`, `IgnoreContactUseCaseTest`, `UnignoreContactUseCaseTest`, `ArchiveContactUseCaseTest`, `RelinkContactUseCaseTest`, `AddNoteUseCaseTest`, `AddRetroactiveNoteUseCaseTest`, `EditNoteUseCaseTest`, `DeleteNoteUseCaseTest`
- `OrbitNavHostTest` (added this round: "View all calls" opens this person's calls and back returns to the same entry, LOG-04; "Open settings" leads to Settings)
- Gallery previews: `ContactDetailContentPreview`, `ContactDetailNewPersonPreview`, `ContactDetailNotFoundPreview`, `ContactDetailErrorPreview`, `ContactDetailCurtainPreview`, `LogConnectionSheetLightPreview`, `UnpauseBannerLightPreview`, the Orphaned and call-log-denied previews added this round, with the curtain pass
