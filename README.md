# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Reads incoming SMS, auto-detects salary-credit
messages, and shows them in a Soft Bento UI dashboard.

**Version:** 0.3.0

## Features
- Auto-detects salary SMS (keyword + amount regex, no network/AI call needed)
- Scans existing SMS inbox on first permission grant
- Local-only persistence (SharedPreferences + JSON), no backend
- Soft Bento UI: rounded 28dp cards, pill tabs, neon-lime accent, hatched animated progress bar, flat (no drop/inset shadow)
- Animations: spring press-scale on cards, animated progress fill, animated pill selection, animated list item enter/exit
- Adaptive launcher icon (vector, neon-lime hatched progress on dark ink, themed-icon ready)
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
app/src/main/res/
├── drawable/ic_launcher_foreground.xml   # vector icon art
├── mipmap-anydpi-v26/ic_launcher(.xml|_round.xml)
└── values/colors.xml, strings.xml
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
- Icon art is hand-written vector XML and has not been visually checked; adjust `ic_launcher_foreground.xml` if it looks off.

## Remaining tasks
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

### v0.3.0
- Feature: app launcher icon (user reported "the logo is not there" after v0.2.2 removed the missing `@mipmap/ic_launcher` reference). Build is presumed to be passing since the user installed the app.
- Added adaptive icon (minSdk 26 so no PNG fallbacks needed): `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`, vector foreground `drawable/ic_launcher_foreground.xml` (two bento tiles + hatched lime progress pill), background color `#1A1C16` in `values/colors.xml`, monochrome layer for Android 13+ themed icons.
- Re-added `android:icon` / `android:roundIcon` to the manifest.
- Files affected: `AndroidManifest.xml`, `app/build.gradle.kts` (0.3.0 / versionCode 5), `README.md`, plus the 4 new res files above.
- Tests: not run (no toolchain in session). Icon not visually verified.

### v0.2.2
- Fixed `android.pm.PackageManager` -> `android.content.pm.PackageManager` import in `MainActivity.kt`; removed missing `ic_launcher` ref (restored in 0.3.0 with real icon); moved `scanExistingInbox()` into `LaunchedEffect(Unit)`.

### v0.2.1
- Bug fix: first CI run failed at `android-actions/setup-android@v3` (obsolete `tools` package). Removed that step from `.github/workflows/release.yml`; runners ship a preinstalled Android SDK. Added `sdk.dir=$ANDROID_HOME` to `local.properties` step.

### v0.2.0
- Added `.github/workflows/release.yml`: auto-builds debug APK (always) + release APK (signed only if `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` secrets exist) on every push to `main`, then auto-publishes a GitHub Release tagged `build-<run number>`.
- Runs Gradle directly in CI (`gradle/actions/setup-gradle`) instead of `./gradlew`, since the Gradle wrapper jar (binary) was never committed.

### v0.1.0
- Initial scaffold created: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
