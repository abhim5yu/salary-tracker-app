# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Reads incoming SMS, auto-detects salary-credit
messages, and shows them in a Soft Bento UI dashboard.

**Version:** 0.2.0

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

## Remaining tasks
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

### v0.2.0
- Added `.github/workflows/release.yml`: auto-builds debug APK (always) + release APK (signed only if `KEYSTORE_BASE64`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` secrets exist) on every push to `main`, then auto-publishes a GitHub Release with the APK(s) attached, tagged `build-<run number>`.
- Decided to run Gradle directly in CI (via `gradle/actions/setup-gradle`) instead of `./gradlew`, since the Gradle wrapper jar (binary) was never committed - avoids needing to generate/commit a binary file.
- Bumped versionName/versionCode to 0.2.0/2 in `app/build.gradle.kts`.
- Not yet tested: no workflow run has executed yet in this session (first push to `main` after this commit will trigger it) - verify the Actions tab shows a green run and a Release gets created.
- Remaining: commit a real Gradle wrapper if command-line (non-Studio) local builds are needed; app icon; CI secrets are optional and unset by default.

### v0.1.0
- Initial scaffold created: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
- Not yet tested on a device (no build environment in this session) - please build and verify before trusting the APK.
