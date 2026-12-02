# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS (or import credit SMS from a sender you add),
the app finds the amount, saves it, and shows the running total in big text at the top. Soft Bento UI.

**Version:** 0.9.0

## Features
- **Home**: header ("Total salary" + Settings pill), big animated total, progress bar + caption "Latest ₹X of ₹Gross (N%)" (latest credit vs the monthly gross the USER typed in Settings), plus a lime line "Company took ₹(gross - latest) • listed deductions ₹Y". Before a breakup is added the caption says "Add your salary breakup in Settings" and the progress bar is empty.
- **Import messages by sender (manual, no presets, no auto-detection)**: the user taps **Add sender**, types a name (e.g. their employer "DKH MOTORS LLP") and **Save**. The name becomes a chip (saved in SharedPreferences, `SenderRepository`). Tapping the chip opens the import screen, which scans the SMS inbox (newest 3000) for **credit** messages whose body or address CONTAINS that text (case-insensitive, whitespace-normalized). The user **taps a card / its amount to import it** (or **Add all**). Imported and already-saved messages disappear from the list (a small "N already added (hidden)" note shows how many). "Remove sender" at the bottom deletes the chip. Needs READ_SMS (asked inside the import screen if missing).
- **No duplicates**: identity of a transaction = `SalaryParser.dedupKey` = the UTR / RRN / "Ref No" number if the SMS has one, otherwise the normalized message text. Used when listing candidates (collapsed), when importing, when pasting, and by the silent auto-scan; so the same transfer is never shown or saved twice, even if it arrives as two different SMS texts with the same UTR.
- **Paste salary SMS**: input box with clipboard icon, **Paste & add** (reads clipboard, saves in one tap) and **Add typed**; status line with check icon
- **Latest / All history** pill tabs (with icons); entry cards: briefcase icon, amount, date, message snippet, **Remove** pill, ⋮ toggles the full message
- **Settings** screen: **salary breakup entered manually** (no built-in data). Monthly tab: Earnings and Deductions lists, each with an **Add earning / Add deduction** pill (name + monthly amount, Save/Cancel) and a ✕ per row to remove. Sub Total, Total Deductions and Net Pay are computed. Annually tab: read-only, earnings x12. Stored by `BreakupRepository` (`SalaryBreakup.kt`).
- Local-only storage (SharedPreferences + JSON), no backend
- Soft Bento UI: rounded 28dp cards with hairline border, pill controls, neon-lime accent, hatched animated progress bar, flat (no drop/inset shadow), edge-to-edge dark/light
- Animations: spring press-scale, count-up total, progress fill, pill color transitions, screen crossfade, list/message/sender-field enter-exit
- Adaptive launcher icon (vector)
- **Auto build + auto release** via GitHub Actions on every push to `main`; releases numbered 1, 2, 3...

## APK signing (why "App not installed" happened)
Android only updates an installed app if the new APK is signed with the SAME key. Before v0.7.1 every CI run generated a new random debug key (fresh VM), so updates failed.
- **Debug APK (`app-debug.apk`) - the one to install**: signed with a fixed, NON-secret key committed as `keystore/debug.jks.b64` (base64 of `debug.jks`, PKCS12, alias `androiddebugkey`, password `android`). CI decodes it; `app/build.gradle.kts` applies it to the `debug` build type when the file exists.
- **Release APK**: signed with the user's private key only if repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` are set; otherwise unsigned. Different signature from debug -> never switch between them without uninstalling. R8 minify enabled, never run on a device.
- Local Android Studio builds use Studio's own debug key -> uninstall before switching between a Studio install and a CI APK.

## Salary breakup data (manual, stored on device)
Nothing is built in. Both lists start empty; the user adds items in Settings (name + monthly amount). Persisted as JSON under the `breakup` key in the `salary_tracker_prefs` SharedPreferences (`{"earnings":[{"name","amount"}],"deductions":[...]}`).
`Breakup.gross` = sum of earnings, `totalDeductions` = sum of deductions, `netPay` = gross - deductions. Home uses `gross` for the progress bar and "Company took" = gross - latest credit.
Purpose (user's words): compare what the company should pay with the money actually received, to see how much the company took.

## How SMS parsing works (no AI, no bank-specific templates)
`SalaryParser` is rule-based. Reference SMS the user gave (Canara Bank NEFT credit):
`An amount of INR 11,314.00 has been credited to XXXXX12054 on 01/12/2026 towards NEFT by Sender DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587, FEDERAL BANK, INFORMATION TECH, UTR FBPT263351790804, Total Avail. Bal INR 13669.18- Canara Bank`
1. `extractAmount`: regex finds `Rs`/`Rs.`/`INR`/`₹` + number (commas incl. 1,23,456.00 ok). Amounts within ~20 chars after balance words (`bal`, `avl`, `avail`, `limit`) are skipped -> picks 11,314.00, ignores the 13669.18 balance.
2. `details(text)` -> `SmsDetails(payer, bank, account)`: used only to DISPLAY bank + account on import cards (payer is no longer used for chips). bank = trailing `- <Name> Bank`; account = value after `credited to`.
3. `dedupKey(text)`: see "No duplicates" (UTR/RRN/Ref No regex `\b(?:utr|rrn|ref\.?\s*no\.?)[^A-Za-z0-9]{0,3}([A-Za-z0-9]{8,})`, tested with a Python equivalent on the reference SMS, a UPI Ref No, an RRN, and a refund sentence that must NOT match).
4. `parseManual` (pasted text, lenient): rejects only debit-only messages.
5. `parse` (silent start-up scan, strict): needs salary keyword AND credit keyword AND no debit keyword.
6. `isCreditAlert` (import list): credited/deposited/received/salary words and no debit words (unless a salary word is present).
Limitation: a number with no Rs/INR/₹ marker is not detected.

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # edge-to-edge, SMS permission request, Compose entry
├── data/
│   ├── SalaryEntry.kt, SalaryParser.kt (+ParseResult, SmsDetails), SalaryRepository.kt
│   ├── SenderRepository.kt  # user-typed sender names (SharedPreferences JSON)
│   ├── SalaryBreakup.kt     # BreakupItem, Breakup, BreakupRepository (user-typed breakup, SharedPreferences JSON)
│   ├── SmsReceiver.kt       # live BroadcastReceiver (optional path, strict rules)
│   └── SmsInboxReader.kt    # scanInbox (strict, silent) + scanForSender (lenient, for import)
└── ui/
    ├── SalaryViewModel.kt   # entries, total, breakup, senders, candidates, addFromText -> PasteOutcome
    ├── Format.kt            # formatRupees (en-IN grouping), formatDate
    ├── theme/               # Color.kt, Theme.kt (outline = card border), Type.kt
    ├── components/          # BentoCard, HatchedProgress, PillTabs, PillButton, ScreenHeader
    └── screens/             # DashboardScreen (routes Home/Settings/Import via Crossfade), SettingsScreen, ImportScreen
app/src/main/res/ (icon: drawable/ic_launcher_foreground.xml, mipmap-anydpi-v26/, values/colors.xml, strings.xml)
keystore/ (debug.jks.b64 = shared debug key, keystore.properties.example = template for the private release key)
```
Dependencies of note: `material-icons-extended`, Compose BOM 2024.02.00, Kotlin 1.9.22 / Compose compiler 1.5.10, AGP 8.2.2.

## Build locally
Open in Android Studio (Hedgehog+), sync, run.

## CI: automatic build + release
`.github/workflows/release.yml` runs on every push to `main` (and manually via "Run workflow"):
1. Decodes the shared debug keystore, builds a **debug APK**.
2. Attempts a **release APK** (signed only if keystore secrets exist; step may fail).
3. Publishes a GitHub Release numbered **1, 2, 3...** (tag = existing release count + 1) with the APK(s).

➡️ Releases: https://github.com/abhim5yu/salary-tracker-app/releases
➡️ Workflow runs: https://github.com/abhim5yu/salary-tracker-app/actions

Debug tip: download the failed run's logs zip and grep for `e: file:///` (Kotlin compile errors) or `What went wrong`.

### Enabling signed release builds in CI (optional)
Repo Secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Release signing locally ("keys")
No private keystore is ever committed (the shared debug key is intentionally public and non-secret). Generate a private one with `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`, put it in `keystore/` (gitignored), copy `keystore/keystore.properties.example` to `keystore/keystore.properties` and fill it in.

## Known issues
- Amounts without a Rs/INR/₹ marker are not detected.
- Sender match is plain "contains" text (a very short name like "DK" will match unrelated messages; credits only).
- Breakup items can only be added or removed, not edited in place (remove and re-add).
- "Company took" compares the latest credit with the typed gross; it does not know about bonuses, arrears or partial months.
- The silent start-up strict scan (needs the word "salary") and the SMS receiver still auto-add matching messages; the user asked for manual control of senders but did not ask to remove these, so they were left untouched. Removing them is a one-line change (`MainActivity` LaunchedEffect + manifest receiver) if wanted.
- Progress bar is hatched (original spec); the user's mockup showed a solid bar - switch in `HatchedProgress.kt` if wanted.
- Gradle wrapper jar isn't committed; CI installs Gradle directly.
- Release APK never run on device; R8 minify could break something.
- Release numbering counts existing releases; deleting a release can cause a tag collision.
- The authoring AI has no Android toolchain: code is verified only through the user's CI logs and screenshots. v0.7.0 and earlier built and installed on the user's phone; 0.8.0 and 0.9.0 are not yet confirmed.

## Remaining tasks
- Confirm 0.9.0 builds (CI) and the Settings breakup entry + Home "Company took" line work on device
- Optional: edit breakup items in place, solid progress bar, remove silent auto-scan/receiver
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

### v0.9.0
- User feedback: the built-in company salary breakup (Basic 6,500 ... Net Pay 12,122, plus Annual tab) was useless as hard-coded data. The user wants to check, from the money received, how much the company took, so the breakup must be empty by default and entered manually.
- Implemented: replaced the static `object SalaryBreakup` with `Breakup` + `BreakupRepository` (user-typed earnings/deductions, JSON in SharedPreferences, key `breakup`). Removed the hard-coded numbers, the 14,436 annual "Others" and the employer disclaimer text ("Net pay does not include taxes... New Tax Regime"). `SettingsScreen` now takes the ViewModel: Add earning / Add deduction inline form (name + amount, validated: non-blank name, amount > 0), ✕ to remove, computed totals, read-only Annual tab (x12). `SalaryViewModel.breakup/addBreakupItem/removeBreakupItem`. Home progress/caption now use the typed gross (empty state: "Add your salary breakup in Settings"), and a new line shows "Company took ₹(gross - latest)" with listed deductions, or "Received ₹X more than your breakup" if the credit exceeds gross.
- Decision: no data migration needed (the old breakup was never stored, only compiled in). Existing salary entries and senders untouched.
- Files affected: data/SalaryBreakup.kt (rewritten), ui/SalaryViewModel.kt, ui/screens/SettingsScreen.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.9.0 / versionCode 13), README.md.
- Tests: none run (no Android toolchain in the authoring session). Compilation to be confirmed by the CI run triggered by this push; on-device behaviour unverified.

### v0.8.0
- User feedback on 0.7.x (screenshot showed an auto-detected chip "NATIONAL SKILL DEVELOPMENT COR" and a ">" arrow on the import card): (1) no presets / no auto-detected senders - the user adds sender names manually; (2) remove the confusing ">" arrow (it was a decorative `ChevronRight`, not a button); (3) after adding a sender, show THAT name as the chip; tapping it checks the SMS for that sender and lists the money; tapping the money imports it automatically; (4) avoid importing or showing duplicates.
- Implemented: `SenderRepository` (persisted user senders); removed payer auto-detection (`credits`, `payers`, `loadCredits`, `scanCredits`) and the `ChevronRight`; Home import card = title + chips (user senders) + "Add sender" pill that reveals an inline text field with Save/Cancel; `SmsInboxReader.scanForSender()`; `ImportScreen(viewModel, sender, onBack)` with tap-to-import cards, "Add all", hidden already-added messages + count, "Remove sender"; `SalaryViewModel.senders/addSender/removeSender/candidates/loadCandidates/clearCandidates`; `Route.Import(sender: String)`.
- Duplicates: new `SalaryParser.dedupKey` (UTR/RRN/Ref No else normalized text); `SalaryRepository.addManual/addEntries` and the import list use it.
- Files affected: SenderRepository.kt (new), SalaryParser.kt, SmsInboxReader.kt, SalaryRepository.kt, SalaryViewModel.kt, DashboardScreen.kt, ImportScreen.kt, app/build.gradle.kts (0.8.0 / versionCode 12), README.md.
- Tests: UTR/RRN/Ref-No regex checked with a Python equivalent (reference SMS -> FBPT263351790804; UPI Ref No; RRN; refund sentence -> no match). No Android build/run possible in the authoring session.

### v0.7.1
- Bug: "App not installed" when updating. Root cause: CI debug APK signed with a different random debug key on every run. Fix: fixed non-secret debug keystore committed as `keystore/debug.jks.b64`, decoded by the workflow, applied to the `debug` build type (`sharedDebug` signing config). Required a one-time uninstall.

### v0.7.0
- Import by payer named inside the SMS (`by Sender ...`) with chips auto-detected from the inbox (replaced in 0.8.0 by manual senders). Added `SmsDetails`/`SalaryParser.details()` (still used to show bank + account on import cards).

### v0.6.0
- Mockup UI (header + Settings pill, hero total, import card, paste card, Latest/All history pills, entry cards with briefcase/Remove/⋮) and company salary breakup in a Settings screen (`SalaryBreakup.kt`, static; made user-entered in 0.9.0). Progress = latest credit / monthly gross 13,000 (now the typed gross). Navigation via `Crossfade` over a private `Route` sealed class + `BackHandler`. Added `material-icons-extended`, neutral black dark palette with `outline` card border, edge-to-edge + `DeviceDefault.NoActionBar`.

### v0.5.1
- Fix from CI log: `PillButton.kt:49 Unresolved reference: padding` (missing import).

### v0.5.0
- Releases numbered 1, 2, 3: tag = count of existing releases (`gh release list`) + 1, name `Release N`.

### v0.4.0
- Paste-to-add flow: `ParseResult`, `extractAmount`, lenient `parseManual`; `SalaryRepository.addManual/remove`; `SalaryViewModel.total/PasteOutcome/addFromText`; hero total, paste card, `PillButton`.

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
