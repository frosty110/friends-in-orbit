# Card view

**Route:** `card/{listId}`
**Group:** Core loop
**Status:** active
**Last reviewed:** 2026-12-17 (CARD-12; the average's gate, CONTACT-02)
**Spec:** [card-view](../card-view/README.md): CARD-01, CARD-02, CARD-03, CARD-04, CARD-05, CARD-06, CARD-07, CARD-08, CARD-10, CARD-11, CARD-12 (from the owner review, 2026-10-07, with CARD-09, its idle hints, retired 2026-10-08), CORE-04; NOTE-05 and CONTACT-09 in [contact-detail](../contact-detail/README.md); NOTIF-16 in [notifications](../notifications/README.md); NOTE-04 in [contact-detail](../contact-detail/README.md); BROWSE-09 in [browse](../browse/README.md); PRIV-03 and PRIV-05 in [privacy-and-lock](../privacy-and-lock/README.md)

---

## Reached from

- Home: tap a list card
- Lists: tap a row (LIST-23)
- A nudge: tapping it opens the deck of the list it came from
- A widget: tapping a person opens their list's deck
- The "Call next" launcher shortcut: opens the deck whose next person it names

## What the user sees

- App bar: Back, the list's name as the title once the list is known ("List" under the curtain; untitled while it loads or when it could not be read), and "More actions for {list}"
- When call log access is off, a quiet notice above the card: "Orbit can't see your calls, so cards won't move on by themselves." with "Open settings"
- One person at a time: their photo or initials, their name with nothing over it, and why now in human terms (CARD-04): when you last spoke ("Spoke today.", "Spoke yesterday.", "Spoke 3 weeks ago."; no "You" since 2026-10-08, Home's words with a full stop), the pair's usual rhythm once there are four calls ("You usually talk about every 2 weeks."), and the last note you wrote about them in quotation marks with "Your note, 12 days ago"
- Nothing on the card names the list: the app bar's title does, and TalkBack announces it as the screen's name (CARD-06). Until 2026-10-08 a chip with the list's name sat at the top of the card; it went with rules.md Design 9 (no badges)
- "Usually answers": when they tend to pick up, from past calls ("Evenings"), with an info tip ("Based on when you usually answer or call this person."), over a strip of the day's 24 hours with the hour now outlined and "12a 6a 12p 6p 12a" under it ("00 06 12 18 00" on a 24-hour phone); nothing under the strip (CARD-04); "Not enough calls yet to see a pattern" until there is one
- Three stats, worded as everywhere else: "Last call", "Average length", "Total calls" ("Never called" and "Not enough calls yet" where there isn't the history; the average from three measured calls, the same gate as Contact detail; "Total calls" is a count, "0" for someone never called, as on their page, CONTACT-02)
- The face is three tiers over the card's height: who at the top, "Usually answers" in the middle, the stats on the bottom edge (CARD-12)
- Below the card: "Later", the labelled "Call {first name}", and "Sooner"; then "Open details" and "Log a connection" side by side in the same quiet style (on two lines with large text)
- When the card sits untouched, nothing moves or appears (rules.md Design 8)
- In landscape on a phone the card sits on the left and its actions in a column beside it; with large text, Call takes its own row (CARD-06)
- The one accent element: the Call button, the only control that dials (CARD-01, rules.md Design 6)

## Actions and menus

- "Call {first name}": opens the dialer with the number filled in; Orbit never places the call itself (PRIV-05)
- Tap the card face, or "Open details": opens the person's page; the face never dials (CARD-01)
- "Later" (or a left swipe): flies the card off to the left as a swipe does, then moves them further out on this list (CARD-08): a day later on a list of up to 10 people, 3 days on a list of 11 or more, counted from now for someone already past their time (CARD-02, since 2026-11-10; before, by the list rule's skip penalty); "{Name} moved to later." with Undo. "Sooner" (or a right swipe): flies the card off to the right, then brings them forward by the same amount, never earlier than now, so on a small list it can make them the next one up (before 2026-11-10, by half the skip penalty); "{Name} moved sooner." with Undo. Neither says when the person comes back or how far they moved. Each undo is its own, and a swipe that commits gives a haptic, the buttons' too (CARD-02). With animations off the move just happens, with no flight (CARD-08) While the card is dragged it moves with the finger and nothing appears beside it (the "Later" and "Sooner" chips that faded in went on 2026-10-08)
- A move that could not be saved, or that moved nobody (the person left the list meanwhile), says so and offers no Undo: "Couldn't move {name} to later. Try again.", "Couldn't move {name} sooner. Try again."; and "Couldn't undo that. Try again." (until 2026-11-10 a move that moved nobody said "{Name} moved to later.")
- After a call placed from the card, once the call log confirms it and the deck moves on by itself (CORE-04): a call that connected and lasted a minute or more opens the note page for that call by itself, once, in place of a snackbar, and the notification after that call is withdrawn (CARD-11). If the user taps that notification to come back, one page opens, not two, and once the page for that call has opened the card never opens it by itself again, so a note saved from the notification's page is not asked for twice (NOTE-04); a shorter call says "Called {first name}" with "Add a note", which opens the note page for that person's latest call (CARD-03, NOTE-04; until 2026-10-07 it opened the person with the note field focused)
- "Log a connection": opens the same sheet as Contact detail's, for the person on the card: "We connected" or "Couldn't reach them", "Today" / "Yesterday" / "Pick a date", "Add a note (optional)", then "Log connection" or "Log attempt". The deck then moves on, with "Logged. {Name} comes up again {in 2 weeks}." or "Attempt logged. {Name} comes up again {on Sunday}." ("Logged." alone when there is no time to name; "They" for the name under the curtain); a failure says "Couldn't save your change" (CARD-10)
- "More actions for {list}", in order: "Browse people" (opened from the card, Browse shows the card's person first, scrolled into view, with "On your card" opening the row's second line in place of "Up now", BROWSE-09 in [browse](../browse/README.md)), "Add people" (opens the Add people picker; not offered on smart lists, nor on the Loading and Error decks, where the list's type is not yet known), "List settings"
- "Open settings" on the notice: opens Orbit's Settings, where the Call log row hosts the grant
- "Go home" on the empty, quiet and error decks: leaves the deck the same way Back does, to the screen that opened it; on the error deck for a list id that never parsed it is the one action

## States

- Loading: quiet chrome (the app bar, untitled until the list loads) until the list and its people are known; never a false empty deck
- No one on the list: "No one is in this list yet." / "Add a few people to start surfacing names." with "Add people" and "Go home". On a smart list: "No one matches this rule right now." with "List settings" and "Go home"
- All quiet (CARD-05): "All quiet for now." and who comes up next and when ("Sam comes up in 2 weeks.", or "No one needs a call right now."), with "Browse this list" and "Go home"; never "caught up"
- Error (CARD-07): "Something's off here." / "Nothing is lost. Try again in a moment." with Try again (the accent) and "Go home". A malformed list id is this error, never an empty deck, with "Go home" alone as the accent: there is nothing Try again could re-read. With no list name in the app bar, TalkBack announces the deck by its heading
- Call log access off: the notice above the card; the deck still works, but only Later, Sooner and your own undo move it on
- A paused person is skipped, and "All quiet for now" names when they come back; a pause until you unpause is not named
- Privacy curtain: the name reads "Contact" and the initials come from that word, the last note is not shown at all, the title reads "List" (PRIV-03); the snackbar after Later or Sooner says "They moved to later." / "They moved sooner." (CARD-02), after Log a connection "They" (CARD-10), after a call "Call logged" in place of "Called {first name}" (CARD-03), and a failed move "Couldn't move them to later. Try again." / "Couldn't move them sooner. Try again." (the last two since 2026-11-10; before, both named the person)

## Leads to

- The dialer (Call)
- Contact detail (the face, "Open details")
- The note page ("Add a note" on "Called {first name}", or by itself after a call worth a note, CARD-11); "Not now", Back or a saved note ("Note saved") returns here, to the deck with the next person
- The Log a connection sheet ("Log a connection"); saving or dismissing it returns to the deck
- Browse people (menu, on the card's person; "Browse this list")
- The Add people picker (menu; the empty deck); it returns here with "Added 3 people to {list}" and Undo
- List settings (menu; the smart list's empty deck); Done or Back returns here
- Settings ("Open settings")
- "Go home" and Back both return to where the deck was opened from: Home, or Lists; and Home when the deck was opened by a nudge, a widget or the shortcut

## Tests that pin it

- `CardViewViewModelTest` (Ready before any empty state, Error on a failed read and recovery after Try again, the smart list's empty state, the pause hint, a malformed id and its unchanged state after Try again)
- `CardViewViewModelInteractionTest` (Later and Sooner with their undo, failure snackbars, the Called acknowledgement and what cancels it, the rhythm sentence; added 2026-10-07: Log a connection's write, deck, words and failure, the note page after a call worth a note, once, also after a process death; added 2026-10-08: a 2-day list logged now names the day after tomorrow, while the clock moves between reads; and, with the owner's round 3, a Later or Sooner snackbar says the person moved and never when, from every schedule, with "They" when the name is not known; added 2026-11-10: a Later or Sooner that moved nobody says it failed and stages no Undo, a day's move on a small list, and the nameless twins of "Called {name}" and the failures)
- `SkipContactUseCaseTest`, `SurfaceSoonerUseCaseTest` (added 2026-11-10: 10 people move a day and 11 move 3 days; Later from an overdue person counts from now; Sooner never lands before now, and someone due in 2 days on a big list lands at now; a move over every list moves each by its own size; Later adds one skip and Sooner none; nobody to move is a failure, not a silent success)
- `CardViewMovesTest` (added 2026-10-07: Later and Sooner fly the card off with one haptic and one commit, and land at once with animations off; the Log a connection sheet for the person it was opened over; the nameless snackbar after a log under the curtain; the note page with no snackbar and the notification it withdraws; added 2026-10-08: the Later and Sooner snackbars in their real words, with no "when", and "They moved to later." under the curtain; added 2026-11-10: "Call logged" in place of "Called Avery" and the nameless failures under the curtain, and the names without it)
- `ComesUpTest` (added 2026-10-08: every "when" here, and on Browse, is a calendar day in the phone's zone, at off hours and across daylight-saving changes)
- `CardListMenuTest` (added this round: menu order, Add people absent on smart lists and while the list's type is unknown)
- `CardViewScreenTest` (added 2026-12-17: no average below three measured calls, CONTACT-02; added this round: the face opens details and never dials; added 2026-10-08: no label over the name and no chip under the "Usually answers" strip, up now or not yet; and, with rules.md Design 9, the list's name said once, by the app bar, and under the curtain "List" once and the name never; Call is on screen in landscape; a failed read offers Try again and Go home while a malformed id offers Go home alone; every Error deck has a pane title)
- `WhyLineVoiceTest` (added this round: the rendered why-now line, for one gap in every bucket, breaks no voice rule)
- `OrbitNavHostTest` ("Add a note" opens the note page for that person, NOTE-04, changed 2026-10-07 from the person's page with the note field focused; after a call worth a note the page opens for that call and leaving it returns to the deck, CARD-11; added 2026-10-08: the card and the notification for one call open one page, whichever is first, and the card does not reopen a page the user left or a note saved from the notification's page; a nudge for the deck already open does not stack a second deck, while another list gets its own)
- Gallery previews: `CardViewContentPreview`, `CardViewContentLongNamesPreview`, `CardViewContentNeverCalledPreview`, `CardViewContentNoMembersPreview`, `CardViewContentNothingEligiblePreview`, `CardViewContentCallLogDeniedPreview`, and the Loading, Error and bad-link (`CardViewContentBadLinkPreview`) previews added this round, with the curtain pass. Removed 2026-10-08: `CardViewContentHintsPreview` (the hints are gone) and `CardViewContentAheadOfTodayPreview` (someone not yet up differed only by the "Coming up" label, also gone)
