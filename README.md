# Salary Tracker

## Project purpose
Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS (or import credit SMS from a sender, or type a payout in),
the app saves it and shows the running total in big text at the top, and compares each payout with the salary breakup the user typed in, so the user can see how much the company deducted. Soft Bento UI.

**Version:** 0.11.0 (versionCode 18). Mockup build in progress: group 1 of 3 done, see "Mockup roadmap".

## Features
- **Home**: header ("Total salary" + Settings pill, with a small lime dot when an app update is available), big animated total with "Cumulative salary (All-time)", hatched progress bar, caption "Dec payout: ₹L of ₹Gross (N%)" (latest payout vs the monthly gross the USER typed in Settings; month = month of the latest entry) and a lime line "Deductions: ₹(gross - latest) (₹X itemized)" (X = deductions typed on that payout, else the Settings deductions total). Before a breakup exists the caption says "Add your salary breakup in Settings". Latest / All history pill tabs, entry cards, and a floating **Add salary** pill button (bottom right).
- **Hero total animation** (`StableAmountText.kt`): counts up whole rupees only (no flickering decimals), every digit sits in a fixed-width cell (no sideways jitter), starts from the current value (no re-count when returning to Home), settles on the exact amount; font drops from 54sp to 44sp above 11 characters (keeps lakh-sized totals on one line).
- **Add Salary sheet** (`AddSalarySheet.kt`, custom bottom sheet over a scrim, not Material ModalBottomSheet): (1) **Paste & add from clipboard** (lime card; one tap reads clipboard, saves, closes), (2) **Import by SMS sender** (sender chips + Add sender field; tapping a chip closes the sheet and opens the import screen, which fetches immediately), (3) **Enter manually** (amount received, source, date dd/MM/yyyy defaulting to today, itemized deductions list with name + amount; Save/Back).
- **Import by sender**: sender chips = names the user typed (`SenderRepository`) + the **payer name learned from the salary messages already saved** (`SalaryParser.details(raw).payer`, e.g. "DKH MOTORS LLP" from "... by Sender DKH MOTORS LLP, IFSC ..."); merged and de-duplicated in `SalaryViewModel.senders`. Tapping a chip opens the import screen, which scans the SMS inbox (newest 3000) for **credit** messages whose body or address CONTAINS that text (case-insensitive, whitespace-normalized). New messages are listed first: tap a card / its amount to import, or **Add all (N)** (nothing is added without a tap). Messages already saved are NOT hidden: they appear below under "Already saved (N) - nothing missed" with a check mark and "Saved" label. "Remove sender" only appears for typed names. **If nothing mentions the name**, the screen says how many inbox messages it read ("Checked N messages...", or "The app sees 0 messages...") and lists up to 30 **other credit messages** from any sender (tap an amount to add). If the inbox cannot be read, the screen shows the error. Needs READ_SMS (asked inside the import screen). Dates here are the real SMS received time.
- **No duplicates**: identity = `SalaryParser.dedupKey` = UTR / RRN / "Ref No" if present, else normalized text. Duplicates within the SMS list are collapsed.
- **Entry cards**: arrow icon, amount, **source** (payer parsed from the SMS, else the saved sender/source), received date, "Deductions -₹X" if typed, message snippet. **Tap the card to expand / collapse the full message.** The ⋮ menu holds **Remove**.
- **Received date/time**: SMS imported by sender uses the SMS provider time (date + time). Pasted SMS uses the date written inside the text (`SalaryParser.messageTime`); if the text has no time only the date is shown (a timestamp at exactly local midnight = "date only", see `formatDate`). Manual entries: typed date; a past date is stored at midnight (date only), today's date uses the current time. Entries pasted before 0.10.1 (sender "Pasted") get their timestamp corrected from the SMS date when the app loads.
- **Settings** screen, top to bottom:
  1. **Salary breakup entered manually** (no built-in data). Monthly tab: Earnings and Deductions lists with Add earning / Add deduction (name + monthly amount) and ✕ per row; Sub Total, Total Deductions, Net Pay computed. Annually tab: read-only, earnings x12. Stored by `BreakupRepository` (`SalaryBreakup.kt`).
  2. **App update** card (`UpdateRepository.kt`): installed version, "Check for updates" button, states Checking / Up to date / **Update available** (latest versionName + versionCode + release notes + **Download update**) / Downloading (percent + progress bar) / **Install update** / Error (readable message + Try again). A quiet check also runs once per app launch (errors ignored); it only lights the dot on the Settings pill, no notification or popup.
  3. **About** card: application name, installed version, version code, developer (abhim5yu), description, repository name + owner (abhim5yu), latest release info (from the last update check), clickable **GitHub**, **Releases** and **Instagram** (https://www.instagram.com/abhim5yu/) pills opened with `ACTION_VIEW`.
- **Update checker details**: calls `https://api.github.com/repos/abhim5yu/salary-tracker-app/releases/latest`; reads `versionName:` / `versionCode:` lines from the release notes (written by the workflow); update available when release versionCode > installed versionCode. Downloads the asset whose name ends in `.apk` and contains `debug` (the debug APK is signed with the fixed key, so it can update the installed app) into `cache/updates/update.apk`. **Verification before install**: file size equals the asset size, SHA-256 equals the asset `digest` when GitHub provides it, it is a valid APK, same package name, versionCode newer than installed and equal to the one in the release notes, and its signing certificate matches the installed app's. Install = user taps **Install update** -> Android's package installer (via FileProvider `${applicationId}.fileprovider`) asks for confirmation; if "install unknown apps" is not allowed for the app, the settings page opens first. Nothing is ever installed silently. Permissions added: `INTERNET`, `REQUEST_INSTALL_PACKAGES`.
- Local-only storage (SharedPreferences + JSON), no backend (cloud sync NOT built, see roadmap). The only network use is the update checker.
- Soft Bento UI: rounded 28dp cards with hairline border, pill controls, neon-lime accent, flat, edge-to-edge dark/light
- Adaptive launcher icon (vector)
- **Auto build + auto release** via GitHub Actions on every push to `main` (see CI below).

## Mockup roadmap (user supplied 2 mockup images; user chose "everything incl. cloud sync")
Group 1 (DONE in 0.10.0, polished in 0.10.1 - 0.10.3, unverified): Add Salary sheet, floating button, source on cards, "Dec payout" + "Deductions (itemized)" lines, per-payout deductions stored on `SalaryEntry`.
Group 2 (NEXT): **Earnings & Deductions screen** (new Route, opened from Home): Gross vs Net for the latest month, Deductions Breakdown bar chart (+ legend rows of itemized deductions), Monthly Income Trend (bars + line, last months). Draw charts with Compose Canvas (no chart dependency).
Group 3: **Savings goal** (ring with % and "Saved ₹X / ₹Y for <name>", user-entered), **Income Sources (YTD) pie** from entry source names, deductions timeline (date, name, amount).
Group 4: **Cloud sync / encryption** - needs a user decision (backend choice and account setup), see Known issues. Do NOT start without it.

## APK signing (why "App not installed" happened)
Android only updates an installed app if the new APK is signed with the SAME key. Before v0.7.1 every CI run generated a new random debug key (fresh VM), so updates failed.
- **Debug APK (`app-debug.apk`) - the one to install and the one the update checker downloads**: signed with a fixed, NON-secret key committed as `keystore/debug.jks.b64` (base64 of `debug.jks`, PKCS12, alias `androiddebugkey`, password `android`). CI decodes it; `app/build.gradle.kts` applies it to the `debug` build type when the file exists.
- **Release APK**: signed with the user's private key only if repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` are set (GitHub repo -> Settings -> Secrets and variables -> Actions -> New repository secret); otherwise unsigned. Different signature from debug -> never switch between them without uninstalling. The update checker ignores it. R8 minify enabled, never run on a device.
- Local Android Studio builds use Studio's own debug key -> uninstall before switching between a Studio install and a CI APK.

## Salary breakup data (manual, stored on device)
Nothing is built in. Both lists start empty; the user adds items in Settings (name + monthly amount). Persisted as JSON under the `breakup` key in the `salary_tracker_prefs` SharedPreferences (`{"earnings":[{"name","amount"}],"deductions":[...]}`).
`Breakup.gross` = sum of earnings, `totalDeductions` = sum of deductions, `netPay` = gross - deductions.
Salary entries are stored under key `entries`; each may carry a `deductions` array (`[{"name","amount"}]`). Entries saved before 0.10.0 have no such key and load with an empty list.

## How SMS parsing works (no AI, no bank-specific templates)
`SalaryParser` is rule-based. Reference SMS the user gave (Canara Bank NEFT credit):
`An amount of INR 11,314.00 has been credited to XXXXX12054 on 01/12/2026 towards NEFT by Sender DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587, FEDERAL BANK, INFORMATION TECH, UTR FBPT263351790804, Total Avail. Bal INR 13669.18- Canara Bank`
1. `extractAmount`: regex finds `Rs`/`Rs.`/`INR`/`₹` + number (commas incl. 1,23,456.00 ok). Amounts within ~20 chars after balance words (`bal`, `avl`, `avail`, `limit`) are skipped -> picks 11,314.00, ignores the 13669.18 balance.
2. `details(text)` -> `SmsDetails(payer, bank, account)`: payer is used as the entry-card source name AND as a learned sender chip; bank + account shown on import cards.
3. `dedupKey(text)`: UTR/RRN/Ref No regex `\b(?:utr|rrn|ref\.?\s*no\.?)[^A-Za-z0-9]{0,3}([A-Za-z0-9]{8,})`, else normalized text.
4. `messageTime(text)`: date (and optional time) written in the SMS -> epoch millis, null if none (reference SMS -> 01/12/2026, date only).
5. `parseManual` (pasted text, lenient): rejects only debit-only messages.
6. `parse` (silent start-up scan, strict): needs salary keyword AND credit keyword AND no debit keyword.
7. `isCreditAlert` (import list): credited/deposited/received/salary words and no debit words (unless a salary word is present).
Limitation: a number with no Rs/INR/₹ marker is not detected.

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # edge-to-edge, SMS permission request, Compose entry
├── data/
│   ├── SalaryEntry.kt (amount, timestamp, sender, rawMessage, deductions), SalaryParser.kt (+ParseResult, SmsDetails), SalaryRepository.kt
│   ├── SenderRepository.kt  # user-typed sender names (SharedPreferences JSON)
│   ├── SalaryBreakup.kt     # BreakupItem, Breakup, BreakupRepository (user-typed breakup)
│   ├── UpdateRepository.kt  # AppLinks (repo/owner/Instagram URLs), ReleaseInfo, UpdateState, UpdateRepository (check/download/verify/install)
│   ├── SmsReceiver.kt       # live BroadcastReceiver (optional path, strict rules)
│   └── SmsInboxReader.kt    # scanInbox (strict, silent) + scanReport -> ScanReport(matches, otherCredits, scanned) for import (throws on read errors)
└── ui/
    ├── SalaryViewModel.kt   # entries, total, breakup, senders (typed + learned), manualSenders, candidates, otherCredits, scanInfo, scanError, addFromText, addManualEntry
    ├── Format.kt            # formatRupees (en-IN grouping), formatDate (date only at midnight)
    ├── theme/               # Color.kt, Theme.kt (outline = card border), Type.kt
    ├── components/          # BentoCard, HatchedProgress, PillTabs, PillButton, ScreenHeader, StableAmountText
    └── screens/             # DashboardScreen (Home + routes Home/Settings/Import via Crossfade), AddSalarySheet, SettingsScreen (breakup + UpdateCard + AboutCard), ImportScreen
app/src/main/res/ (icon: drawable/ic_launcher_foreground.xml, mipmap-anydpi-v26/, values/colors.xml, strings.xml, xml/file_paths.xml = FileProvider paths for cache/updates/)
keystore/ (debug.jks.b64 = shared debug key, keystore.properties.example = template for the private release key)
```
Dependencies of note: `material-icons-extended`, Compose BOM 2024.02.00, Kotlin 1.9.22 / Compose compiler 1.5.10, AGP 8.2.2. No networking library: the update checker uses `HttpURLConnection` + `org.json`.

## Build locally
Open in Android Studio (Hedgehog+), sync, run.

## CI: GitHub Actions workflow (automatic build + release)
`.github/workflows/release.yml` runs on every push to `main` (and manually via "Run workflow"):
1. Decodes the shared debug keystore, builds a **debug APK** (a failing debug build stops the job, so no failed build is ever published).
2. Attempts a **release APK** (signed only if keystore secrets exist; `continue-on-error`).
3. Computes the release number (existing release count + 1) -> tag `N`.
4. Writes `release_notes.md`: line `versionName: X.Y.Z` and line `versionCode: N` (read from `app/build.gradle.kts`), a blank line, then the commit message. **The in-app update checker depends on these two lines.** Keep them if the workflow is edited.
5. Publishes the GitHub Release named `Release N (vX.Y.Z)` with the APK(s). Auto-generated notes are off so the in-app notes stay short.
No unit tests exist yet, so the workflow only compiles.

➡️ Releases: https://github.com/abhim5yu/salary-tracker-app/releases
➡️ Workflow runs: https://github.com/abhim5yu/salary-tracker-app/actions

Debug tip: download the failed run's logs zip and grep for `e: file:///` (Kotlin compile errors) or `What went wrong`.

### Enabling signed release builds in CI (optional)
Repo Secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Release signing locally ("keys")
No private keystore is ever committed (the shared debug key is intentionally public and non-secret). Generate a private one with `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`, put it in `keystore/` (gitignored), copy `keystore/keystore.properties.example` to `keystore/keystore.properties` and fill it in.

## Known issues
- **Update checker never run on a device.** Points to watch: (a) releases published before 0.11.0 have no `versionName:` / `versionCode:` lines, so an app that looks at them reports "has no version info"; this only matters until the 0.11.0 release exists, and installs older than 0.11.0 do not contain the checker, so they must be updated by hand once; (b) the user must allow "install unknown apps" for this app the first time (the app opens that settings page); (c) GitHub's unauthenticated API allows about 60 requests per hour per IP; (d) an update signed with a different key (for example a Studio-built install) is refused with a clear message; (e) the "digest" field of release assets is optional, the check is skipped when it is missing.
- Amounts without a Rs/INR/₹ marker are not detected.
- Sender match is plain "contains" text (a very short name like "DK" will match unrelated messages; credits only).
- **Import by sender found nothing on the user's phone after 0.10.2** (user report). Cause NOT yet known. Candidates: (a) the salary SMS are not in this phone's SMS provider (pasted from another device, or the SMS app keeps them privately, e.g. an RCS chat or a vendor "service messages" folder); (b) SMS permission restricted for sideloaded apps (Android 13+ "Allow restricted settings"); (c) the real inbox text does not contain the payer name. 0.10.3 adds diagnostics ("Checked N messages" / "The app sees 0 messages" / error text) and an "Other credit messages" fallback list. NEXT STEP: ask the user for a screenshot of the import screen and act on it.
- A pasted SMS that has a date but no time shows the date only. Import by sender instead to get the exact SMS time.
- A real salary timestamp at exactly 00:00:00.000 would display as date only (practically never happens).
- Breakup items and manual entries cannot be edited in place (remove and re-add).
- The "Deductions" line compares the latest credit with the typed gross; it does not know about bonuses, arrears or partial months.
- **Cloud sync (mockup "Data Encrypted & Cloud Synced") is not implemented.** It needs a backend and an account the user must create (e.g. Firebase project + `google-services.json`, or Google Drive app-data folder with Google sign-in, or a self-hosted server). INTERNET permission now exists (update checker), but a backend is still a major dependency and needs the user's approval and choice first; never commit credentials (use GitHub Secrets / user-provided config).
- The silent start-up strict scan (needs the word "salary") and the SMS receiver still auto-add matching messages; left untouched.
- Gradle wrapper jar isn't committed; CI installs Gradle directly.
- Release APK never run on device; R8 minify could break something (also check that R8 keeps `org.json` / FileProvider usage working if the release build is ever shipped).
- Release numbering counts existing releases; deleting a release can cause a tag collision.
- The authoring AI has no Android toolchain: code is verified only through the user's CI logs and screenshots. v0.7.0 and earlier built and installed on the user's phone; 0.10.2 built and ran; 0.10.3 and 0.11.0 are not yet confirmed.

## Remaining tasks
- Confirm 0.11.0 builds (CI), then test the update flow on device: publish a newer version, open Settings -> Check for updates -> Download -> Install
- Get the user's screenshot of the import screen (see Known issues)
- Mockup groups 2, 3, 4 (see Mockup roadmap)
- Optional: true one-tap auto-add of new salary SMS, edit breakup items / entries in place, remove silent auto-scan/receiver, export/share history, unit tests for `SalaryParser` (so CI can run tests)

---

## AI Handover
If you are a new AI chat and do not know this project's development history, read the entire README before making any changes.

After completing your work, update the handover documentation with everything completed in the current version.

Document:

- Changes made.
- Features added or modified.
- Files affected.
- Architecture and technical decisions.
- Tests performed and their results.
- Known issues.
- Remaining tasks.

Maintain this documentation for every version so the next AI can continue development without losing context.

Never overwrite useful previous handover information.

### v0.11.0 (update checker + About, from the owner's master instructions)
User request: "Add check for update inside app, and add important stuff by checking your instructions". The owner's instructions (sections 18-20) require a Settings screen with About, an in-app update checker and a release workflow whose releases the checker can read.
- Changes made: new `data/UpdateRepository.kt` (`AppLinks`, `ReleaseInfo`, `UpdateState`, `UpdateRepository`); Settings got an **App update** card and an **About** card (app name, installed version + code, developer, description, repository name/owner, latest release info, GitHub / Releases / Instagram links); Home Settings pill shows a dot when an update is available and runs one quiet check per launch; manifest got `INTERNET`, `REQUEST_INSTALL_PACKAGES` and a FileProvider; new `res/xml/file_paths.xml`; workflow now writes `versionName:` / `versionCode:` + commit message into the release notes, names the release `Release N (vX.Y.Z)`, and turns auto-generated notes off.
- Architecture and technical decisions: the release tag stays a plain counter (1, 2, 3, as the owner asked earlier), so version info travels in the release notes, not the tag. The checker picks the debug APK (fixed key, installable as an update) and ignores the unsigned release APK. Verification = size, optional SHA-256 digest, package name, newer versionCode that matches the notes, same signing certificate. User must tap Install; Android shows its own confirmation (never silent). No new libraries (HttpURLConnection, org.json, FileProvider from core-ktx). Update state is a process-wide singleton (`UpdateRepository.getInstance`) shared by Home and Settings, no ViewModel change. Not done: unit tests (none exist), signed release APK (needs the owner's secrets), "existing installation can accept the update" check beyond the signature comparison.
- Files affected: data/UpdateRepository.kt (new), res/xml/file_paths.xml (new), AndroidManifest.xml, .github/workflows/release.yml, ui/screens/SettingsScreen.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.11.0 / versionCode 18), README.md. The handover instruction block above was also corrected to the owner's exact wording.
- Tests performed and their results: none (no Android toolchain in the authoring session). CI compile result pending.
- Known issues / remaining tasks: see the sections above.

### v0.10.3 (import still empty: diagnostics + manual fallback)
User report: after 0.10.2 the import screen still did not show the SMS messages. No error text or screenshot was provided, so the cause is unknown.
- Implemented: `SmsInboxReader.scanReport()` returns `ScanReport(matches, otherCredits, scanned)` (replaces `scanForSenders` / `scanForSender`; `scanInbox` unchanged). `SalaryViewModel.loadCandidates` fills `candidates`, `otherCredits` (up to 30 credit messages from any sender) and `scanInfo`. `ImportScreen` shows `scanInfo` in the "No credit message mentions ..." card and, when nothing matched, a list "Other credit messages in your inbox" whose cards import with one tap.
- Decision: do not guess further at the root cause without data; ship diagnostics plus a path that works whatever the cause.
- Files affected: data/SmsInboxReader.kt, ui/SalaryViewModel.kt, ui/screens/ImportScreen.kt, app/build.gradle.kts (0.10.3 / versionCode 17), README.md.
- Tests: none run.

### v0.10.2 (import by sender fix)
User feedback (screenshot of the import screen saying "No credit messages found that mention "DKH MOTORS LLP""): (1) make "Import by SMS sender" learn the sender from the salary messages already saved and auto fetch; (2) asked why it finds nothing when two salaries are already added.
- Answer to (2): the two saved salaries are not the reason. The scan returned an empty list. Likely cause: `SmsInboxReader` passed `ORDER BY date DESC LIMIT 3000` as the sort order, which Android 11+ can reject, and `SalaryViewModel.loadCandidates` swallowed all exceptions into an empty list. Fixed: no LIMIT (the loop stops after `scanLimit` rows), the scan throws on failure, the ViewModel stores the message in `scanError`, `ImportScreen` shows it. The silent start-up scan got the same LIMIT fix and a try/catch.
- Implemented (1): `SalaryViewModel.senders` = typed senders + payer names parsed from saved messages, de-duplicated; `manualSenders` = only the typed ones. `ImportScreen` shows "Remove sender" only for typed names.
- Decisions: kept the tap-to-import / Add all confirmation (the user rejected wrong auto-detected senders in 0.8.0); learned names come only from the user's own saved messages. Did not use the SMS address as a needle: it would match every credit alert from that bank.
- Files affected: data/SmsInboxReader.kt, ui/SalaryViewModel.kt, ui/screens/ImportScreen.kt, app/build.gradle.kts (0.10.2 / versionCode 16), README.md.

### v0.10.1 (fixes after user tested 0.10.0)
1. Remove button too exposed -> removed the pill; the card's ⋮ opens a `DropdownMenu` with **Remove**.
2. Date showed the moment of pasting -> `SalaryParser.messageTime()` reads the date/time written in the SMS; `SalaryRepository.loadEntries` corrects old "Pasted" entries; `formatDate` hides the time at exactly midnight (date only); manual past dates stored at midnight.
3. Entry cards: tap anywhere toggles the full message (`BentoCard(onClick = onToggle)`).
4. Hero total "jumping": whole-rupee count-up, `StableAmountText` (fixed-width digit cells), animation starts from the current total, smaller font above 11 characters. ASSUMPTION: the user's "animation should go till lakhs, not after that" was read as "no decimals after the rupee figure / keep it stable at lakh-sized totals"; confirm with the user.
5. `ImportScreen` lists already-saved messages under "Already saved (N) - nothing missed" with a check + "Saved" label; new ones stay on top with Add all (N).
- Files affected: ui/Format.kt, data/SalaryParser.kt, data/SalaryRepository.kt, ui/SalaryViewModel.kt, ui/components/StableAmount.kt (new), ui/screens/DashboardScreen.kt, ui/screens/ImportScreen.kt, app/build.gradle.kts (0.10.1 / versionCode 15), README.md.

### v0.10.0 (mockup group 1)
- User supplied two mockup images and asked for all of it including cloud sync. Work is split into groups (see Mockup roadmap); this version is group 1 only.
- Implemented: moved the inline import card, paste card and paste buttons off Home into `AddSalarySheet` opened by a floating "Add salary" button; manual entry form (amount, source, date, itemized deductions); `SalaryEntry.deductions` + `deductionTotal`; `SalaryRepository` persists/loads `deductions` (optJSONArray, so old saves still load); Home hero shows "Cumulative salary (All-time)", "<Mon> payout: X of Y (N%)", "Deductions: Z (W itemized)"; entry cards show the source and an arrow icon.
- Decisions: custom overlay sheet instead of `ModalBottomSheet` (experimental API, no compiler available to check); no new dependencies.
- Files affected: data/SalaryEntry.kt, data/SalaryRepository.kt, ui/SalaryViewModel.kt, ui/screens/AddSalarySheet.kt (new), ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.10.0 / versionCode 14), README.md.

### v0.9.0
- The built-in company salary breakup was useless as hard-coded data; the user wants to check, from the money received, how much the company took, so the breakup is empty by default and entered manually.
- Implemented: `Breakup` + `BreakupRepository` (user-typed earnings/deductions, JSON in SharedPreferences, key `breakup`) replaced the static `object SalaryBreakup`; `SettingsScreen` takes the ViewModel with Add earning / Add deduction forms, ✕ to remove, computed totals, read-only Annual tab; Home progress/caption use the typed gross.
- Decision: no data migration needed (the old breakup was never stored).
- Files affected: data/SalaryBreakup.kt, ui/SalaryViewModel.kt, ui/screens/SettingsScreen.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.9.0 / versionCode 13), README.md.

### v0.8.0
- User feedback on 0.7.x: (1) no presets / no auto-detected senders - the user adds sender names manually; (2) remove the decorative ">" arrow; (3) after adding a sender, show THAT name as the chip; tapping it lists the money; tapping the money imports it; (4) avoid duplicates.
- Implemented: `SenderRepository`; `SmsInboxReader.scanForSender()`; `ImportScreen(viewModel, sender, onBack)`; `SalaryViewModel.senders/addSender/removeSender/candidates/...`; `Route.Import(sender: String)`; `SalaryParser.dedupKey`.
- Files affected: SenderRepository.kt (new), SalaryParser.kt, SmsInboxReader.kt, SalaryRepository.kt, SalaryViewModel.kt, DashboardScreen.kt, ImportScreen.kt, app/build.gradle.kts (0.8.0 / versionCode 12), README.md.
- Tests: UTR/RRN/Ref-No regex checked with a Python equivalent (reference SMS -> FBPT263351790804; UPI Ref No; RRN; refund sentence -> no match).

### v0.7.1
- Bug: "App not installed" when updating. Root cause: CI debug APK signed with a different random debug key on every run. Fix: fixed non-secret debug keystore committed as `keystore/debug.jks.b64`, decoded by the workflow, applied to the `debug` build type (`sharedDebug` signing config). Required a one-time uninstall.

### v0.7.0
- Import by payer named inside the SMS (`by Sender ...`) with chips auto-detected from the inbox (replaced in 0.8.0 by manual senders). Added `SmsDetails`/`SalaryParser.details()`.

### v0.6.0
- Mockup UI (header + Settings pill, hero total, import card, paste card, Latest/All history pills, entry cards) and company salary breakup in a Settings screen (static; made user-entered in 0.9.0). Navigation via `Crossfade` over a private `Route` sealed class + `BackHandler`. Added `material-icons-extended`, neutral black dark palette with `outline` card border, edge-to-edge + `DeviceDefault.NoActionBar`.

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
