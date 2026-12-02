# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS, the app finds the amount,
saves it, and shows the running total in big text at the top. Soft Bento UI.

**Version:** 0.6.0

## Features
- **Paste & add**: one tap reads the clipboard, extracts the amount, saves it. Also a text box for typing/pasting manually.
- **Big total** at the top (count-up animation, Indian digit grouping, ₹)
- Duplicate protection (same message text is not added twice), per-entry Remove
- Optional auto-detection of incoming/inbox SMS (needs SMS permission; strict keyword rules, or sender-based rules, see Settings)
- **Settings screen** (Settings pill in the top card, system Back returns to dashboard):
  - **Expected salary**: progress bar = latest credit / expected salary, caption shows `Latest ₹X of expected ₹Y (N%)`. If not set, bar = latest vs recent average (old behaviour).
  - **SMS senders**: list of sender names. When at least one is saved, ONLY SMS whose sender contains a saved name (case-insensitive, partial ok, e.g. `HDFC` matches `VM-HDFCBK`) are read, and any credit message with a currency amount is saved (no "salary" word needed; debit words still rejected). Adding a sender rescans the inbox (last 1000). Empty list = old strict keyword scan.
  - **About**: app version, links to the GitHub repo and Instagram `@abhim5yu`.
- Local-only persistence (SharedPreferences + JSON), no backend
- Soft Bento UI: rounded 28dp cards, pill controls, neon-lime accent, hatched animated progress bar, flat (no drop/inset shadow)
- Animations: spring press-scale on cards/buttons, count-up total, animated progress fill, pill selection, list item enter/exit, message fade
- Adaptive launcher icon (vector)
- **Auto build + auto release** via GitHub Actions on every push to `main`; releases are numbered 1, 2, 3...

## How amount detection works (no AI, no bank-specific formats)
`SalaryParser` is rule-based:
1. `extractAmount`: regex finds a currency marker (`Rs`, `Rs.`, `INR`, `₹`) followed by a number (commas incl. 1,23,456.00 ok). Amounts within ~20 chars after balance words (`bal`, `avl`, `avail`, `limit`) are skipped so "Avl Bal Rs 1,20,000" is not picked. First remaining amount wins.
2. `parseManual` (pasted text, lenient): rejects only debit-only messages (debited/spent/withdrawn/purchase without credited/salary/received); otherwise accepts.
3. `parse` (auto SMS scan, strict): requires a salary keyword AND a credit keyword AND no debit keyword.
4. `SenderScanner.parse` (used by the receiver and inbox scan): no saved senders -> `SalaryParser.parse`; saved senders -> sender must match, then credit/salary keyword + no debit keyword + amount.
Limitation: a number with no Rs/INR/₹ marker is not detected.

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # permission request + Compose entry point + Dashboard/Settings switch (BackHandler)
├── data/
│   ├── SalaryEntry.kt       # model
│   ├── SalaryParser.kt      # regex/keyword detection + ParseResult
│   ├── SalaryRepository.kt  # SharedPreferences-backed store (StateFlow): add/addManual/remove
│   ├── SettingsRepository.kt# SharedPreferences settings: senders list + expected salary (StateFlow)
│   ├── SenderScanner.kt     # chooses strict vs sender-based parsing
│   ├── SmsReceiver.kt       # live BroadcastReceiver for new SMS (optional path)
│   └── SmsInboxReader.kt    # scan of existing inbox (optional path)
└── ui/
    ├── SalaryViewModel.kt    # total, progress + caption, senders, expected salary, addFromText -> PasteOutcome
    ├── theme/                # Color.kt, Theme.kt, Type.kt
    ├── components/           # BentoCard, HatchedProgress, PillTabs, PillButton
    └── screens/              # DashboardScreen.kt, SettingsScreen.kt
app/src/main/res/ (icon: drawable/ic_launcher_foreground.xml, mipmap-anydpi-v26/, values/colors.xml, strings.xml)
```

## Build locally
1. Open in Android Studio (Hedgehog+), let Gradle sync.
2. Run on a device/emulator.

## CI: automatic build + release
`.github/workflows/release.yml` runs on every push to `main` (and manually via "Run workflow"):
1. Builds a **debug APK** (installable immediately, default debug key).
2. Attempts a **release APK** (signed only if the keystore secrets below exist; step is allowed to fail).
3. Publishes a GitHub Release numbered **1, 2, 3...** (tag = number of existing releases + 1, so failed runs do not leave gaps) with the APK(s) attached.

➡️ Releases: https://github.com/abhim5yu/salary-tracker-app/releases
➡️ Workflow runs: https://github.com/abhim5yu/salary-tracker-app/actions

Tip for debugging: download the failed run's logs zip and grep for `e: file:///` (Kotlin compile errors) or `What went wrong`.

### Enabling signed release builds in CI (optional)
Repo Secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`. Without them CI ships the debug-signed APK.

## Release signing locally ("keys")
No real keystore is ever committed. Generate with `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`, put it in `keystore/` (gitignored), copy `keystore/keystore.properties.example` to `keystore/keystore.properties` and fill it in.

## Known issues
- Amounts without a Rs/INR/₹ marker are not detected.
- SMS permission prompt still appears on launch even though paste is the main flow (receiver/inbox scan kept; can be removed if unwanted).
- Gradle wrapper jar isn't committed; CI installs Gradle directly. For local command-line builds run `gradle wrapper` once.
- Release numbering counts existing releases; if a release is deleted, a later number could collide with an existing tag and that run's release step would fail.
- The authoring AI has no Android toolchain, so code is only verified by the user's CI logs. v0.6.0 is UNTESTED (not compiled, not run on a device). Read the next CI log.
- Progress bar with expected salary uses the LATEST credit only (assumption); it is not a per-month total.
- Sender-based scan with only a sender name may save non-salary credits from that sender (refunds, etc.).

## Remaining tasks
- Confirm green CI build of v0.6.0 and test Settings on a device
- Stage 2: expected-vs-received calculator (what should have been received vs actual); exact definition pending from user
- Stage 3: in-app update check (needs INTERNET permission, GitHub Releases API; release tags are 1,2,3 so workflow should put versionName in the release name, e.g. v0.8.0)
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

### v0.6.0 (branch `stage-1-settings`, Stage 1 of 3)
- User request: settings with (1) About linking to the repo and Instagram `abhim5yu`, (2) update check shown in app, (3) salary input + calculation of how much should be received, (4) scan SMS by sender names set in Settings and auto-save the amount. Split into stages 1-3. Stage 1 = About + senders + expected salary on the progress bar. Stage 2 and 3 still open.
- User clarified: keep total on top; expected salary set in Settings drives the progress bar.
- Decisions/assumptions: bar = latest credit / expected salary (not monthly total); with saved senders, only matching senders are scanned and the "salary" keyword is not required; debit words and balance amounts are still ignored; no saved senders = old strict scan; adding a sender rescans the last 1000 inbox messages.
- Added: `data/SettingsRepository.kt`, `data/SenderScanner.kt`, `ui/screens/SettingsScreen.kt`.
- Modified: `MainActivity.kt` (settings switch + BackHandler), `SmsReceiver.kt`, `SmsInboxReader.kt` (use `SenderScanner`), `SalaryViewModel.kt` (settings flows, `progressCaption`, new progress logic, `addSender`/`removeSender`/`setExpectedSalary`, SecurityException-safe rescan), `DashboardScreen.kt` (Settings pill in hero card, caption from ViewModel), `app/build.gradle.kts` (0.6.0 / versionCode 10), `README.md`.
- No icon library added (Settings is a text pill) to avoid new dependencies. `SalaryParser.kt` untouched.
- Tests: none. No Android toolchain in the authoring session. Needs CI compile + device check.

### v0.5.2
- Fix: `storeFile` in `app/build.gradle.kts` resolved to `app/release.jks` while CI writes the keystore to `keystore/release.jks`; now `rootProject.file("keystore/" + storeFile)`. A release keystore was generated and added by the user as repo secrets.

### v0.5.1
- Bug fix from the user's CI logs (run on 2026-12-02): `:app:compileDebugKotlin` failed with `PillButton.kt:49:14 Unresolved reference: padding` - missing `import androidx.compose.foundation.layout.padding`. Added it. This was the only `e:` line in the log.
- This confirms the workflow itself runs fine (it reached `Build debug APK`); the earlier "workflow didn't run" reports were a UI/refresh/trigger issue, not a YAML problem (YAML validated via PyYAML).
- Files affected: `PillButton.kt`, `app/build.gradle.kts` (0.5.1 / versionCode 8), `README.md`.
- Tests: none runnable in the authoring session; next CI run is the verification.

### v0.5.0
- User request: number each release 1, 2, 3 etc.
- `.github/workflows/release.yml`: replaced tag `build-<run number>` / name `Build #N` with tag = (count of existing releases via `gh release list`) + 1, name `Release N`. Chosen over `github.run_number` because run_number also counts failed runs and would skip numbers.
- Older releases (if any) tagged `build-N` still count toward the total.

### v0.4.0
- User request: don't wait for SMS; copy-paste an existing salary SMS, app identifies the amount, saves it, shows the total in big text at the top. User also asked how the app knows what an SMS looks like (answer documented in "How amount detection works").
- Added `ParseResult`, `extractAmount` (balance-word skipping), lenient `parseManual` in `SalaryParser.kt`; strict `parse` now reuses `extractAmount`.
- `SalaryRepository`: `addManual` (dedupe by raw text), `remove`.
- `SalaryViewModel`: `total` StateFlow (replaces month total), `PasteOutcome`, `addFromText`, `remove`.
- UI: whole screen is one `LazyColumn`; hero card with 48sp animated total; paste card with `BasicTextField`, "Paste & add" and "Add typed" pills; new `PillButton` component; entries show date + 2-line message snippet + Remove.
- Decision: kept SMS receiver/inbox scan untouched (not asked to remove).

### v0.3.0
- Added adaptive launcher icon: `mipmap-anydpi-v26/ic_launcher(.xml|_round.xml)`, vector `drawable/ic_launcher_foreground.xml`, `values/colors.xml` background `#1A1C16`, monochrome layer; manifest icon/roundIcon re-added.

### v0.2.2
- Fixed `android.pm.PackageManager` -> `android.content.pm.PackageManager` import in `MainActivity.kt`; removed missing `ic_launcher` ref (restored in 0.3.0); moved `scanExistingInbox()` into `LaunchedEffect(Unit)`.

### v0.2.1
- First CI run failed at `android-actions/setup-android@v3` (obsolete `tools` package). Removed that step from `.github/workflows/release.yml`; runners ship a preinstalled Android SDK; added `sdk.dir=$ANDROID_HOME` to `local.properties`.

### v0.2.0
- Added `.github/workflows/release.yml` (auto build debug + optional signed release, auto GitHub Release). Runs Gradle directly (`gradle/actions/setup-gradle`) since the wrapper jar was never committed.

### v0.1.0
- Initial scaffold: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
