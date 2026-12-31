# Lists

**Route:** `lists`; `lists?openCreate=true` opens New list over it, once (an older route; nothing in the app builds it since LIST-28)
**Group:** Lists
**Status:** active
**Last reviewed:** 2026-12-30 (LIST-34: one card of rows, press and hold to move, Add people in the menu)
**Spec:** [orbit-lists](../orbit-lists/README.md): LIST-07 (defined 2026-10-08, amended 2026-11-10), LIST-20, LIST-22, LIST-23, LIST-28, LIST-30, LIST-33, LIST-34, BULK-05; PRIV-03 in [privacy-and-lock](../privacy-and-lock/README.md)

---

## Reached from

- Home: the Lists icon in the app bar
- New list, when it was opened from here: after Create, or on leaving it

## What the user sees

- App bar: Back and "Lists"
- One card of rows, one row per list, in Home's order, a hairline between rows: the name, a second line, and "More actions for {list}" (LIST-34; until 2026-12-30 each list was its own card, and each row also drew a drag handle, "Reorder list", and a "+", "Add people to {list}"). The second line is what the list does, then who is on it, in words: "Every 14 days · 12 people", "Every 7 days · 1 person", "Recently added · 30 days · 4 people", and "Every 14 days · No one yet" for a list with nobody on it (Home's words for an empty list). What the list does is a regular list's rhythm as its interval, whatever rule it runs ("Every 14 days"; "Every 3 days" for a Late night list and "Every day" for Energize, LIST-30), or a smart list's rule, not its interval ("Recently added · 30 days", "Never called"), which is what tells a list that fills itself apart, on screen and to TalkBack (LIST-07; until 2026-10-08 a "Smart list" chip also said so). A list with no rhythm to say shows the count alone ("12 people", "No one yet"). When the stored rhythm cannot be decoded the line is "Couldn't read this list's rhythm", alone, with no count (the deck fails on the same data). When a smart list's rule is missing or cannot be decoded the line is "Couldn't read this list's rule", alone, with no count: such a list cannot fill itself (until 2026-11-10 its row showed the count alone, "12 people", like a working list). The count's number and noun never split across a wrap ("2 people" keeps together, a no-break space in `lists_row_members`). TalkBack hears the row as one node: the name, then the line once. Until 2026-10-08 the count was a bare number in an accent pill after the name, left out at zero (rules.md Design 9)
- A foot note, once there are two lists to order: "Press and hold a list to move it. Lists higher up show first on home." (LIST-33; "Drag to reorder" until 2026-12-30, when the handle went, LIST-34)
- "Archived (2)", in body type and only when something is archived (LIST-33), which expands to the archived lists, each with "Restore", a delete control ("Delete {list}") and a settings control ("List settings for {list}")
- A floating "New list" button when lists exist, centred in the body when there are none (LIST-20). It is the screen's one accent (rules.md Design 5), again since the rows' accent count pills went on 2026-10-08

## Actions and menus

- Tap a row: opens that list's Card view, as on Home (LIST-23)
- Press and hold a row, then drag, to reorder; the order is Home's order. "Move up" and "Move down" in the menu do the same for TalkBack and keyboards (LIST-34)
- "More actions for {list}", in order: "Add people" (regular lists only; it opens the Add people picker for that list, as on Home's long-press menu, LIST-34), "Rename" (a dialog, "Rename list", with "Save" and "Cancel"; the name is masked under the curtain), "List settings", "Pause nudges" (or "Resume nudges" while they are paused; "Nudges paused." / "Nudges on."), "Move up", "Move down", then after a divider "Archive" with the line "Hides {list} from home. You can restore it.": "List archived." with Undo
- "New list" opens New list, step by step (LIST-28): how to start, the name, how often, the people, then "Create list". Create returns here with "Created {name}." and the new list last in the order, scrolled into view (not when the older `lists?openCreate=true` link opened New list before this screen had loaded its lists, since it cannot then tell the new list from the old). Until 2026-10-07 it opened a create sheet here, and Create opened the new list's List settings
- Archived lists: "Restore" ("List restored."); the delete control asks "Delete this list?" / "This removes the list. People stay in your contacts." with "Delete" and "Keep", then "List deleted." with Undo, the delete held until the snackbar goes; the settings control opens List settings
- A change that could not be saved says "Couldn't save your change" and shows no success message

## States

- Loading: a quiet skeleton, never "No lists yet" before the lists are known
- Empty: "No lists yet" / "Add a list to start grouping the people you want to stay in touch with." with "New list"
- Error: "Orbit couldn't load your lists" / "Nothing is lost. Try again in a moment." with Try again (LIST-22)
- Privacy curtain: list names read "List" in rows, in the archived section and in the rename dialog (PRIV-03)

## Leads to

- Card view (tap a row); Back returns here
- The Add people picker (the menu's "Add people"); it returns here with "Added 3 people to {list}" and Undo
- List settings (the menu, an archived row); Done or Back returns here
- New list ("New list"); Create, or leaving it, returns here
- Back returns to Home

## Tests that pin it

- `ListsManagerViewModelTest` (archive, restore, delete with undo, reorder, the nudge toggle, the failure path, the rhythm line for every rule type and its unreadable case, which the row is told is an error; added 2026-11-10: a smart list's malformed, unknown or missing rule reads "Couldn't read this list's rule" as that error, and a readable rule stays readable), `RuleParamsResolutionTest` (the resolver shared with List settings)
- `ListRowMenuOrderTest` (menu order, and the same pause and resume words as Home; added 2026-12-30: "Add people" first for a list filled by hand)
- `ListsManagerScreenTest` (added 2026-12-30: the menu's "Add people" opens the picker for that list, a row draws no "+" and no drag handle, and a smart list's menu has no Add people; a hold let go without moving does not open the list; added 2026-12-17: no hint with one list and no "Archived (0)", both with two lists and one archived, LIST-33; a row tap, "List settings" and "New list" go to different places; "New list" is handed to the caller, which opens New list; a new list is scrolled into view, and the lists first shown and a restored one are not; added 2026-10-08: a smart list's row shows its rule and no "Smart list" chip, and every row's line ends with the count in words, "1 person" and "No one yet" included, alone when there is no rhythm, never after the unreadable-rhythm line, with no count pill and the line heard once; added 2026-11-10: a smart list's unreadable rule shows "Couldn't read this list's rule" alone, with no count)
- `OrbitNavHostTest` (a row tap opens the deck and "List settings" opens List settings, LIST-23; "New list" opens New list and leaving it returns here, and `lists?openCreate=true` opens it once, LIST-28)
- Gallery previews: `ListsManagerContentPreview`, `ListsManagerReadyPreview`, `ListRowPreviewLightStatic`, `ListRowPreviewDarkSmart`, `ArchivedListRowPreviewLight`, `RenameListDialogLightPreview`, `DeleteListDialogLightPreview`, the Loading, Error and archived-expanded previews, with the curtain pass
