# Orbit for iPhone

**Status:** every step of the plan below is built and CI compiles it; nobody has run it on an iPhone yet, and each spec's iOS line lists what is not ported.
**Last reviewed:** 2026-12-30

Native SwiftUI, iOS 17 and later, iPhone only. It reads the same product
specs as the Android app in [`../android/`](../android/) and is built in
reviewable steps, each one a pull request that CI builds.

**What CI checks, and what it cannot.** The `iOS CI` workflow runs the
OrbitCore tests and builds the app for the simulator on a macOS runner. Nobody
has run the app on an iPhone yet. Cloud sessions have no Xcode, so a change
here is "built by CI" at best until someone runs it on a device.

## How it learns about calls

iOS gives apps no call history. CallKit's `CXCallObserver` reports that a call
started, connected or ended, never who it was with. So the iPhone app logs the
calls it starts: tapping Call records who you called, and when you come back
Orbit asks "Did you reach Kai?". The full behaviour is CALL-08 to CALL-12 in
[`call-detection`](../features/call-detection/README.md#behavior). It sits
behind one protocol, `CallLoggingPolicy`, so another approach can replace it
without touching the screens.

## What is shared and what is not

| Path | Role for the iPhone app |
|---|---|
| [`../features/`](../features/INDEX.md) | What each feature does. Platform differences are written into the feature's README as `Android:` and `iOS:` labels, never as a second spec. |
| [`../features/_foundations/rules.md`](../features/_foundations/rules.md) | The numbered rules. Its [Platforms](../features/_foundations/rules.md#platforms) section maps Android terms to their iOS equivalents. |
| [`../design/`](../design/) | Colour and type tokens, fonts, icons. `design/colors_and_type.css` is the source `Orbit/UI/Theme/OrbitTheme.swift` copies. |
| [`../vision/`](../vision/README.md) | Screen boards and prototypes. |
| [`../docs/`](../docs/) | Release and store material. The current files are for Google Play; App Store material goes in `docs/ios/` when it exists. |

No code is shared. The domain layer is ported to Swift, with the feature specs
as the contract between the two apps. Stored JSON uses Android's format (rule
params carry the same `"type"` discriminator and field names), so exported data
can move between the platforms later. Kotlin Multiplatform was considered and
left for later: it would restructure `android/` into shared and app modules.

## Layout

```
ios/
  project.yml            XcodeGen spec; Orbit.xcodeproj is generated, not committed
  Orbit/                 the app target
    App/                 entry point, wiring
    UI/                  SwiftUI screens and the theme      (PII-free: no logging)
    Data/                the Contacts framework read        (PII-free: no logging)
  OrbitCore/             Swift package: domain and storage, tested with `swift test`
    Sources/OrbitCore/
      Domain/            rule engine, call logging policy,  (PII-free: no logging)
                         the models, the card's ordering and moves
      Data/              OrbitRepository, saved data,       (PII-free: no logging)
                         contact import, phone numbers
    Tests/OrbitCoreTests/
```

Still to come, with the steps that need them: `Nav/` (PII-free) and `Notify/`
for notifications, which may log structured, non-PII events.

**Storage.** One `OrbitData` value holds everything (a few hundred people and
their calls), saved whole and atomically as JSON by `FilePersistence`: iOS
Data Protection keeps the file encrypted while the phone is locked, and its
folder is excluded from backups (privacy-and-lock). `OrbitRepository` is the
one place that changes data: each change is made to a copy, saved, and only
then becomes current, so a failed save throws to the screen and changes
nothing (rules.md Code 3).

The layer names mirror `android/app/src/main/java/app/orbit/` on purpose.
`scripts/check-conventions.py` treats any folder under `ios/` named `UI`,
`Domain`, `Data` or `Nav` as a PII-bearing layer (rules.md Code 4): a `print`,
`NSLog`, `os_log`, `debugPrint`, `dump` or a new `Logger` there fails the
check. It also checks rule citations, requirement IDs and badges (rules.md
Design 9) in every Swift file. If you add a layer with another name, change the
checker in the same commit.

## The steps

1. **Done (PR 29):** the OrbitCore package with the rule engine (a port of
   Android's three engines, params JSON, overrides, "How often") and the
   call-logging policy, with their tests; the app target with the theme and a
   first Home that says plainly the app is still being built; CI for both.
2. **Done (PR 30):** storage and contacts. The models, `OrbitRepository`
   and its saved file, the address-book read and merge, the card's ordering
   (a port of `SurfaceOrder`) and its moves (Later, Sooner, a logged call
   rescheduling every list), with tests.
3. **Done (PR 31):** Card View and the Call button: one person at a
   time, Later and Sooner, Log a connection, and the confirm-on-return prompt
   from CALL-10 ("Did you reach X?"), with CallKit telling the app whether the
   call connected. The swipe, undo and the curtain came in later PRs.
4. **Done (PR 31):** Home for real: first run (contacts, then a first
   list), one card per list with its next person, and the week row (HOME-15).
   Not yet: the Week screen, so the rows don't open anything.
5. **Done (PR 32):** Browse (one list in order, with search),
   Contact detail, Call history, Lists (rename, How often, archive and
   restore) and Settings (contacts access, About). Each spec's iOS line
   says what is not ported yet.
6. Notifications and widgets. **Nudges done (PR 33):** each list's days
   and times, sent as repeating notifications that name no one (iOS can't
   run code at the slot to pick a person). **Widget done in this step:**
   "Next call" and "Call suggestions", fed by a snapshot the app writes to
   the App Group folder; Call goes through Orbit so the call is logged.

Each step updates this list and the feature specs it touches.

## Working on it

From the repo root, with Xcode and [XcodeGen](https://github.com/yonaskolb/XcodeGen)
installed (`brew install xcodegen`). Generating also writes `ios/Support/`
(the Info.plists and the App Group entitlements, from `project.yml`); it is
not committed. To run the widget on a device, pick a team in Xcode and
register the App Group `group.io.github.frosty110.orbit` for both targets.

```sh
yarn ios:test       # OrbitCore tests (swift test); needs no simulator
yarn ios:generate   # write ios/Orbit.xcodeproj from ios/project.yml
yarn ios:open       # generate, then open in Xcode
yarn ios:build      # generate, then build for the simulator
```

Inter, the app's typeface, is bundled in `ios/Orbit/Resources/Fonts` (the same files as
Android's `res/font`, with their OFL licence) and registered for the app and the widget.

## Verifying

Cloud and web sessions have no Xcode, the same way they have no Android SDK.
Use the phrasings in [`CLAUDE.md`](../CLAUDE.md#verification--the-rule-that-matters-most):
"Not verified: no Xcode in this environment" when you could not build, and
"CI builds it" when the `iOS CI` run passed but nothing ran on a device.
