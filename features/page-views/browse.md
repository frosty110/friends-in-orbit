# Browse people

**Route:** `browse/{listId}?focus={focus}` (`focus`, optional: the id of the person on the card when Card view's menu opened Browse)
**Group:** Core loop
**Status:** active
**Last reviewed:** 2026-12-31 (BROWSE-08, press and hold). 2026-10-08
**Spec:** [browse](../browse/README.md): BROWSE-01, BROWSE-02, BROWSE-04 to BROWSE-09, MOVE-01 to MOVE-07; BULK-05 in [orbit-lists](../orbit-lists/README.md); PRIV-03 in [privacy-and-lock](../privacy-and-lock/README.md)

---

## Reached from

- Card view: "Browse people" in the list menu, which opens on the person the card shows (BROWSE-09); "Browse this list" on the All quiet state, with nobody to show
- Nothing else: Browse belongs to one list and is always one step from that list's deck

## What the user sees

- App bar: Back, the list's name ("Your people" before it loads, "List" under the curtain), a Select button ("Select people"), and "+" ("Add people"; not on smart lists)
- A search field, "Search your people", with its own clear control; two filter chips, "Recently called" (a call in the last 30 days) and "Not called yet" (BROWSE-02)
- When call log access is off, a notice: "Orbit can't see your calls, so call times are hidden." with "Open settings"
- "Next up": everyone in the order the card will bring them up, numbered, the first in ink (BROWSE-07). Each row says when on its second line: "Up now", "Later today", "Tomorrow", a weekday ("Thursday") or "In 2 weeks", by the day on the phone's calendar (tomorrow at any hour is "Tomorrow"), then "Last call: 3 days ago" or "Never called" ("Up now · Last call: 3 days ago"; the call part is left out when call log access is off). On the card's person, "On your card" takes the when word's place (below)
- Under the order, one quiet line while rows can move: "Press and hold someone to move them or open quick actions. A call, Later or Sooner moves people again."
- Then "Everyone else" (people the list's rule cannot place: an archived person, or everyone on a list with no rule; "On this list" when nobody is in the order), by name; "Paused", soonest back first, each with "Until 12 Oct" or "Until you unpause" on its second line; and "Ignored", by name. The "Paused" and "Ignored" headings name those groups in every state that shows their rows (a search or a filter included); no row repeats the word, and the names under them read muted
- Each row, edge to edge in the list's margin: the number (rows in the order only), face, name, the second line above, and a quiet, muted, labelled dial button ("Call Kai", BROWSE-05). No drag handle since 2026-12-31: a row in the order moves on press and hold (BROWSE-08). Nothing sits beside or over a name (rules.md Design 9, since 2026-10-08): until then a small dot followed the name of someone worth a call now (TalkBack: "Worth a call now"), and "Paused" or "Ignored" followed a paused or ignored name
- Opened from the card: that person's second line opens with "On your card" in place of when ("On your card · Last call: 3 days ago"; "On your card" alone when call times are hidden), heard with the name, and the row is scrolled into view (BROWSE-09). Until 2026-10-08 it was a chip over the name
- In multi-select the app bar becomes the selection bar (MOVE-02): a close control ("Exit selection"), "3 selected", "Move to…", "Copy to…", "Remove", and a "More actions" overflow; every row shows a checkbox, and no row has a handle
- No accent element: the dial buttons are muted (rules.md Design 6), the first number is ink, and active filters and selected rows use the quiet tint. The accent was the dot until 2026-10-08; "Up now" says what it said

## Actions and menus

- Tap a row: opens the person's page; in multi-select it selects or deselects them
- The dial button: opens the dialer with the number filled in
- Press and hold a row to lift it (a haptic), in the order only and not while selecting, and drag it: drop it anywhere in the order (BROWSE-08; TalkBack: "Move up" and "Move down"). Let go where it is, and the row's quick actions open, never the person; a hold that moved opens nothing. To the top, they are "Up now" and first; between two people, between their times, and "Up now" when the person above is; to the end, just after the last. Then "Moved Kai earlier" or "Moved Kai later" with Undo, which puts every time back exactly. A drop that cannot be saved says "Couldn't save your change", offers no Undo, and the row goes back
- TalkBack, on a row in the order: "Call Kai", then "Move up" (not on the first row) and "Move down" (not on the last), the same move as a drag
- Search narrows by name (accents folded) or number as you type, keeping each group's order and numbers; the clear control empties it. The two filters combine with each other as either, and with search as both
- Long-press a row (a haptic; TalkBack: "Quick actions"; a row in the order lifts first and opens them when let go where it is), in order: "Call", "Select", "Pause" ("Unpause" when the person is paused), then "Ignore" (BROWSE-04)
  - "Pause" opens "Pause for how long?" with "1 week", "1 month", "Until you unpause"; then "Paused {name} for 1 week", "Paused {name} for 1 month" or "Paused {name} until you unpause", with Undo. "Unpause": "Unpaused {name}"
  - "Ignore": "Ignored {name}" with Undo
  - "Select" enters multi-select with that row selected (MOVE-01)
- The Select button enters multi-select with nothing selected; the bar's buttons and overflow stay disabled until something is
- Selection bar: "Move to…" and "Copy to…" open "Move to which list?" / "Copy to which list?", listing your other regular lists only (a smart list fills itself, so it is never a target, and this list is never offered); then "Moved 3 people to {list}" / "Copied 1 person to {list}" with Undo (MOVE-03, MOVE-04). "Remove": "Removed 3 people from {list}" with Undo. Remove and Move are not offered while browsing a smart list
- When no other regular list exists the sheet says "No other lists yet" / "Make another list first." with "Done"
- The overflow, in order: "Select all" (every row matching the current search and filters, including those not yet on screen; MOVE-05), "Pause all" (the same duration sheet; "Paused 3 people for 1 week" with Undo), then "Ignore all" ("Ignored 3 people" with Undo)
- Every bulk action can be undone from its snackbar (MOVE-07); a second tap while one is committing does nothing extra
- One snackbar at a time: a newer one (a second drop, or any other change) replaces the one on screen at once, and its Undo reverts only the change it names ("Moved Theo earlier" puts Theo back and leaves Kai's earlier drop where it is). An Undo that finds nothing left to undo says "Couldn't save your change" (MOVE-07)
- A move or copy that could not happen says "Couldn't save your change"; so does any write that fails (a bulk action, a row's Pause, Unpause or Ignore, a drag, an Undo), with no Undo and no success message, and the selection stays for another try
- Back, the bar's close, or deselecting the last row leaves multi-select (MOVE-06)
- "+" and the empty list's "Add people" open the Add people picker for this list (BULK-05)
- "Open settings" on the notice or the filter state: opens Orbit's Settings, where the Call log row hosts the grant

## States

- Loading: a quiet skeleton, never "No one here yet" for a list with people (BROWSE-06)
- Empty: "No one here yet" / "Add the people you'd like this list to bring up." with "Add people". On a smart list the body reads "This list fills itself from its rule, and no one matches it right now." with no action
- Filters match nobody: "No one matches these filters" / "Everyone on this list is hidden by the filters you chose." with "Clear filters"
- Search matches nobody: "Nothing matches “q”" / "Try a shorter name, or part of their number." with "Clear search"
- A call filter without call log access: "These filters need your call history" / "Orbit can't see your calls, so it can't tell who you've called. You can turn call log access on in Settings." with "Open settings" and "Clear filters"
- Error: "Couldn't load this list" / "Nothing is lost. Try again in a moment." with Try again. A malformed list id is this error, never an empty list, with "Go back" alone in place of Try again: there is nothing a retry could re-read
- Ready with call log access off: the notice above the rows, and no call times on them (each row in the order still says when, and the card's person "On your card")
- Opened from the card: the card's person in view, their second line opening with "On your card"; when the deck moved between the card and Browse, the words sit where the order puts them, and once the first row changes (a drag here, a call) the words move to the new first row, the person the card shows now, and the row they left says when again
- Privacy curtain: names read "Contact", the title "List", and the typed search is masked (PRIV-03)

## Leads to

- Contact detail (tap a row); Back returns here
- The dialer (the dial button; "Call" in the quick actions)
- The Add people picker ("+"; the empty list); it returns here with "Added 3 people to {list}" and Undo
- Settings ("Open settings")
- Back returns to Card view, which shows the order as Browse left it

## Tests that pin it

- `BrowseViewModelTest` (states, filters and search, every bulk action with its snackbar and undo, smart-list targets refused, select all after a search, a second dispatch ignored, a write that throws reported with no Undo, a malformed id unchanged by Retry; added 2026-10-07: the sequence with its when words and groups, a filter and a search that keep the order and the numbers, the card's person marked where they are and the mark following the head, a drop's snackbar both ways and its Undo, a failed drop put back with no Undo, a drop for someone who left the order; added 2026-10-08: the when words by calendar day at an hour earlier than now's, and two drops in a row, where the first drop's Undo cannot touch the second and the second's reverts only itself, and an Undo with nothing left to undo reported; "On your card" in place of the card's person's when word, on one row only, moving with the head, and on no row when Browse was not opened from the card; only the paused and the ignored carry a status)
- `BrowseSequenceContentTest` (added 2026-10-07, Robolectric: the second lines and the group headings, no handle, a hold let go where it is opens the quick actions and never the person (added 2026-12-31), "Move up" and "Move down" after "Call {name}" and what each asks for, nothing moves while selecting, no name under the curtain, the card's person scrolled into view, a press and hold dragged to the top, a hold that moved but swapped no one opens nothing, and a failed drop that puts the row back; added 2026-10-08: a newer drop's snackbar replaces the one on screen and its Undo hands back the newer drop's token; "On your card · Never called" in the card's person's row with no "On your card" node of its own, and "On your card" alone with call times hidden; "Paused" and "Ignored" once each, the headings; no "Worth a call now" dot)
- `SurfaceOrderTest` (added 2026-10-07: Browse's order is the card's for a mixed list; a stored time beats the rule's; never-scheduled people tie on one clock reading) and `ReorderSequenceUseCaseTest` (top, middle, end, equal times up now and in the future, people never scheduled as time passes, Undo exact, nothing written when nothing moves, a missing person or row, a failed write)
- `ComesUpTest` (added 2026-10-08: the when buckets are calendar days in the phone's zone, at off hours and across daylight-saving changes; shared with Card view)
- `BrowseErrorShellTest` (a failed feed offers Try again; a malformed id offers Go back and no Try again)
- `BrowseRowMenuTest` (quick-action order); `MultiSelectOverflowMenuTest` (Select all, Pause all, Ignore all)
- `MoveContactsUseCaseTest`, `CopyContactsUseCaseTest`, `BulkPauseUseCaseTest`, `BulkIgnoreUseCaseTest`
- `BrowseRowGestureTest` (instrumented: tap and long-press stay separate). Press and hold and the drag are covered on the JVM by `BrowseSequenceContentTest` (Robolectric, through the real gesture); only a drag on a real device, including the list scrolling under a row held at its edge, has no test (it needs an emulator)
- `OrbitNavHostTest` ("Open settings" leads to Settings; Card view's "Browse people" opens Browse with the card's person as `focus`, "Browse this list" with none) and `RoutesTest`
- Gallery previews: `BrowseContentPreview` (the order with when and the line under it, the groups, the card's person), `BrowseCardPersonMovedPreview`, `BrowseNoCardPersonPreview`, `BrowseMultiSelectPreview`, `BrowseLoadingPreview`, `BrowseEmptyPreview`, `BrowseFilteredEmptyPreview`, `BrowseErrorPreview`, `BrowseBadLinkPreview`, `BrowseNoMatchesPreview`, `BrowseCallLogDeniedPreview`, `BrowseCallLogNoticePreview`, `BrowseSmartListPreview`, `BrowseSmartListEmptyPreview`, `ListSelectorSheetPreview`, `ListSelectorSheetNoTargetsPreview`, `MultiSelectActionBarPreview`, `BrowseRowPreview`, with the curtain pass
