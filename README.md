# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS (or import credit SMS by who paid you),
the app finds the amount, saves it, and shows the running total in big text at the top. Soft Bento UI.

**Version:** 0.7.0

## Features
- **Home**: header ("Total salary" + Settings pill), big animated total, progress bar + caption "Latest ₹X of ₹13,000 (87%)" (latest credit vs monthly gross from the company breakup)
- **Import messages by sender**: "sender" = the payer named INSIDE the bank SMS (e.g. `... towards NEFT by Sender DKH MOTORS LLP, IFSC ...`), NOT the SMS sender ID. Chips are built from the user's inbox (one chip per payer found, most frequent first, plus "Other credits" for credits with no payer name). A chip opens an import list; the user taps **Add** per message or **Add all**. Nothing is auto-added because banks also send refunds/UPI credits. Each candidate card shows amount, date, bank + credited account (e.g. `Canara Bank • XXXXX12054`) and the message snippet. Needs READ_SMS.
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

## How SMS parsing works (no AI, no bank-specific templates)
`SalaryParser` is rule-based. Reference SMS the user gave (Canara Bank NEFT credit):
`An amount of INR 11,314.00 has been credited to XXXXX12054 on 01/12/2026 towards NEFT by Sender DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587, FEDERAL BANK, INFORMATION TECH, UTR FBPT263351790804, Total Avail. Bal INR 13669.18- Canara Bank`
1. `extractAmount`: regex finds `Rs`/`Rs.`/`INR`/`₹` + number (commas incl. 1,23,456.00 ok). Amounts within ~20 chars after balance words (`bal`, `avl`, `avail`, `limit`) are skipped -> picks 11,314.00 and ignores the 13669.18 balance. First remaining amount wins.
2. `details(text)` -> `SmsDetails(payer, bank, account)`: payer = text after `by Sender` up to `, IFSC` / `, Sender A/c` (-> `DKH MOTORS LLP`); bank = trailing `- <Name> Bank` (-> `Canara Bank`); account = value after `credited to` (-> `XXXXX12054`). These are derived on the fly from `rawMessage` (no stored fields, no data migration). The regexes were checked against the reference SMS with a Python equivalent; the Kotlin/Java versions were not run.
3. `parseManual` (pasted text, lenient): rejects only debit-only messages.
4. `parse` (silent start-up scan, strict): needs salary keyword AND credit keyword AND no debit keyword.
5. `isCreditAlert` (import list): credited/deposited/received/salary words and no debit words (unless a salary word is present).
Limitations: a number with no Rs/INR/₹ marker is not detected; the payer regex only knows the `by Sender <name>, IFSC|Sender A/c` wording (other banks/UPI formats fall under "Other credits" until a pattern is added to `payerPattern`).

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # edge-to-edge, SMS permission request, Compose entry
├── data/
│   ├── SalaryEntry.kt, SalaryParser.kt (+ParseResult, SmsDetails), SalaryRepository.kt
│   ├── SalaryBreakup.kt     # static company breakup
│   ├── SmsReceiver.kt       # live BroadcastReceiver (optional path)
│   └── SmsInboxReader.kt    # scanInbox (strict, silent) + scanCredits (lenient, for import)
└── ui/
    ├── SalaryViewModel.kt   # entries, total, credits, payers, addFromText -> PasteOutcome
    ├── Format.kt            # formatRupees (en-IN grouping), formatDate
    ├── theme/               # Color.kt, Theme.kt (outline = card border), Type.kt
    ├── components/          # BentoCard, HatchedProgress, PillTabs, PillButton, ScreenHeader
    └── screens/             # DashboardScreen (routes Home/Settings/Import via Crossfade), SettingsScreen, ImportScreen
app/src/main/res/ (icon: drawable/ic_launcher_foreground.xml, mipmap-anydpi-v26/, values/colors.xml, strings.xml)
```
Dependencies of note: `material-icons-extended`, Compose BOM 2024.02.00, Kotlin 1.9.22 / Compose compiler 1.5.10, AGP 8.2.2.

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
- Payer detection only understands the `by Sender <name>, IFSC ...` wording seen so far.
- Salary breakup is static (not editable in-app).
- Silent start-up strict scan may re-add an entry the user removed if that SMS contains a salary keyword.
- Progress bar is hatched (original spec); the user's mockup showed a solid bar - switch in `HatchedProgress.kt` if wanted.
- Gradle wrapper jar isn't committed; CI installs Gradle directly.
- Release APK in CI without secrets is unsigned.
- Release numbering counts existing releases; deleting a release can cause a tag collision.
- The authoring AI has no Android toolchain: code is verified only through the user's CI logs. v0.6.0 and v0.7.0 UI changes have not been confirmed to compile - read the next log if the build is red.

## Remaining tasks
- Confirm green build and check UI against the mockup
- Optional: editable salary breakup, solid progress bar, more payer patterns (UPI/IMPS wording), drop SMS receiver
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

### v0.7.0
- User correction of v0.6.0: "Import messages by sender" must work by the PAYER named inside the SMS (example: `... by Sender DKH MOTORS LLP, IFSC ...`, bank = Canara Bank, credited account XXXXX12054), not by SMS sender ID (HDFC/SBI/ICICI chips were wrong).
- Removed the `Sender` enum and `scanBySender`. Added `SmsDetails` + `SalaryParser.details()` (payer/bank/account regexes; verified on the reference SMS with Python), `SmsInboxReader.scanCredits()` (all lenient credit alerts, newest first, max 300 of newest 1500 SMS), `SalaryViewModel.credits/payers/loadCredits()`.
- UI: Home import card now shows one chip per detected payer + "Other credits" (or a hint + "Allow SMS access" button when nothing is found); `Route.Import(payer: String?)`; `ImportScreen(viewModel, payer, onBack)` filters credits by payer (case-insensitive; null = no payer name) and each card shows bank + account line.
- Files affected: SalaryParser.kt, SmsInboxReader.kt, SalaryViewModel.kt, DashboardScreen.kt, ImportScreen.kt, app/build.gradle.kts (0.7.0 / versionCode 10), README.md.
- Tests: payer/bank/account/amount extraction checked with a Python regex equivalent against the reference SMS (payer DKH MOTORS LLP, bank Canara Bank, account XXXXX12054, amount 11,314.00, balance 13669.18 skipped). No Android build/run possible in the authoring session.

### v0.6.0
- Mockup UI (header + Settings pill, hero total, import card, paste card, Latest/All history pills, entry cards with briefcase/Remove/⋮) and company salary breakup in a Settings screen (`SalaryBreakup.kt`, static). Progress = latest credit / monthly gross 13,000 (reproduces the mockup's 87%). Navigation via `Crossfade` over a private `Route` sealed class + `BackHandler`. Added `material-icons-extended`, neutral black dark palette with `outline` card border, edge-to-edge + `DeviceDefault.NoActionBar`.

### v0.5.1
- Fix from CI log: `PillButton.kt:49 Unresolved reference: padding` (missing import). Workflow itself ran fine; earlier "didn't run" reports were refresh/trigger issues (YAML validated).

### v0.5.0
- Releases numbered 1, 2, 3: tag = count of existing releases (`gh release list`) + 1, name `Release N` (run_number skips on failed runs).

### v0.4.0
- Paste-to-add flow: `ParseResult`, `extractAmount`, lenient `parseManual`; `SalaryRepository.addManual/remove`; `SalaryViewModel.total/PasteOutcome/addFromText`; hero total, paste card, `PillButton`. User also asked how the app knows what an SMS looks like (see "How SMS parsing works").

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
