# privacy

**Status:** in-progress (was `privacy-and-lock` until 2026-04-28)
**Last reviewed:** 2026-10-07 (the notification after a call, NOTIF-16, in the surfaces table)
**Ground truth:**
- Code: `android/app/src/main/java/app/orbit/data/keystore/DatabaseKeyProvider.kt` (Keystore + SQLCipher passphrase wrapping), `android/app/src/main/java/app/orbit/ui/components/PrivacyCurtain.kt` (quick-hide composable), `android/app/src/main/java/app/orbit/AppViewModel.kt` (privacy-curtain flow), `android/app/src/main/java/app/orbit/domain/export/` (`ExportService`, `ImportService`, `PassphraseEncryptor`, `ExportEnvelope`)
- Tests: `android/app/src/test/java/app/orbit/domain/export/ImportServiceTest.kt`, `android/app/src/test/java/app/orbit/ui/screens/settings/export/ImportViewModelTest.kt`; for the surfaces outside the app, `ListPromptWorkerTest` (lock screen, NOTIF-13), `PostCallNotifierTest` (the notification after a call's lock-screen version, NOTIF-16) and `LauncherShortcutsTest` (LAUNCH-01)

> **2026-04-28 scope change.** Biometric lock and the user-toggled "minimal mode" are removed from v1. ADR 0003 is superseded; the manifest permission, catalog entry, onboarding step, settings toggles, and DataStore keys are all deleted. Privacy substrate is now: encrypted-at-rest (SQLCipher + Keystore) plus auto quick-hide on focus loss. No user-facing privacy toggles.

---

## Product

### Why it exists

Orbit holds sensitive signal: who matters to the user, how often they reach out, their private notes. Recovery-context users in particular need to trust that a shoulder-surf, a lost phone, or a curious friend won't expose their relationships. Privacy is not a feature here — it is the substrate on which the rest of the app rests. If this fails, the product fails.

### User story

As a user, I trust that my data is encrypted on my device and never leaves it. When I switch apps or my phone is taken from me, list and contact names auto-anonymize so a glance can't reveal my relationships. (On a locked phone that holds for Orbit's nudges when my Android lock-screen setting hides sensitive content; see "Surfaces outside the app".) I can export my data at any time, encrypted with my own passphrase.

### Behavior

**Encrypted storage at rest.** All Room data encrypted via SQLCipher with a passphrase wrapped by an Android Keystore key. See ADR 0002. Notes, call history, list memberships all covered. Settings DataStore prefs are not PII and are not additionally encrypted.

iOS curtain (PRIV-03): when the scene stops being active (the app switcher, a call, the home screen), `AppModel.curtain` goes up before iOS takes the switcher's picture. Every name the app draws goes through `AppModel.name(_:)`: people read "Contact", lists "List", in text, screen titles, VoiceOver labels and the "Did you reach them?" question; avatars drop the photo and take their letters from "Contact"; a notice with a name shows its curtained twin, built with it (`named`); the list-name fields show "List" in place of what was typed, and the search boxes "Contact", keeping the words for when Orbit is back in front. Not verified on a phone: no Xcode in the cloud sessions that built it.

iOS: the iPhone app keeps its data in one JSON file written with iOS Data Protection's `.completeFileProtection`, so iOS keeps it encrypted whenever the phone is locked; the platform's own key, not a second one to manage. Its folder is excluded from iCloud and computer backups, so nothing leaves the phone by backup either (`ios/OrbitCore/Sources/OrbitCore/Data/OrbitData.swift`, `FilePersistence`).

**Quick-hide on focus loss.** When the app loses focus (home button, app switcher, incoming call), list names and contact names auto-anonymize everywhere they render: contact names to "Contact", list names to "List" (2026-06-09: list names stay masked because they are user-authored and relationship-revealing, but "Contact" was the wrong noun for them). Avatar inputs are masked alongside the text: initials derive from the masked name and contact photos are suppressed. Restores on focus regain. No config, always on.

- **PRIV-07: Phone numbers mask too** (2026-10-05). Contact detail shows "Number hidden" in place of the number under the curtain, and the row does not dial. A number identifies a person as surely as a name or a face; it was the one identifier still showing through. Note bodies, the lists line ("2 lists" under the curtain, no name; list chips until 2026-10-08, rules.md Design 9) and the add-note field follow the same rule on contact detail (see `features/contact-detail/README.md`). Implementation: `AppViewModel.privacyCurtainActive` (a `StateFlow<Boolean>` derived from foreground state) provides through `LocalPrivacyCurtain`; consumer composables apply the masking when `.current` is true.

**Manual export.** An encrypted file, protected by a password the user chooses (distinct from the Keystore-bound database passphrase; the app says "password" everywhere a person reads it, and "passphrase" survives only in code names). The export sheet asks for it twice ("Type it again"); the import sheet asks once, because a typo there just fails to decrypt with the calm "couldn't be read" snackbar; neither has a show/hide toggle. User-owned, shareable to another device for re-import. No automatic cloud backup. The flow and its states are specified in `features/settings/README.md` (SET-05, EXPORT-01 to EXPORT-03).

**Surfaces outside the app** (2026-10-05, UX rubric gate G6: the curtain covers every surface it says it does, and no more is claimed). The curtain is a state of Orbit's own window; the surfaces Android draws for Orbit follow their own rules, set here:

| Surface | What it can show | Rule |
|---|---|---|
| Orbit, in the app switcher or after focus loss | "Contact" and "List" in place of names; no photos | PRIV-03 (the curtain); release builds also block the switcher's thumbnail (PRIV-04) |
| Lock screen, sensitive content hidden | "Someone is ready when you are. Want to call?" Nothing else: no person, list name, note, face or action | NOTIF-13 |
| Lock screen, all content shown | The full nudge, as in the shade | The user's Android setting. Orbit marks every nudge sensitive (`VISIBILITY_PRIVATE`); whether to show sensitive content when locked is Android's choice to offer and the user's to make. Many phones ship showing it (reasoned, not checked on a device); see `features/notifications/README.md`, open questions |
| Notification shade, unlocked | The list's name and, once in a row, the list's next person: first name, face, "Call {first name}" | NOTIF-14, NOTIF-15 |
| Lock screen, sensitive content hidden, after a call | "How was your call?" / "Add a note while it's fresh." Nothing else: no person, list, note or face | NOTIF-16, by NOTIF-13's rule. With all content shown, the full version below |
| Notification shade after a call | "How was your call with {first name}?" / "Add a note while it's fresh."; no face, no list, no action | NOTIF-16: one per person, only for a call that just ended with someone on a list, gone once a note is written or the call is dismissed |
| Home-screen widgets | Person names and faces, or, per widget, "Contact" and a plain circle; never a list name | The user placed the widget on a home screen that is behind the phone's lock, and chose for each widget whether it shows names and faces (WIDGET-15, `features/widgets/README.md`). Widget settings, which shows list names, is Orbit's window and carries the curtain (PRIV-03, PRIV-04) |
| Launcher long-press and pinned shortcuts | "Call next" and "Search" only | LAUNCH-01: fixed words, never a person or a list, because anyone holding the unlocked phone can read them |

Outside the app, a list name appears only in that list's nudge: in the shade, and on the lock screen only where the user's Android setting shows all content. Person names appear on the widgets and in nudges, surfaces the user placed or scheduled, and, since 2026-10-07, in the notification after a call (NOTIF-16), which has its own channel to turn off; never in a launcher shortcut.

**No cloud sync. No analytics. No telemetry.** Per PRD §v1 Scope and §Privacy & Security.

**Requirements** (2026-10-05; these record what the code already cites):

- **PRIV-03: The privacy curtain.** When Orbit loses focus, contact names render as "Contact" and list names as "List" everywhere they appear, TalkBack labels, text fields and screen titles included (a label is spoken aloud; `ContactDetailCurtainTest` checks Contact detail's whole semantics tree, and the preview gallery run with `-Porbit.screenshots.curtain` checks every preview and writes `build/screenshots/curtain-report.md`), avatar initials derive from the masked name and photos are withheld; restored on focus. Always on.
- **PRIV-04: No thumbnail in the app switcher.** `FLAG_SECURE` on `MainActivity` in release builds, so recents and screen recordings cannot capture names. Debug builds keep screenshots for review. Release-build only, and verified on a release build or device, not by a JVM test: `testDebugUnitTest` runs the debug variant, which skips the flag, so a Robolectric assertion would pass or fail for the wrong reason.
- **PRIV-05: Orbit never places a call itself.** Every dial is `ACTION_DIAL`, which opens the dialer with the number filled in; the user places the call. Orbit holds no `CALL_PHONE` permission.

### Acceptance criteria

- [ ] Quick-hide triggers on `onPause` / `ON_STOP`, restores on `onResume` / `ON_START`, verified manually and via `adb shell input keyevent HOME`.
- [ ] Encrypted Room DB file is unreadable by `sqlite3` CLI on a rooted device.
- [x] Export produces a file that re-imports cleanly: JVM round-trip (`ImportServiceTest`, `ImportViewModelTest`); not verified on a second device.
- [ ] Data Safety form reflects: local-only, encrypted, user-exportable, no cloud sync.
- [ ] Widgets never show a list name; they show person names and faces (corrected 2026-10-05: this used to say the widget masks names when the app is backgrounded, which it has not done since minimal mode was cut on 2026-04-28; see "Surfaces outside the app").
- [x] Every nudge has a lock-screen version with no names, lists, notes or faces (NOTIF-13, `ListPromptWorkerTest`).
- [x] Launcher shortcuts name no person and no list (LAUNCH-01, `LauncherShortcutsTest`).
- [ ] FLAG_SECURE is set on `MainActivity` in release builds so the recents thumbnail can't leak names. (Already shipped.)

### Not in scope

- In-app PIN or biometric lock. Removed 2026-04-28; reopening this requires a successor ADR.
- User-toggled "minimal mode". Removed 2026-04-28 — quick-hide on focus loss is the always-on equivalent.
- Self-destruct / panic-wipe feature. Deletion is explicit from Settings only.
- Cloud backup. Local-only in v1.
- Telemetry, even anonymous. Zero in v1.
- Per-list encryption passphrase. One DB passphrase covers all.

### Open product questions

- ~~Export passphrase UI: require confirmation re-entry, or single-entry with visibility toggle?~~ Resolved 2026-10-06 by what shipped: the export sheet asks for the password twice, the import sheet once, and neither has a visibility toggle (`ExportPassphraseSheet`, `ImportPassphraseSheet`). A second field catches the typo that would lock a backup for good; on import a typo is caught by the decryption itself.

---

## Technical

### Architecture

- **`DatabaseKeyProvider`** — wraps + unwraps the SQLCipher passphrase via an Android Keystore AES-GCM key. `setUserAuthenticationRequired(false)` (no biometric gate). Single class in the codebase that ever handles the plaintext passphrase. See ADR 0002.
- **`PrivacyCurtain` (composable + `LocalPrivacyCurtain` CompositionLocal)** — renders names as the literal string "Contact" when active. Driven by `AppViewModel.privacyCurtainActive`, which is `StateFlow<Boolean>` over `MainActivity`'s lifecycle (`ON_STOP` → true, `ON_START` → false). `staticCompositionLocalOf` because the value changes infrequently.
- **`EncryptedDatabase`** — SQLCipher `SupportFactory` wired to Room. Passphrase unwrapped from DataStore via Keystore key on DB open per ADR 0002.
- **`ExportService`** — snapshots all Room tables into an `ExportEnvelope` (kotlinx-serialization JSON), encrypts via `PassphraseEncryptor` (PBKDF2WithHmacSHA256, 120k iterations → AES-256-GCM, versioned `OrbiExp1` binary format — raw `javax.crypto`, no Jetpack Security dependency), writes via SAF (`Intent.ACTION_CREATE_DOCUMENT`).
- **`ImportService`** — inverse: SAF Uri + passphrase → decrypt → version check → explicit confirm → apply. Wrong passphrase / unreadable file / newer envelope version each surface distinct outcomes.

### Data model

No new Room entities. No DataStore flags introduced by this feature in v1.

### Permissions / integrations

- **Android Keystore:** AES-GCM key wrapping the SQLCipher passphrase.
- **`javax.crypto` (platform):** PBKDF2 + AES-GCM for export encryption — Jetpack Security was not adopted; `PassphraseEncryptor` is the single crypto site for exports.
- **Storage Access Framework:** export / import file pickers.

### Known gotchas

- The privacy-curtain `CompositionLocal` value must be threaded from `MainActivity.setContent` so every screen reads the same source. A per-screen ViewModel state flow would create a one-frame "flash of name" before the flow update arrives.
- The recents screenshot: `FLAG_SECURE` on `MainActivity` (release builds only — debug screenshots keep flowing for the screenshot-review workflow).
- Deleting all data must cancel all enqueued WorkManager jobs **before** the wipe. The Keystore key and wrapped passphrase are deliberately **not** revoked (decided in `ResetService.kt`): the Room connection stays open for the rest of the process and the encrypted DB file persists, so revoking the key would brick the next launch rather than reset it — and post-wipe the key protects empty tables. Rotating key + passphrase + DB file together needs a close-and-reopen flow v1 doesn't have. See `features/settings/README.md` §Known gotchas.

### Not in scope (technical)

- Custom crypto. SQLCipher for the database and the platform's `javax.crypto` (PBKDF2 + AES-GCM, `PassphraseEncryptor`) for exports; no hand-rolled primitives. (Until 2026-10-06 this line named Jetpack Security, which was never adopted; see Architecture and the resolved question below.)
- Syncing the Keystore key across devices. One device, one key.
- Hardware-backed attestation. Not needed for a local-first app.

### Open technical questions

- ~~Export encryption library: Jetpack Security `EncryptedFile` vs raw `Cipher` with AES-GCM?~~ Resolved: raw `Cipher` AES-GCM via `PassphraseEncryptor` (versioned binary format, no extra dependency).
- ~~PBKDF2 iteration count?~~ Resolved: 120,000 (`PassphraseEncryptor.DEFAULT_ITERATIONS`); the count is stored in the file header so it can rise without breaking old exports.
