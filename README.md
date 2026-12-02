# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Reads incoming SMS, auto-detects salary-credit
messages, and shows them in a Soft Bento UI dashboard.

**Version:** 0.2.2

## Features
- Auto-detects salary SMS (keyword + amount regex, no network/AI call needed)
- Scans existing SMS inbox on first permission grant
- Local-only persistence (SharedPreferences + JSON), no backend
- Soft Bento UI: rounded 28dp cards, pill tabs, neon-lime accent, hatched animated progress bar, flat (no drop/inset shadow)
- Animations: spring press-scale on cards, animated progress fill, animated pill selection, animated list item enter/exit
- **Auto build + auto release**: every push to `main` builds an APK and publishes it as a GitHub Release automatically (see below)

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # permission request + Compose entry point
├── data/
│   ├── SalaryEntry.kt       # model
│   ├── SalaryParser.kt      # regex/keyword detection
│   ├── SalaryRepository.kt  # SharedPreferences-backed store (StateFlow)
│   ├── SmsReceiver.kt       # live BroadcastReceiver for new SMS
│   └── SmsInboxReader.kt    # one-time scan of existing inbox
└── ui/
    ├── SalaryViewModel.kt
    ├── theme/                # Color.kt, Theme.kt, Type.kt
    ├── components/           # BentoCard, HatchedProgress, PillTabs
    └── screens/DashboardScreen.kt
```

## Build locally
1. Open in Android Studio (Hedgehog+), let Gradle sync.
2. Run on a device/emulator with an SMS inbox (emulator can receive test SMS via `adb emu sms send <number> <text>`).
3. Grant SMS permission when prompted.

## CI: automatic build + release
`.github/workflows/release.yml` runs on every push to `main` (and manually via "Run workflow"):
1. Builds a **debug APK** (always works, uses Android's default debug key - installable for testing immediately).
2. Attempts a **release APK** too - signed automatically *if* the keystore secrets below are set in the repo, otherwise it still builds (unsigned) and the step is allowed to continue.
3. Publishes a new GitHub Release tagged `build-<run number>` with the APK(s) attached.

➡️ Releases: https://github.com/abhim5yu/salary-tracker-app/releases
➡️ Workflow runs: https://github.com/abhim5yu/salary-tracker-app/actions

### Enabling signed release builds in CI (optional)
Add these as repo Secrets (Settings → Secrets and variables → Actions):
- `KEYSTORE_BASE64` - your `release.jks`, base64-encoded (`base64 -w0 release.jks`)
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

Without these secrets, CI just ships the debug-signed APK - nothing fails.

## Release signing locally ("keys")
This repo never commits a real keystore.
1. Generate one: `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`
2. Put the `.jks` file in `keystore/` (gitignored).
3. Copy `keystore/keystore.properties.example` → `keystore/keystore.properties` and fill in real values (also gitignored).
4. `./gradlew assembleRelease` signs automatically; without it, release builds are unsigned.

## Known issues
- Regex-based detection may miss banks with unusual SMS formats; add more keywords to `SalaryParser` as needed.
- Gradle wrapper jar isn't committed (binary file); CI installs Gradle directly instead of using `./gradlew`. Local Android Studio use is unaffected (Studio supplies its own Gradle), but for local command-line builds run `gradle wrapper` once to generate it.
- Release APK built in CI without secrets configured is unsigned (won't install on a device as-is).
- No launcher icon yet (default Android icon is used).
- Build still unverified end-to-end: no successful CI run confirmed yet. Code was never compiled in the authoring session (no Android toolchain), so more compile errors may surface - read the CI log.

## Remaining tasks
- Confirm a green CI run and that a Release is created
- App icon / launcher assets
- Export/share salary history
- Optional monthly goal setting (currently progress bar compares to trailing average)

---

## AI Handover
If you are a new AI chat and do not know this project's development history, read the entire README before making any changes.

After completing your work, update the handover documentation with everything completed in the current version.

Document:
- Changes made.
- Features added or modified.
- Files affected.
- Architecture or technical decisions.
- Tests performed and their results.
- Known issues.
- Remaining tasks.

Maintain this documentation for every version so the next AI can continue development without losing context.

Never overwrite useful previous handover information.

### v0.2.2
- Bug fixes found by code review after the build still showed a red X (logs for that run not yet reviewed):
  1. `MainActivity.kt` imported non-existent `android.pm.PackageManager` -> corrected to `android.content.pm.PackageManager` (compile error).
  2. `AndroidManifest.xml` referenced `@mipmap/ic_launcher`, which was never created -> removed the `android:icon` attribute (resource-link error). Real launcher icon is a remaining task.
  3. Moved `scanExistingInbox()` into a `LaunchedEffect(Unit)` so it runs once instead of on every recomposition.
- Files affected: `MainActivity.kt`, `AndroidManifest.xml`, `app/build.gradle.kts` (0.2.2 / versionCode 4), `README.md`.
- Tests: none runnable in this session. If CI is still red, the user should upload the Actions logs zip and the next AI should read the first `error:` / `e:` line.

### v0.2.1
- Bug fix: first CI run (logs reviewed) failed at the `android-actions/setup-android@v3` step - its default `tools` package no longer exists in Google's SDK repo (`Failed to find package 'tools'`, exit 1), so the job died before building.
- Fix: removed that step from `.github/workflows/release.yml`; ubuntu-latest runners already ship a license-accepted Android SDK. Added a step writing `sdk.dir=$ANDROID_HOME` to `local.properties` so Gradle finds it.
- Files affected: `.github/workflows/release.yml`, `app/build.gradle.kts` (0.2.1 / versionCode 3), `README.md`.

### v0.2.0
- Added `.github/workflows/release.yml`: auto-builds debug APK (always) + release APK (signed only if `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` secrets exist) on every push to `main`, then auto-publishes a GitHub Release with the APK(s) attached, tagged `build-<run number>`.
- Decided to run Gradle directly in CI (via `gradle/actions/setup-gradle`) instead of `./gradlew`, since the Gradle wrapper jar (binary) was never committed - avoids needing to generate/commit a binary file.
- Bumped versionName/versionCode to 0.2.0/2 in `app/build.gradle.kts`.

### v0.1.0
- Initial scaffold created: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
- Not yet tested on a device (no build environment in this session) - please build and verify before trusting the APK.
