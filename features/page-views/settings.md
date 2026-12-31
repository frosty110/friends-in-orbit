# Settings

**Route:** `settings`
**Group:** Settings & data
**Status:** active
**Last reviewed:** 2026-12-31 (SET-19: Update Orbit)
**Spec:** [settings](../settings/README.md): SET-09, SET-10, SET-11, SET-12, SET-13, SET-14, SET-15, SET-16, SET-17, SET-18, SET-19, EXPORT-01 to EXPORT-03 and PICK-07 (defined this round); [privacy-and-lock](../privacy-and-lock/README.md)

---

## Reached from

- Home: the Settings icon in the app bar
- "Open settings" on the call log notices of Card view, Browse, Contact detail and Call history

## What the user sees

- App bar: Back and "Settings", or the open page's name
- The index (SET-18): when a permission needs you, a tinted notice first, "1 permission needs you" (one tap to Permissions); then five rows, each with where it stands: "Appearance" ("Warm · follows your phone's light or dark"), "Permissions" ("2 of 3 allowed" or "All allowed"), "Contacts and calls" ("Last synced 5 minutes ago"), "Data" ("Back up, restore or start over"), "About" ("Version 1.4.0")
- Under the index, in builds from GitHub only (SET-19): "Get the newest build from GitHub" over "Update Orbit"
- The pages it opens:
  - "Appearance": "Theme", with no line under it (SET-15): Warm, Cool, Forest, Plum, Mono, and Wallpaper, which follows the phone's wallpaper, three to a row; "Light & dark": System, Light, Dark (one choice, announced as radio buttons); "Accent": "Match theme" or "Custom accent" with a slider whose track shows the hues and whose thumb is the colour you'll get (SET-16; TalkBack says the colour, "Teal")
  - "Permissions": Contacts, Call log and Notifications, each led by a check (allowed) or an exclamation (not), with its state: "Allowed"; "Not allowed", the row ending in "Allow"; or "Off in your phone's settings", the row ending in "Open phone settings", shown only once the phone was asked (SET-12, SET-17). Notifications also read as off when the phone has them switched off for Orbit (SET-14). Under them: "Orbit reads contacts and calls to know who you've talked to, and only on this phone."
  - "Contacts and calls": the index's notice when a permission is not allowed (Call history's "Open settings" can return here); "Call log    Last synced 5 minutes ago" and "Contacts    Never synced" over one "Sync now"; "Import range" / "How far back to read": "1 month", "3 months", "6 months" or "1 year"; then "Call history" ("Calls with the people in your contacts"), "Groups when adding people" ("Where Commonly called, Rarely called and the others begin", SET-10) and "Ignored", with "3 ignored" or "No one ignored"
  - "Groups when adding people", opened from Contacts and calls: below
  - "Data": "Export your data" ("An encrypted file, protected by a password") and "Import backup" ("Replace what's here with an exported file") in one card; "Reset Orbit" ("Erase every list, person, and note on this phone") alone in a card below
  - "About": "Orbit" with "Version 1.4.0", "Send feedback", "Privacy policy" ("Read how Orbit handles your data"), the promise "Everything stays on your phone: no cloud, no tracking." (SET-13), "Source code", "Open source licenses" ("What we built on")
- Every row that opens something is one row (`SettingsNavRow`): a title, an optional sub, and a caret; no row leads with an icon but a permission's status mark and the index's notice. "Reset Orbit" alone keeps its own look, its title in danger and no caret (SET-15)
- Nothing on the page is in the accent but the small spinner while a sync runs, and on Appearance the swatches and the accent dial, which show the colours they choose: the Sync now button is secondary (a sync is maintenance, not the screen's job), and the dialogs' confirming buttons carry their own

## Actions and menus

- Back (gesture or arrow) goes up one page, Groups to Contacts and calls and any page to the index, before it leaves Settings; the open page survives rotation
- Theme, light and dark, and the accent apply live and persist as you change them; the widgets follow
- A permission row that needs you is one tap: "Allow" asks the phone for the permission; "Open phone settings" opens Orbit's page in the phone's settings (for notifications switched off on Android 12, the phone's notification settings for Orbit). Granting Contacts or Call log, here or in the phone's settings, starts a sync at once
- "Sync now" reads both sources (each only if allowed), reads "Syncing…" while either runs, and the row then says when each last synced ("Last synced just now", "5 minutes ago", "2 hours ago", then days)
- An import range chip persists at once; choosing a longer range re-reads the call log that far back. If the choice cannot be saved, "Couldn't save your change" and the range stays as it was
- "Groups when adding people" opens a page: "When you add people to a list, Orbit sorts your contacts into these groups. Choose where each one begins.", a number wheel per group under a sentence ("Commonly called: the top 20%", "Rarely called: the bottom 50%", "Recently added: the last 30 days", "Long gap: no call in 90 days"). It saves as you go: a value when its wheel settles (or, if you leave mid-turn, the number it shows then); a failed write says "Couldn't save your change". While the two percentages overlap, "These two groups overlap: together they can't be more than 100%. Nothing is saved until they fit." and nothing is written. "Back to the usual groups" puts back the defaults (disabled when they already are); rotation keeps the edits
- "Ignored" opens the Ignored screen; "Call history" opens Call history
- "Export your data" opens a sheet: "Export your data" / "We'll save an encrypted file of your lists, people, call history, notes, and custom schedules. Pick a strong password: we don't store it, and we can't recover it.", "Password" ("At least 8 characters."), "Type it again", "Export"; then the phone's save dialog; "Saved your encrypted backup." or "Couldn't save the file." (the row is the retry)
- "Import backup" opens the phone's file picker, then "Open your backup" / "Enter the password you chose when you exported this file.", then asks "Restore this backup?" / "This replaces everything in Orbit with the backup: 4 lists and 52 people. What's on this phone now will be erased." with "Replace" and "Cancel". Outcomes: "Backup restored.", "That file couldn't be read. Check it's an Orbit backup.", "This backup was made by a newer version of Orbit. Update Orbit first.", "Couldn't restore the backup. Nothing was changed."
- While an export, an import or a reset runs, Export, Import and Reset are disabled: the busy row reads "Saving…", "Checking the file…", "Restoring…" or "Resetting…", and the other two read "Waiting for the backup to finish" (during an export or an import) or "Waiting for the reset to finish" (during a reset)
- "Reset Orbit" asks "Reset Orbit?" / "Every list, person, note, and call record on this phone will be erased. Your phone's own contacts and call log are not touched." with "Reset" and "Cancel". While it runs the row reads "Resetting…" and Back is held. A reset finishes even if you leave the screen, clears the widgets at once, and restarts Orbit into onboarding, even if you had left Settings or Orbit was in the background when it finished; "Couldn't finish the reset. Try again." shows wherever you are if it could not
- "Update Orbit" looks on GitHub ("Looking for a newer build…"), then downloads ("Downloading build 33: 12 of 82 MB. Keep Orbit open.", with "Cancel") and installs ("Installing build 33. Orbit will close; open it again in a moment."). Nothing newer: "You have the newest build". First time: "Build 33 is out. To install it, allow Orbit to install apps in your phone's settings." with "Open phone settings", and it carries on when you come back. If the phone wants a yes: "Build 33 is ready to install" with "Install"
- An update that can't go in says why: signed with a different key ("Export your data first, then uninstall Orbit, install the new build and import your backup.", with "Open the download page"); "Couldn't check for a newer build.", "The download didn't finish.", "Your phone didn't install the update.", each with "Nothing was changed." and "Try again"; or "There isn't enough space on your phone for the update."
- "Send feedback" opens your mail app; "Privacy policy" and "Source code" open the browser; "Open source licenses" opens the list, with "Close"

## States

- Loading: the app bar alone, never a flash of default values (SET-09)
- Error: "Orbit couldn't load your settings" / "Nothing is lost. Try again in a moment." with Try again (SET-11)
- Each permission row shows one of its three states; the sync row reads "Never synced" before a first sync
- Privacy curtain: nothing on this screen names a person or a list, so nothing changes

## Leads to

- Its own pages (above); Ignored and Call history, from which Back returns to Contacts and calls
- The phone's permission dialogs, Orbit's page in the phone's settings, the phone's save and open dialogs
- The browser ("Privacy policy", "Source code") and the mail app ("Send feedback")
- Onboarding's Welcome, after a reset
- Back returns to Home, or to the screen whose notice opened Settings

## Tests that pin it

- `SettingsViewModelTest` (permission states, including never asked and granted while away; a sync on grant; the import range, its re-read and a failed write; Error and recovery; the reset as in flight, outliving the screen, and its failure staying off the screen's snackbar; appearance writes)
- `SettingsDataRowsTest` (what the disabled Data rows say during an export, an import and a reset)
- `SettingsNavRowTest` (the shared row: one tap when it opens something, none when it only states something, refused while busy, and 48dp tall with a title alone; SET-15)
- `SettingsPagesTest` (the index's notice, Back up a page, a permission fixed from its row, Groups saving as you go; SET-17, SET-18), `SettingsImportRangeTest`
- `PermissionRowActionTest`, `PickerThresholdsValidationTest`
- `AppUpdaterTest`, `DevBuildTest` (the update, SET-19)
- `ExportViewModelTest` (added this round), `ImportViewModelTest`, `ImportServiceTest`, `ResetServiceTest` (the wipe's order, and its outcome read after the fact), `AppViewModelTest` (the outcome handed to the Activity), `AppPrefsTest`, `PassphraseEncryptorTest`, `RelativeTimeTest` (the sync rows' wording)
- Gallery previews: `SettingsContentPreview`, `SettingsContentUpdatePreview`, `UpdateCardPreview`, `UpdateCardDownloadingPreview`, `UpdateCardDifferentKeyPreview`, `SettingsPermissionsPreview`, `SettingsContentGrantedSyncingPreview`, `SettingsGroupsPreview`, `SettingsDataSavingPreview`, `SettingsContentResettingPreview`, `AppearanceSectionPreview`, `PermissionsRowPreview`, `ThresholdWheelRowLightPreview`, `ExportPassphraseSheetLightPreview`, `ImportPassphraseSheetLightPreview`, `ImportConfirmDialogPreview`, `AboutSectionPreview`, `LicensesDialogPreview`
