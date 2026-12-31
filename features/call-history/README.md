# call-history

**Status:** in-progress
**Last reviewed:** 2026-12-17 (LOG-06: a row reads kind, then length, then the list only when the log names more than one; durations read "1 hr 5 min" and "45 sec" beside "14 min". Before that, 2026-11-10: IGNORE-09: one person's log says Ignored on an ignored person's rows too, so grey is never the only sign). 2026-10-08 (no icon names a row's kind, in either view, at the owner's choice under rules.md Design 9; an ignored person's row says Ignored on its second line, not "(ignored)" on the name, IGNORE-09 and rules.md Design 9; before that, 2026-10-07: attempts in the spec, the visible row menu, LOG-03)
**Ground truth:**
- Code: `android/app/src/main/java/app/orbit/ui/screens/calllog/` (`CallLogScreen.kt`, `CallLogViewModel.kt`, `CallLogUiState.kt`); route `Routes.CallLogPattern` (`call-log?contactId={contactId}`), reachable from Settings (everyone's calls, `Routes.CallLog`) and from Contact detail's "View all calls" (that person's calls, `Routes.callLogFor(id)`)
- Tests: `android/app/src/test/java/app/orbit/ui/screens/calllog/CallLogViewModelTest.kt` (the join, the kinds, the filters, paging, the LOG-04 and LOG-05 states), `android/app/src/test/java/app/orbit/ui/screens/calllog/CallLogRowMenuTest.kt` (the row menu's labels and order), `android/app/src/test/java/app/orbit/ui/screens/calllog/CallLogContentTest.kt` (the pane title in every state, the row button's TalkBack name and its curtain mask, an ignored row's plain name and "Ignored · " second line, in everyone's log and in one person's, every kind said in words with no glyph for it in either view), `android/app/src/test/java/app/orbit/data/dao/CallEventDaoLogTest.kt`
- iOS code (built by CI, not yet run on an iPhone): `ios/Orbit/UI/CallHistory/CallHistoryView.swift` (every call newest first, grouped by day, in Android's words: "You called · 14 min", "You logged a connection"; a row opens the person). On iPhone the log holds only calls started from Orbit and confirmed, attempts, and connections logged by hand (CALL-08, CALL-12). Reached from Home's toolbar. Not ported yet: the direction filters, "from {list}", notes

---

## Product

### Why it exists

The in-app call log is a separate surface from the system call log because it shows *contextual* history: only calls to tracked contacts, with list context ("called Jim from sad list, 14 min"). The user can scan the rhythm of their reaching-out without the noise of every incoming spam call. It's also the surface from which the user can retroactively add a note to a recent call.

### User story

As a user, I open the in-app call log to see what I've reached out about recently. I can tap an entry to jump to the contact, or add a retroactive note. From one person's page, "All calls" (or "View all calls" in the menu) shows just our calls.

### Behavior

- Chronological list of calls to tracked contacts only (DAO filters `contactId IS NOT NULL`). Calls to untracked numbers are never shown here — that's the system dialer's job.
- Rows group under sticky calendar-day headers: "Today", "Yesterday", then "Wednesday 3 June"-style labels (LOCAL calendar days; an 11pm call read the next morning sits under "Yesterday"). Headers are headings for TalkBack.
- Each row: face, contact name, then a second line of the kind in words, the length, and the list when the rows differ in it ("Outgoing · 14 min", or "Outgoing · 14 min · On Inner orbit"; or "Incoming", "Logged", "Attempted"; LOG-06), and at the row's end the wall-clock time ("4:30pm"; the day is carried by the section header, so rows don't repeat a relative date).
- **The kind in words, no glyph (amended 2026-10-08).** A row says its kind only in words: "Outgoing", "Incoming", "Logged" or "Attempted" leading the second line in everyone's log (after "Ignored" for someone ignored; LOG-06, until 2026-12-17 it ended the line), and "You called", "{name} called", "You logged a connection" or "You tried to reach them" as the title in one person's. Until 2026-10-08 an 18dp direction icon sat above the time in everyone's log (phone-outgoing, phone-incoming, a check-circle for Logged, a phone-slash for Attempted), and in one person's log a 44dp circle holding one took the face's slot. Each only named what the row says in words, a glyph whose only job is to name a category (rules.md Design 9, no badges), so both went at the owner's choice: "Call history and the day sheet already say the direction in words." The time stays at the row's end; in one person's log the title starts the row, at the start padding the day headers use. `CallLogRow` no longer carries an icon name.
- **One person (LOG-04).** Opened from Contact detail, the log shows only that person's calls under "Calls with {name}", and back returns to them. Rows lead with what happened ("You called", "Sam called", "You logged a connection", "You tried to reach them") with the duration beneath, instead of repeating the same name and face on every row; nothing stands in the face's place (2026-10-08, above).
- Manually logged connections (source = MANUAL) render as "Logged" rows with no duration.
- **Attempted.** A reach-out that did not connect (source = ATTEMPT) renders as an "Attempted" row with no duration. Two things write one: the reconciler ingests every unanswered outgoing call in the phone's call log as an attempt (`features/call-detection/README.md` §Filter), and "Couldn't reach them" in Contact detail's "Log a connection" sheet logs one by hand (CONTACT-09). An attempt counts as reaching out, so it shows under All and Outgoing and never under Incoming; in one person's log the row reads "You tried to reach them". The glossary's word is "Attempt" (`voice.md`): it stays out of Last call, Total calls and Average length, because nobody talked.
- Filter: direction chips: All / Incoming / Outgoing, one always chosen (radio semantics), in a row that scrolls sideways rather than breaking a label at large font sizes. "Logged" and "Attempted" rows count as reaching out: visible under All and Outgoing, hidden under Incoming (both carry direction OUTGOING from their writers; `CallLogViewModelTest` pins it). Re-choosing the active chip changes nothing, including the pages already shown. A narrowing filter that matches nothing keeps the chip row and shows one line beneath it ("No incoming calls yet.") in the shared state layout (`OrbitScreenMessage`), with no action of its own because the chips above are the way back. Under All an empty filtered set cannot happen (no calls at all is the Empty state), and the screen guards that branch loudly rather than carrying a string nobody sees (rules.md Code 3).
- Tap a row → contact-detail scrolled to that call's row, with the inline "Add note to this call" affordance below it (the retroactive-note path, LOG-03).
- Row menu: every row carries a visible three-dots button, "More actions for {name}" to TalkBack (the name masked under the curtain), and a long-press opens the same menu with a haptic ("Quick actions" to TalkBack, the glossary's two words for the two triggers). The entries, in this order (`CallLogRowMenuTest`): "Call again" (`ACTION_DIAL`) and "Open details" (the row's tap reads the same to TalkBack; both said "Open contact" until 2026-10-05). Neither is destructive. "Add note" is intentionally absent: tap already lands on the focused call with the note affordance. Until 2026-10-06 the menu was long-press only and silent, so sighted users had no hint it existed (UX rubric D5: every gesture has a visible alternative). The button is muted (`fgMuted`), not the accent, and the dial lives inside the menu so no row repeats the phone icon (rules.md §Design 6).
- Honest pagination: the log renders in 200-row increments with a "Show n more" footer where n is the real next increment (`min(remaining, 200)`); the footer disappears exactly when everything is shown.
- Ignored contacts stay visible, greyed (50% avatar, subtle text), with Ignored leading the row's second line: "Ignored · Outgoing · 12 min"; the name shows plain, and rows remain tappable (IGNORE-09). Until 2026-10-08 the name read "Avery Quinn (ignored)", a tag on the title (rules.md Design 9, at the owner's word "We should just omit badges in general"). Grey alone would leave colour as the only signal, so the word stays, on a line the row already has. One person's log ("Calls with Jordan", opened from their Contact detail) says it the same way: each row keeps its title ("You called") and its second line starts with the word, "Ignored · 12 min", or reads "Ignored" alone on a row with no length (a logged connection, an attempt). Until 2026-11-10 that log greyed the rows and left the word out, reasoning that the rows carry no name and Contact detail says "Ignored" under the number; but the log is a screen of its own, so grey was its only sign (UX rubric D8).
- **Honest states (LOG-05).** A quiet skeleton while loading. "No calls yet" only when Orbit can read the call log and there are none. Without call log access and with nothing recorded: "Orbit can't see your calls", what that means, and "Open settings" (the shared `components_action_open_settings`; Orbit's Settings owns the grant and the resync, as Card view's notice does; opened from Settings it goes back instead). Without access but with history: the rows, under the shared inline notice (`OrbitInlineNotice`, the same component as Card view's) reading "Orbit can't see new calls, so some may be missing here." with "Open settings". Not "this list": on this screen that word would read as an Orbit list. A failed read: "Couldn't load your calls" over the shared error body ("Nothing is lost. Try again in a moment.") with the shared "Try again".
- **The title in every state.** "Call history" for everyone; "Calls with {name}" for one person. The one-person title is blank only while Loading, for the moment the person's row takes to arrive, rather than briefly claiming "Call history" for everyone. Once the state has settled without a name (a read that failed before its first emission, the case Retry exists for; access denied before the row loaded), the bar says "Call history", because a screen with no pane title is one TalkBack never announces. Until 2026-10-06 those states had a blank bar.
- Privacy curtain: names render as the literal "Contact" (rows and the "Calls with" title), avatars drop their photo, and the "On {list}" context is left out (list names are masked everywhere, PRIV-03, `components_curtain_list`).

### Requirements

- **LOG-01: The in-app call log.** A chronological log of calls with tracked contacts (`CallEventDao.observeForLog` filters `contactId IS NOT NULL`, newest first), reached from Settings. It is a destination of its own (`Routes.CallLog`), not a section of another screen.
- **LOG-03: Add a note to a call from the log.** Tapping a row opens Contact detail scrolled to that call (`scrollToCallEventId` on the route), with an inline "Add note to this call" under it that back-dates the note to the call's time. The log itself never hosts a note editor, and its row menu offers no "Add note": the tap is that path. Cited by `ContactDetailScreen`, `ContactDetailViewModel`, `ContactDetailUiState` and `OrbitNavHost`; defined here on 2026-10-06, having been cited since the retroactive-note work with no entry to resolve to.
- **LOG-04: "View all calls" means this person.** Contact detail's "View all calls" (and, since 2026-12-30, its "All calls" row under the five newest calls, CONTACT-12) opens the log narrowed to that contact (`call-log?contactId={id}`; the VM reads it with `observeForContact`), titled "Calls with {name}", and back returns to the contact. Without the argument the log is everyone's. Until 2026-10-05 the route had no argument, so the action opened everyone's calls (UX rubric D2).
- **LOG-06: A row says what happened, then how long, then the list only when it tells something.** The second line reads in the order a person's own page uses for the same call, the kind and then the length ("Incoming · 11 min"), so one call reads one way on both screens (design-principles.md, "One look per pattern"). The list ("On Inner orbit", "On" as a person's lists are said everywhere) comes last, and only while the rows shown differ in their list, "no list" counting as one (`namesLists` in `CallLogScreen`, worked out over the rows loaded under the current filter): with every call on one list it was the same words on every row and pushed the kind onto a third line (design-principles.md, "Every word is a cost"), while a log of one list's calls beside calls with people on none still says which rows are on it. A filter that leaves only one list's calls drops the name with the rest. Until 2026-12-17 every row read "from Inner orbit · 14 min · Outgoing". Under the curtain and in one person's log the list is never named (PRIV-03, LOG-04). Tested: `CallLogContentTest` (`rows_on_two_lists_say_which_list_last`, `one_lists_calls_beside_calls_on_no_list_say_which_are_on_it`, and under the curtain with two lists no list is named; every other row case reads kind then length with no list).
- **LOG-05: Honest states.** The log never says something false while it waits or when it cannot see. It stays in Loading until both the data and the call-log permission are known (the screen reports the permission on every resume; ARCH-04). No events plus no access is a permission-denied state that explains and offers Settings, not "No calls yet" (rubric "What is unprofessional today" 15). A failed data stream is an error state with Retry, not an uncaught exception (rubric plan 3.5).

### Acceptance criteria

- [x] Only calls with a matched `contactId` appear; unmatched number calls are hidden.
- [x] Duration formatted human-readably via `formatDuration` (words in `strings_time.xml`, so they translate).
- [x] Retroactive note flow: tap routes to ContactDetail with `scrollToCallEventId`; the inline "Add note to this call" button anchors the note to that call event (LOG-03).
- [x] Scrolls smoothly with large histories — virtualized LazyColumn + 200-row pagination increments.
- [x] "View all calls" on Contact detail shows only that person's calls (LOG-04; `CallLogViewModelTest`).
- [x] Denied access with no history reads as denied, never "No calls yet"; unknown permission stays Loading (LOG-05; `CallLogViewModelTest`).
- [x] A failing stream shows an error with Retry, and Retry recovers (LOG-05; `CallLogViewModelTest`).
- [ ] An ignored person's row shows the name plain and "Ignored · " first on its second line, under the curtain too, and nobody else's row says it (IGNORE-09; `CallLogContentTest`, added 2026-10-08; written, not yet run).
- [x] In one person's log, every row of an ignored person leads its second line with "Ignored" ("Ignored · 12 min", the word alone where there is no length) under its unchanged title, and a person not ignored has no such word (IGNORE-09, 2026-11-10; `CallLogContentTest`: `one_persons_log_of_someone_ignored_says_ignored_on_every_row`, `one_persons_log_of_someone_not_ignored_does_not_say_ignored`).
- [ ] No glyph names a row's kind (rules.md Design 9, 2026-10-08): in everyone's log each kind's word leads the second line (it ended it until 2026-12-17, LOG-06) and the time is alone at the row's end; in one person's log each title starts the row (`CallLogContentTest`; written, not yet run).
- [ ] Dark mode + 200% font scale + TalkBack pass (needs device run; the preview gallery renders every state in light, dark and font scales up to 200%).
- [x] Encrypted Room reads per ADR 0002.

### Not in scope

- Showing all calls, including untracked numbers. System dialer's job.
- Editing call metadata (duration, direction). Sourced from `CallLog.Calls`; read-only.
- Exporting just the call log. Export covers everything (`features/privacy-and-lock/README.md`).
- Analytics dashboards. PRD §v1 Scope "Out."

### Open product questions

- ~~Infinite scroll or monthly pagination?~~ Resolved: in-memory pagination in 200-row increments behind an honest "Show n more" footer.
- Filter by list: show only calls from contacts on a specific list? Useful but clutters the screen; hold for v1.1. (Filter by person shipped as LOG-04.)

---

## Technical

### Architecture

`CallLogViewModel` combines four flows, the events (`CallEventRepository.observeForLog(Int.MAX_VALUE)`, or `observeForContact(id, Int.MAX_VALUE)` when the route names a person; bounded in practice by the 90-day import window), contacts, list memberships, and lists, joins them into pre-formatted `CallLogRow`s, then applies the view query (direction filter + visible count, one atomic StateFlow so a filter change resets pagination in a single emission) and the call-log permission the screen pushes. Grouping, filtering, and pagination happen in-memory on `Dispatchers.Default`; all formatting (wall-clock time, duration, event kind) is pre-computed on the VM (the screen turns the kind into its word) so the composable never touches `Instant` or the JVM clock. Every state carries a `CallLogScope` (everyone, or the person and their name) so the title is right in every state. A retry counter feeds `flatMapLatest`, so Retry re-subscribes every source; a failure is caught into the Error state.

### Data model

Reads: `CallEventEntity` (via `CallEventDao.observeForLog`, which filters `contactId IS NOT NULL` and orders DESC, or `observeForContact`; `source` is `CALL_LOG`, `MANUAL` or `ATTEMPT`, which decides the row's kind) joined in the VM with `ContactEntity` (name, photo, `isIgnored`) and `ListMembershipEntity` + `ListEntity` (list-context subtitle). Both DAO reads keep a `limit` parameter; the log passes `Int.MAX_VALUE` and pages in memory, and the parameter stays for Contact detail's bounded read of 50 and any future bounded caller.

### Permissions / integrations

- READ_CALL_LOG is read (never requested) by the screen on every resume (ARCH-04) and pushed to the VM, only to tell "none" from "can't see". Granting happens in Settings.
- Relies on call-detection having populated the data.
- Encrypted Room per ADR 0002.

### Known gotchas

- A contact may be on multiple lists at the time of a call; "list context" chooses one for display. Decided policy: the contact's most-recent `ListMembership` (max `addedAt`) on a list that isn't archived (LIST-24, 2026-10-07; before, an archived list could win); zero memberships → the subtitle fragment collapses away.
- Orphaned events (contactId no longer resolving during an FK-cascade window) are dropped defensively via `mapNotNull` rather than rendered as ghost rows.
- `CallLogViewModelTest` runs on the plain JVM, where there is no platform Main dispatcher after `resetMain`. Each test cancels and joins its VMs' scope before returning (`runVmTest`); otherwise the VM's Default-dispatched join finishes after the test and fails the next one.

### Not in scope (technical)

- Storing call audio or transcripts. Never.
- Syncing call history across devices.

### Open technical questions

- ~~Where does "originating list" for a call get recorded?~~ Resolved differently: v1 does not record an originating list; list context is derived as the contact's most-recent membership. Revisit only if users find the derived context misleading.
