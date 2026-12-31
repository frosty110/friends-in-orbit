# Add people

**Route:** `pick/contacts?targetListId={listId}` (Add mode, the default); `pick/contacts?mode=relink&relinkContactId={contactId}` (Re-link mode, which takes no list); `pick/contacts?mode=collect&selected={ids}` (Collect mode, for New list's People step: no list yet, and `selected` is who is already chosen, comma-separated). The route also knows `mode=move` and `mode=copy`, but no screen opens them: moving and copying happen from Browse's selection bar
**Group:** Lists
**Status:** active
**Last reviewed:** 2026-10-08
**Spec:** [orbit-lists](../orbit-lists/README.md): BULK-05, LIST-24, LIST-28 (Collect), SMART-08, PICK-01, PICK-02, PICK-03 (defined this round), PICK-04, PICK-05, PICK-06, PICK-08 (amended 2026-10-08), PICK-09; CONTACT-07 in [contact-detail](../contact-detail/README.md); PRIV-03 in [privacy-and-lock](../privacy-and-lock/README.md)

---

## Reached from

- Home: "Add people" in a card's long-press menu
- Card view: "Add people" in the list menu, and on the empty deck
- Browse: "+" in the app bar, and "Add people" on the empty list
- Lists: "Add people" in a row's menu, regular lists only (LIST-34)
- List settings: "Add people" under People
- Make your first list (onboarding): "Add people"
- Contact detail: "Re-link" on the orphan banner (Re-link mode)
- New list: "Add people" on its People step (Collect mode, LIST-28), with whoever is already chosen ticked
- Never for a smart list: its people come from its rule, so none of the surfaces above offer Add people on one

## What the user sees

- App bar: Back, and "Add people" or "Re-link contact"
- A search field, "Search name or number", with one clear control
- "Sort: Alphabetical", a 48dp control whose menu offers Alphabetical, Most called, Recently called and Recently added, the current order ticked; at the other end of that line, once anyone is ignored, an eye icon with no words (TalkBack: "Show ignored people", a switch, on or off): an eye with a line through it while the people you ignore are hidden, an open eye while they show. Until 2026-10-08 it was a "Show ignored" / "Hide ignored" text button
- Filter chips: "Starred"; "Recently added" (saved within the last 30 days, or the window Settings sets); one of "Commonly called", "Rarely called", "Never called"; "Long gap"; "Not on a list" (an archived list does not count); and "On a list", which opens a menu of your other lists (or says "No lists yet"). Applied filters sit in their own always-visible row, each with its count ("Rarely called · 7") and an x; filters with no matches are greyed and pushed to the end, with "Grayed-out filters have no matches right now." and, before Orbit has your call history, "Filters like “long gap” wake up once Orbit has your call history."
- "Select all 14 matches" whenever search or a filter narrows the list and at least one match is unselected; over 200 matches it reads "Over 200 matches. Narrow the search to select them all." (PICK-03)
- The people, under sticky A to Z headers with a fast-scroll rail at the edge: face, name, "Last called 3 days ago · 4 calls" or "Never called", "On Inner orbit, Late night" ("On Inner orbit, Late night, Family and 2 more" past three; the same line as Search's results), never naming an archived list (PICK-04, LIST-24), a check mark, and a "More actions for {name}" button; ignored people, when shown, are muted, their call line starts with "Ignored · " ("Ignored · Last called 3 days ago · 4 calls", "Ignored · Never called"), and they have no check mark. Until 2026-10-08 the word "Ignored" sat alone in the check mark's place, a tag on the row (rules.md Design 9)
- A bar docked under the list once anything is selected: "3 selected", "Clear", and the commit button, "Add" (TalkBack hears "Add 3 people to {list}", or in Collect mode "Add 3 people", naming no list because none exists yet) or "Re-link {name}" (PICK-06); it never hides the last row
- The one accent element: the commit button

## Actions and menus

- Tap a row to select or deselect; an ignored row opens its menu instead (PICK-08)
- Search narrows whatever the filters left, by name with accents folded or by phone digits (PICK-05); filters narrow together (PICK-02); "On a list" reads "On {list}" once chosen (PICK-01)
- "More actions for {name}" (also a long-press, with a haptic): "Open in Contacts" ("See their call and message history in your phone's contacts app."), then "Ignore" ("Hide {name} from Orbit. They stay in your phone's contacts."; "Ignored {name}" with Undo) or "Unignore" ("Unignored {name}" with Undo)
- The eye toggle shows the people you ignore, muted, with "Ignored · " leading their call line, offering Unignore instead of selection; a second tap hides them again (PICK-08)
- "Clear" empties the selection
- The commit button closes the picker, and the snackbar shows on the screen you came from: "Added 3 people to {list}" with Undo, or "Couldn't save that" when nothing could be written (a smart list is refused the same way)
- Collect mode (LIST-28): everyone the phone's contacts hold is offered, those already on other lists included, and "On a list" offers every list. "Add" (TalkBack: "Add 3 people") writes nothing and shows no snackbar: it takes the selection back to New list, which adds them when it creates the list. Back returns without changing who was chosen
- Re-link mode: pick exactly one person (a new pick replaces the old); only other people mirrored from the phone who are not orphaned, ignored or archived are listed, and there is no "Select all". "Re-link {name}" merges them into the orphan, history kept (CONTACT-07): "Re-linked to {phone contact}" with Undo, which splits them again, or "Couldn't save that" with nothing changed

## States

- Loading: a quiet skeleton, never a blank page; also while Orbit reads your contacts after you allow access here, so the screen never says everyone is already on the list before it has looked
- Contacts permission not yet granted: "Allow access to your contacts" / "Orbit reads your phone contacts so you can add them to lists. Nothing is uploaded: your contacts stay on this device." with "Grant access" and "Not now". Allowing it here (or in the phone's settings, then coming back) reads your contacts right away, as allowing it in onboarding or Settings does
- Turned off in the phone's settings: "Contacts access is off" / "Turn it on in your phone's settings to add people to your lists. Your contacts stay on this device." with "Open phone settings"
- No contacts on the phone: "No contacts on this device" / "Add people to your phone's contacts, then come back here."
- Everyone is already on the list: "Everyone in your contacts is already on {list}", with a way back
- Everyone left is ignored: "Everyone here is ignored" with "Show ignored"
- Re-link with no one to link to: "No other phone contacts to link to"
- Collect with no one to offer: "No people to add yet", with "Go back"
- Nothing matches: "Nothing matches “q”" / "Try a shorter name, part of a number, or one filter fewer.", or "Nothing matches these filters" / "Try removing a filter."
- The list is gone: "List not found" / "It may have been deleted." with "Go back", the words List settings uses for a missing list. The person is gone (Re-link): "This person isn't in Orbit anymore" / "They may have been removed." with "Go back"
- Error: "Couldn't load your contacts" / "Nothing is lost. Try again in a moment." with Try again; the selection survives it (PICK-09)
- Committing: the bar waits, and a second tap does nothing extra
- Privacy curtain: names read "Contact", list names "List" ("On 2 lists"), the title drops the person's name, and the search text is masked (PRIV-03)

## Leads to

- Back to the screen that opened it, on Back or on commit (the snackbar follows; Collect has none, its selection goes back to New list)
- Your phone's contacts app ("Open in Contacts"); the phone's settings ("Open phone settings")

## Tests that pin it

- `ContactPickerViewModelTest` (candidates, filters, sort, select all and its cap, commit and undo, the smart-list guard, Re-link, Collect (added 2026-10-07: no list needed, the chosen ticked, everyone offered, never commits), Error with the selection kept and recovery, a grant made here runs the ingest and holds the skeleton until it is done)
- `ContactPickerUiStateTest` (filters, counts, the empty reasons), `PickerCandidatesTest` (added this round; archived lists left out, an archived target still hiding its members), `BatchCounterTest` (the button says "Add", TalkBack the sentence), `FilterChipsRowTest` (Recently added is offered), `ShowIgnoredToggleTest` (added 2026-10-08: the toggle is an icon-only switch of at least 48dp, named "Show ignored people", and a tap lists the ignored person and says on, another hides them and says off), `PickerModeTitleTest`, `PickerRowMenuTest` (added this round: Open in Contacts, Ignore destructive, Unignore), `PickerContactRowTest` (added 2026-10-08: an ignored row's call line starts "Ignored · " and the row is a button with no checkbox, a normal row keeps its call line and checkbox; the lists line for two and four lists, under the curtain, and none), `OnListsLineTest` (added 2026-10-08: the line this picker shares with Search)
- `ContactSearchTest`, `RelinkContactUseCaseTest`, `UnignoreContactUseCaseTest`
- Gallery previews: `ContactPickerReadyPreviewLight`, `ContactPickerReadyPreviewDark`, `ContactPickerContentPreview`, `ContactPickerRationalePreviewLight`, `ContactPickerDeniedPreviewLight`, `EmptyDeviceContactsPreviewLight`, `FilterChipsRowPreview`, `SelectAllMatchingChipPreviewLight`, `PickerContactRowPreviewLight`, `BatchCounterAddPreviewLight`, the Error, not-found, no-matches, committing and Re-link previews, `ContactPickerEveryoneIgnoredPreview` and `ContactPickerShowingIgnoredPreview` (added 2026-10-08: the toggle off and on), `ContactPickerCollectPreview` and `ContactPickerCollectNoOneToAddPreview` (added 2026-10-07), with the curtain pass
