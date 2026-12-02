# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS (or import credit SMS by bank),
the app finds the amount, saves it, and shows the running total in big text at the top. Soft Bento UI.

**Version:** 0.6.0

## Features
- **Home**: header ("Total salary" + Settings pill), big animated total, progress bar + caption "Latest ₹X of ₹13,000 (87%)" (latest credit vs monthly gross from the company breakup)
- **Import messages by sender**: chips HDFC Bank / SBI / ICICI Bank / Others open an import list of credit SMS from that sender (needs READ_SMS). User taps **Add** per message or **Add all**; nothing is auto-added because banks also send refunds/UPI credits.
- **Paste salary SMS**: input box with clipboard icon, **Paste & add** (reads clipboard, saves in one tap) and **Add typed**; status line with check icon
- **Latest / All history** pill tabs (with icons); entry cards: briefcase icon, amount, date, message snippet, **Remove** pill, ⋮ toggles the full message
- **Settings** screen: company **salary breakup** (Monthly / Annually tabs) imported from the employer app screenshots - see `SalaryBreakup.kt`
- Duplicate protection by message text, local-only storage (SharedPreferences + JSON), no backend
- Soft Bento UI: rounded 28dp cards with hairline border, pill controls, neon-lime accent, hatched animated progress bar, flat (no drop/inset shadow), edge-to-edge dark/light
- Animations: spring press-scale, count-up total, progress fill, pill color transitions, screen crossfade, list/message enter-exit
- Adaptive launcher icon (vector)
- **Auto build + auto release** via GitHub Actions on every push to `main`; releases numbered 1, 2, 3...

## Salary breakup data (static, edit in `data/SalaryBreakup.kt`)
Monthly: Basic 6,500; HRA 2,600; Conveyance Allowance 1,300; Special Allowance 600; City Compensatory Allowance 2,000 -> Sub Total 13,000. Deductions: PF Employee 780, ESI Employee 98 -> 878. Net Pay 12,122.
Annual: components x12 (Basic 78,000; HRA 31,200; Conveyance 15,600; Special 7,200; City Comp 24,000; Others 0) -> Regular salary 1,56,000 + Others 14,436 = My Salary 1,70,436.
The 13,000 monthly gross drives the progress bar on Home.

## How amount detection works (no AI, no bank-specific formats)
`SalaryParser` is rule-based:
1. `extractAmount`: regex finds a currency marker (`Rs`, `Rs.`, `INR`, `₹`) followed by a number (commas incl. 1,23,456.00 ok). Amounts within ~20 chars after balance words (`bal`, `avl`, `avail`, `limit`) are skipped. First remaining amount wins.
2. `parseManual` (pasted text, lenient): rejects only debit-only messages.
3. `parse` (silent start-up scan, strict): needs salary keyword AND credit keyword AND no debit keyword.
4. `isCreditAlert` (import by sender): credited/deposited/received/salary words and no debit words (unless a salary word is present).
Sender matching (`Sender` enum in `SmsInboxReader.kt`) is a case-insensitive contains on the SMS address (e.g. `VM-HDFCBK` contains `HDFC`). Others = every sender not matching the three banks.
Limitation: a number with no Rs/INR/₹ marker is not detected.

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # edge-to-edge, SMS permission request, Compose entry
├── data/
│   ├── SalaryEntry.kt, SalaryParser.kt (+ParseResult), SalaryRepository.kt
│   ├── SalaryBreakup.kt     # static company breakup
│   ├── SmsReceiver.kt       # live BroadcastReceiver (optional path)
│   └── SmsInboxReader.kt    # scanInbox (strict) + scanBySender + Sender enum
└── ui/
    ├── SalaryViewModel.kt   # entries, total, candidates, addFromText -> PasteOutcome
    ├── Format.kt            # formatRupees (en-IN grouping), formatDate
    ├── theme/               # Color.kt, Theme.kt (outline = card border), Type.kt
    ├── components/          # BentoCard, HatchedProgress, PillTabs, PillButton, ScreenHeader
    └── screens/             # DashboardScreen (routes Home/Settings/Import via Crossfade), SettingsScreen, ImportScreen
app/src/main/res/ (icon: drawable/ic_launcher_foreground.xml, mipmap-anydpi-v26/, values/colors.xml, strings.xml)
```
Dependencies of note: `material-icons-extended` (icons), Compose BOM 2024.02.00, Kotlin 1.9.22 / Compose compiler 1.5.10, AGP 8.2.2.

## Build locally
Open in Android Studio (Hedgehog+), sync, run.

## CI: automatic build + release
`.github/workflows/release.yml` runs on every push to `main` (and manually via "Run workflow"):
1. Builds a **debug APK** (installable immediately).
2. Attempts a **release APK** (signed only if keystore secrets exist; step may fail).
3. Publishes a GitHub Release numbered **1, 2, 3...** (tag = existing release count + 1) with the APK(s).

➡️ Releases: https://github.com/abhim5yu/salary-tracker-app/releases
➡️ Workflow runs: https://github.com/abhim5yu/salary-tracker-app/actions

Debug tip: download the failed run's logs zip and grep for `e: file:///` (Kotlin compile errors) or `What went wrong`.

### Enabling signed release builds in CI (optional)
Repo Secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them CI ships the debug-signed APK.

## Release signing locally ("keys")
No real keystore is ever committed. Generate with `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`, put it in `keystore/` (gitignored), copy `keystore/keystore.properties.example` to `keystore/keystore.properties` and fill it in.

## Known issues
- Amounts without a Rs/INR/₹ marker are not detected.
- Salary breakup is static (not editable in-app).
- Silent start-up strict scan may re-add an entry the user removed if that SMS contains a salary keyword.
- Progress bar is hatched (original spec); the user's mockup showed a solid bar - switch in `HatchedProgress.kt` if wanted.
- Gradle wrapper jar isn't committed; CI installs Gradle directly.
- Release APK in CI without secrets is unsigned.
- Release numbering counts existing releases; deleting a release can cause a tag collision.
- The authoring AI has no Android toolchain: code is verified only through the user's CI logs. v0.6.0 is a large UI change that has not been compiled yet - expect to read the next log.

## Remaining tasks
- Confirm green build for 0.6.0 and check UI against the mockup
- Optional: editable salary breakup, solid progress bar, drop SMS receiver/permission prompt
- Export/share salary history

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

### v0.6.0
- User request: (1) make the UI look like their mockup (image 1): header with "Total salary" + Settings pill, big total hero card with progress + "Latest ₹11,314 of ₹13,000 (87%)", "Import messages by sender" card with HDFC Bank / SBI / ICICI Bank / Others chips, paste card with clipboard icon, "Paste & add" / "Add typed" pill buttons with icons and a check-mark status line, Latest / All history pills with icons, entry cards with briefcase icon + Remove + ⋮; (2) import the company salary breakup from two screenshots (Salary Breakup monthly, My Pay annual) into the app.
- Decisions: breakup stored as static data (`SalaryBreakup.kt`) and shown in a new Settings screen (Monthly/Annually tabs). Progress = latest credit / monthly gross (13,000) which reproduces the mockup's 87%. Import-by-sender shows a candidate list the user confirms (not auto-add) because bank credit SMS include non-salary credits. Kept hatched progress bar (original spec) although mockup bar looked solid. ⋮ toggles full message text (a DropdownMenu would add a Material shadow). Navigation is a simple `Crossfade` over a private `Route` sealed class with `BackHandler` (no navigation library). Added `material-icons-extended`; dark palette changed to neutral black (#0B0B0B/#161616) with `outline` as card border; edge-to-edge + `DeviceDefault.NoActionBar` theme.
- Files affected: app/build.gradle.kts (0.6.0 / versionCode 9), AndroidManifest.xml (theme), MainActivity.kt (enableEdgeToEdge), theme/Color.kt, theme/Theme.kt, data/SalaryParser.kt (+isCreditAlert), data/SmsInboxReader.kt (+Sender, scanBySender), data/SalaryRepository.kt (addEntries also dedupes by raw text), data/SalaryBreakup.kt (new), ui/Format.kt (new), ui/SalaryViewModel.kt (candidates; removed month total/progress), components/BentoCard.kt, PillButton.kt, PillTabs.kt, ScreenHeader.kt (new), screens/DashboardScreen.kt, SettingsScreen.kt (new), ImportScreen.kt (new), README.md.
- Tests: none (no Android toolchain in the authoring session). First CI run is the compile check.

### v0.5.1
- Fix from CI log: `PillButton.kt:49 Unresolved reference: padding` (missing import). Workflow itself ran fine; earlier "didn't run" reports were refresh/trigger issues (YAML validated).

### v0.5.0
- Releases numbered 1, 2, 3: tag = count of existing releases (`gh release list`) + 1, name `Release N` (run_number skips on failed runs).

### v0.4.0
- Paste-to-add flow: `ParseResult`, `extractAmount`, lenient `parseManual`; `SalaryRepository.addManual/remove`; `SalaryViewModel.total/PasteOutcome/addFromText`; hero total, paste card, `PillButton`. User also asked how the app knows what an SMS looks like (see "How amount detection works").

### v0.3.0
- Adaptive launcher icon: `mipmap-anydpi-v26/ic_launcher(.xml|_round.xml)`, `drawable/ic_launcher_foreground.xml`, `values/colors.xml` background `#1A1C16`, monochrome layer.

### v0.2.2
- Fixed `android.pm.PackageManager` -> `android.content.pm.PackageManager`; removed missing icon ref (restored in 0.3.0); inbox scan in `LaunchedEffect(Unit)`.

### v0.2.1
- CI failed at `android-actions/setup-android@v3` (obsolete `tools` package). Removed it; runners ship an Android SDK; added `sdk.dir=$ANDROID_HOME` to `local.properties`.

### v0.2.0
- Added `.github/workflows/release.yml` (debug + optional signed release, auto GitHub Release). Gradle runs directly (`gradle/actions/setup-gradle`) because the wrapper jar was never committed.

### v0.1.0
- Initial scaffold: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
