# Orbit

An Android app for calling the people you keep meaning to call. An iPhone version is being built in [`ios/`](ios/README.md).

Orbit organizes your contacts into mood and context-based lists and surfaces one person at a time with a simple yes-or-no decision — removing the "who should I call right now?" friction so reaching out happens more often.

> The call that makes your day can make someone else's. You deserve to be the one who reaches out.

## Download the app

Grab the latest sideloadable APK from the project's **[Releases page](https://github.com/frosty110/friends-in-orbit/releases)**.

On your phone, open the most recent release, tap the `.apk` asset, and allow installation from unknown sources once. No laptop, adb, or USB cable needed: release assets download without a login. These are debug builds (`io.github.frosty110.orbit.debug`) for testing, not the Play Store build, and they install beside it.

A fresh build is published automatically on every merge to `main` that changes `android/` (the
**Release APK** workflow), so the newest release is always the latest app code. Maintainers can also cut an
off-cycle build by hand from GitHub → Actions → "Release APK" → Run workflow.

### Staying up to date

In Orbit, open **Settings** and tap **Update Orbit**. It finds the newest dev build on the Releases page, downloads it (about 80 MB) and installs it over the one you have, keeping your lists and notes. The first time, your phone asks you to let Orbit install apps. Nothing is contacted until you tap (SET-19 in [`features/settings`](features/settings/README.md)).

This works between builds signed with the same key, which is every dev build while the signing secret below is set. Only dev builds have the button and the internet access it needs; the store build has neither.

To be told about new builds instead of looking, let an updater watch the Releases page:

1. Install [Obtainium](https://github.com/ImranR98/Obtainium), a free, open-source app that installs and updates apps from their GitHub releases.
2. In Obtainium, tap **Add app** and enter `https://github.com/frosty110/friends-in-orbit`.
3. Turn on **Include prereleases**: dev builds are marked as prereleases so they never pose as a store release.
4. Tap **Add**. Obtainium installs the newest dev build and offers each new one as an update.

Each release's notes end with its signing certificate's SHA-256. Builds with the same fingerprint update each other.

**Switching from a build signed with a throwaway key** (its release notes say so): the first shared-key build cannot install over it. Once: Settings → Export your data, uninstall Orbit, install the new build, then Settings → Import backup.

**For maintainers:** the key lives in the `ORBIT_DEV_KEYSTORE_BASE64` repository secret (Settings → Secrets and variables → Actions), the base64 of a keystore that uses the standard debug credentials. Keep a copy of the keystore file somewhere safe: a new key means one more uninstall for everyone. If the secret is missing, builds still publish, signed with a throwaway key, and both the workflow run and the release notes say so. To make a new key:

```sh
keytool -genkeypair -keystore orbit-dev.keystore -storetype PKCS12 \
  -alias androiddebugkey -storepass android -keypass android \
  -keyalg RSA -keysize 2048 -validity 10950 -dname "CN=Orbit dev builds, O=Orbit"
base64 < orbit-dev.keystore | gh secret set ORBIT_DEV_KEYSTORE_BASE64 --repo frosty110/friends-in-orbit
```

## What it does

Orbit reads your call log and contacts (entirely on-device — nothing is transmitted off your phone) and lets you build lists around how you want to stay in touch. The rule engine surfaces who's "due" based on tunable cadences, and Card View serves them one at a time so you can call, skip, snooze, or pause without scrolling a giant address book.

### Status

Targeting a **v1.0.0** Play Store release. The UI shell and rule engine are in place; the Android integrations (Room persistence, call-log ingestion, contacts sync, notifications, widgets) are actively being wired. See [`features/INDEX.md`](features/INDEX.md) for the per-feature status map.

## Repository layout

| Path | What lives here |
| --- | --- |
| [`CLAUDE.md`](CLAUDE.md) | Working contract for AI sessions — read first if you're an agent. |
| [`android/`](android/) | The Android app: native Kotlin + Jetpack Compose. See [`android/README.md`](android/README.md). |
| [`ios/`](ios/) | The iPhone app: native SwiftUI, early. See [`ios/README.md`](ios/README.md) for the layout, the steps and what is done. |
| [`features/`](features/) | Canonical product + technical spec, one folder per feature, shared by both apps. Start at [`features/INDEX.md`](features/INDEX.md). |
| [`design/`](design/) | Design system, shared by both apps: color/type tokens, UI kits, fonts, icons. |
| [`docs/`](docs/) | Release process, store listing, privacy policy, data-safety + content-rating sources. Google Play today; App Store material goes in `docs/ios/`. |
| [`scripts/`](scripts/) | Build/release helper scripts (e.g. `smoke-test-release.sh`). |
| `package.json` | Convenience `yarn` shortcuts for on-device dev: `android:*` (`android:build`, `android:run`, `android:logcat`, …) and `ios:*`. |

## Tech stack

Android first. The iPhone app is in its first steps; iOS can't read call history, so it logs the calls you start from Orbit and confirms them when you come back ([`ios/README.md`](ios/README.md), CALL-08 to CALL-12 in [`call-detection`](features/call-detection/README.md)). Android: min SDK 31 (Android 12), Kotlin 2.0 + Jetpack Compose (Material 3), Room for storage, JDK 17 / AGP 8.7 / Gradle 8.11. Full summary in [`features/_foundations/stack.md`](features/_foundations/stack.md), with the catalog as ground truth in `android/gradle/libs.versions.toml`.

## Development

Build and run instructions live in [`android/README.md`](android/README.md). Quick on-device loop from the repo root:

```sh
yarn android:run      # assemble debug, install over USB, launch
yarn android:logcat   # tail the app's logs
```

### How changes get made

Most work here happens in AI sessions, so the process is written down rather than assumed:

- [`features/_foundations/development-cycle.md`](features/_foundations/development-cycle.md) — the loop (orient → plan → change → verify → document → land) and the definition of done.
- [`features/_foundations/rules.md`](features/_foundations/rules.md) — the numbered rules source comments cite (`rules.md §Design 3`), the citation conventions, and the tracked documentation debt.
- [`CLAUDE.md`](CLAUDE.md) — the short working contract an agent reads first.

### Conventions check

Rule citations, PII-free layers, and doc links are enforced by a dependency-free script, the same one CI runs on every change (the **Conventions** workflow):

```sh
python3 scripts/check-conventions.py
```

It scans Kotlin under `android/` and Swift under `ios/`. It fails on a `rules.md` citation that names no rule, a logging call in a PII-bearing layer (`ui`, `domain`, `data`, `nav` on Android; `UI`, `Domain`, `Data`, `Nav` on iOS), a badge (rules.md Design 9), or a dangling relative link in a Markdown file. Undocumented requirement IDs are ratcheted against `scripts/conventions-baseline.json`: existing debt is tolerated, new debt is not. After documenting some, re-run with `--update-baseline` in the same PR.

### Code style (ktlint)

Kotlin is formatted with [ktlint](https://github.com/pinterest/ktlint). Enable the
auto-format pre-commit hook once per clone so staged files are formatted automatically:

```sh
git config core.hooksPath .githooks
```

Manual commands (run from `android/`): `./gradlew ktlintFormat` to fix, `./gradlew ktlintCheck` to verify.
A few opinionated, non-auto-correctable rules are relaxed in `android/.editorconfig`, and CI reports
ktlint issues without failing the build.

### Test coverage (Kover)

Unit-test coverage is reported via [Kover](https://github.com/Kotlin/kotlinx-kover) (from `android/`):

```sh
./gradlew :app:koverHtmlReportDebug   # browsable report
./gradlew :app:koverXmlReportDebug    # single machine-readable value
```

CI posts the unified number as a PR comment. Instrumented (`androidTest`) coverage is not yet included.
