# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Reads incoming SMS, auto-detects salary-credit
messages, and shows them in a Soft Bento UI dashboard.

**Version:** 0.1.0

## Features
- Auto-detects salary SMS (keyword + amount regex, no network/AI call needed)
- Scans existing SMS inbox on first permission grant
- Local-only persistence (SharedPreferences + JSON), no backend
- Soft Bento UI: rounded 28dp cards, pill tabs, neon-lime accent, hatched animated progress bar, flat (no drop/inset shadow)
- Animations: spring press-scale on cards, animated progress fill, animated pill selection, animated list item enter/exit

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

## Build
1. Open in Android Studio (Hedgehog+), let Gradle sync.
2. Run on a device/emulator with an SMS inbox (emulator can receive test SMS via `adb emu sms send <number> <text>`).
3. Grant SMS permission when prompted.

## Release signing ("keys")
This repo never commits a real keystore. To build a signed release:
1. Generate a keystore: `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`
2. Put the `.jks` file in `keystore/` (gitignored).
3. Copy `keystore/keystore.properties.example` → `keystore/keystore.properties` and fill in the real values (also gitignored).
4. `./gradlew assembleRelease` will then sign automatically; without it, release builds are simply unsigned.

## Known issues
- Regex-based detection may miss banks with unusual SMS formats; add more keywords to `SalaryParser` as needed.
- No CI/release workflow configured yet.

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

### v0.1.0 (this version)
- Initial scaffold created: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
- Not yet tested on a device (no build environment in this session) - please build and verify before trusting the APK.
