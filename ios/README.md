# Orbit for iPhone

**Status:** not started. This folder holds the plan for the layout, so the
first commit of real code lands in the right place.
**Last reviewed:** 2026-12-25

The iPhone app has not been started on purpose. One product decision comes
first: **how the iPhone app learns that a call happened.** iOS gives apps no
way to read call history. CallKit's `CXCallObserver` reports that a call
started, connected or ended, but not who it was with. The Android app's
call-log import ([`call-detection`](../features/call-detection/README.md)),
the "in touch" rhythm on Home and the call history all depend on knowing who
was called. The iPhone version has to either log the calls you start from
inside Orbit, or ask you after a call ends, or both. That changes Home, call
history and onboarding, so it is decided in the feature specs before any Swift
is written.

## What is shared and what is not

The Android app lives in [`../android/`](../android/) and this app will live
here. Everything else in the repo describes the product, not one platform, and
both apps read it:

| Path | Role for the iPhone app |
|---|---|
| [`../features/`](../features/INDEX.md) | What each feature does. Platform differences are written into the feature's README as `Android:` and `iOS:` labels, never as a second spec. |
| [`../features/_foundations/rules.md`](../features/_foundations/rules.md) | The numbered rules. Its [Platforms](../features/_foundations/rules.md#platforms) section maps Android terms to their iOS equivalents. |
| [`../design/`](../design/) | Colour and type tokens, fonts, icons. `design/colors_and_type.css` is the source both themes copy from. |
| [`../vision/`](../vision/README.md) | Screen boards and prototypes. |
| [`../docs/`](../docs/) | Release and store material. The current files are for Google Play; App Store material goes in `docs/ios/` when it exists. |

Nothing is shared as code. The domain logic will be written again in Swift,
with the feature specs as the contract between the two apps. Sharing Kotlin
through Kotlin Multiplatform was considered and left for later: it would mean
restructuring `android/` into shared and app modules, which is a much larger
change than adding this folder.

## Planned layout

```
ios/
  Orbit.xcodeproj
  Orbit/
    App/        app entry point, dependency wiring
    UI/         SwiftUI screens and components    (PII-free: no logging)
    Domain/     rule engine, models, use cases    (PII-free: no logging)
    Data/       storage, Contacts, CallKit        (PII-free: no logging)
    Nav/        navigation                        (PII-free: no logging)
    Notify/     notifications (structured, non-PII logging allowed)
  OrbitTests/
```

The layer names mirror `android/app/src/main/java/app/orbit/` on purpose.
`scripts/check-conventions.py` already treats `UI`, `Domain`, `Data` and `Nav`
under `ios/` as PII-bearing layers (rules.md Code 4): a `print`, `NSLog`,
`os_log`, `debugPrint`, `dump` or a new `Logger` there fails the check. It also
checks rule citations, requirement IDs and badges (rules.md Design 9) in Swift
files. If you pick other folder names, change the checker in the same commit.

## Tooling

From the repo root, once `Orbit.xcodeproj` exists:

```sh
yarn ios:open    # open the project in Xcode
yarn ios:build   # build for the simulator
yarn ios:test    # run the unit tests on the first available iPhone simulator
```

CI: [`.github/workflows/ios.yml`](../.github/workflows/ios.yml) runs on changes
under `ios/`. Until the Xcode project exists it reports that there is nothing
to build and passes.

## Verifying

Cloud and web sessions have no Xcode, the same way they have no Android SDK.
Use the phrasings in [`CLAUDE.md`](../CLAUDE.md#verification--the-rule-that-matters-most):
"Not verified: no Xcode in this environment" when you could not build.
