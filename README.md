# Salary Tracker

## Project purpose
Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS (or import credit SMS from a sender, or type a payout in),
the app saves it and shows the running total in big text at the top, and compares each month's bank credit with the salary breakup the user typed in, so the user can see how much differs from what they should get. Minimal, premium, Nothing OS inspired (black + neon lime, rounded bento cards). Local only: salary data is never sent to a server.

**Version:** 0.15.1 (versionCode 23). Final UX polish pass on the Home screen (no new features). Improvement roadmap group 3 (All History: Financial Year selector, FY totals, search) partially done - see "Improvement roadmap".

## Features
- **Home**: header ("Total salary" + Settings pill, with a small lime dot when an app update is available); **hero total** = all-time sum of bank credits, labelled "Received in bank, all-time (not gross)"; **month card** (see below); Latest / All history pill tabs; entry cards; **Add salary** pill button in a bar below the list. With no records at all, the month card is replaced by an **empty state** (what to do + an Add salary button).
- **Month card** (`DashboardScreen.kt` `MonthCard`, numbers from `Reconciliation.summarize`): month selector (< Dec 2026 >, from the first salary's month to the current month; default = month of the latest salary), payout count, thin hatched progress bar (received / gross, 10dp), "Received X of Y gross (N%)", three tiles **Gross | Itemized deductions | Received** (amounts stay on one line and shrink to fit narrow tiles), then a compact reconciliation summary: **Difference** ("X less than expected" / "X more than expected" / "Matches the expected salary") and, whenever an unexplained amount exists (`abs(unexplained) >= 0.005`), **Unexplained** shown prominently in lime so it's easy to spot. A **Show details** row (collapsed by default, tap to expand, 48dp tall, announces Expanded/Collapsed) reveals Expected net, Received in bank and Itemized on this month's payouts - nothing is removed, just tucked away until asked for. A **Review difference** button stays visible (outside the collapsible part) whenever there's an unexplained amount. Without a typed breakup it only shows Received and a hint to add the breakup; a month without payouts says so.
- **Reconciliation maths** (`data/Reconciliation.kt`, pure Kotlin, unit tested). Everything rounded to paise. `received` = sum of the month's bank credits (by credit date in the device time zone); `gross` = sum of typed earnings; `configuredDeductions` = sum of typed deductions in Settings (e.g. PF, ESI); `expectedNet` = gross - configuredDeductions; `difference` = expectedNet - received (positive = got less); `categorised` = deductions the user typed on that month's payouts; `unexplained` = difference - categorised (NEVER assumed to be a deduction); `totalShortfall` = gross - received. Example from the spec: gross 13,000, PF 780, ESI 98, received 11,314 -> expected net 12,122, difference 808, unexplained 808 (or 0 once 808 is categorised), shortfall 1,686. Without a breakup (gross 0) the comparison fields are 0.
- **Financial Year summary** (`Reconciliation.summarizeFinancialYear` -> `YearSummary`, pure Kotlin, unit tested; `FinancialYearCard` in `DashboardScreen.kt`): an Indian FY (1 Apr - 31 Mar) totalled from every month in it that has at least one payout - a month with nothing recorded contributes 0, never a phantom "expected but received nothing". Shown above the All History list with a horizontally-scrolling FY pill selector (`FY 2026-27` etc., newest FY last, defaults to the latest). Totals: payout count, Received, and when a breakup is typed also Gross, Itemized deductions and Unexplained (summed across the FY's months).
- **All History search**: a text field under the FY card filters the shown list by amount, source/sender, or date (whatever `formatDate`/`formatRupees` would print), case-insensitive; "No transactions match this search in FY X-Y" when the filter leaves nothing. Only affects the "All history" tab - "Latest" still always shows the 5 most recent entries overall.
- **Discrepancy resolver** (`DiscrepancySheet.kt`, bottom sheet opened by "Review difference" on the month card): categorises the Unexplained amount by adding ONE itemized item to a payout in that month. Categories: Loss of Pay, Overtime / Bonus, Advance Recovery, Professional Tax, Custom Adjustment (with a Reduces received / Adds to received toggle). Loss of Pay / Advance Recovery / Professional Tax are stored as a POSITIVE itemized amount (received was less than expected); Overtime / Bonus is stored as a NEGATIVE one (received was more). Shows Unexplained before and after before the user taps Apply; if the month has more than one payout, the user picks which one the item is added to. Applies to that one payout only; never changes the salary breakup or any other month. `SalaryViewModel.applyAdjustment`.
- **Transaction detail screen** (`TransactionDetailScreen.kt`, opened via a card's ⋮ menu -> **View details**): shows the full amount, source, received date/time, itemized deductions and the original SMS/message text in full (no more 2-line truncation). **Edit** changes the amount, source, date and itemized deductions of THAT ONE payout only (never the salary breakup or any other payout) - this is also how an unexplained difference can be categorised by hand without the discrepancy resolver. **Delete** asks for confirmation first. `SalaryViewModel.updateEntry`; entries now carry a stable `id` (`SalaryEntry.id`, a UUID) so edit/delete target the right one even if amount/date/message are not unique; older saves get an id assigned once on load.
- **Hero total animation** (`StableAmountText.kt`): counts up whole rupees only, fixed-width digit cells (no jitter), starts from the current value, settles on the exact amount; font drops from 54sp to 44sp above 11 characters.
- **Add Salary sheet** (`AddSalarySheet.kt`, custom bottom sheet over a scrim, scrolls): (1) **Paste & add from clipboard**, (2) **Import by SMS sender** (chips + Add sender; tapping a chip opens the import screen), (3) **Enter manually** (amount received, source, date dd/MM/yyyy, itemized deductions list). Its text field (`SheetField`) now lives in `ui/components/FormField.kt` so the transaction edit form, the discrepancy sheet and the history search box reuse it instead of duplicating it. Since 0.15.1 the **Add salary** button is NOT overlaid on the list any more: Home is a `Column` with the `LazyColumn` (weight 1) above a bottom bar holding the button (bottom-right, same look), so the list simply ends above the button and it can never sit over a transaction's text or ⋮ menu on any screen height or font size. (Before 0.15.1 it floated over the list with a fixed 132dp bottom padding as a guard.)
- **Import by sender**: chips = typed names + the payer name learned from saved salary messages (`SalaryParser.details(raw).payer`). The import screen scans the SMS inbox (newest 3000) for credit messages whose body or address contains the name; new ones first (tap amount or Add all (N)), already saved ones below under "Already saved (N) - nothing missed"; when nothing matches it says how many messages it read and lists up to 30 other credit messages; read errors are shown. Needs READ_SMS.
- **No duplicates**: identity = `SalaryParser.dedupKey` (UTR / RRN / Ref No, else normalized text) on EVERY way in: paste, import, silent scan and the live SMS receiver (`addEntry` now delegates to `addManual`), plus same sender + timestamp + amount.
- **Entry cards**: compact row (44dp icon), amount, then source + " • " + date on one line, "Deductions -X" if typed, message snippet (2 lines with ellipsis, tap the card to expand), ⋮ menu (48dp target, TalkBack label "More options for ₹X payout") with **View details** (opens the transaction detail screen) and **Remove** (no confirmation here; the detail screen's Delete does confirm).
- **Touch targets / accessibility (0.15.1)**: `PillButton` is at least 48dp tall and announced as a button; month arrows 48dp (disabled state announced); ⋮ 48dp; Show details row 48dp; the Settings pill reports "Update available" to TalkBack when the lime dot is shown.
- **Received date/time**: SMS import = real SMS time; pasted SMS = date written in the text (date only unless the text has a time); manual = typed date (past dates stored at midnight = date only).
- **Settings** (top to bottom): salary breakup (manual, monthly/annual tabs, add/remove items), **App update** card, **About** card (name, version, code, developer, repository, latest release, GitHub / Releases / Instagram links).
- **Update checker** (`UpdateRepository.kt`): reads the latest GitHub Release (`versionName:` / `versionCode:` lines in its notes), compares versionCode, downloads the debug APK, verifies (size, SHA-256 digest if present, valid APK, package, newer version matching the notes, same signing certificate), user taps Install -> Android installer via FileProvider. Never silent. Quiet check once per launch, dot on the Settings pill. Permissions: INTERNET, REQUEST_INSTALL_PACKAGES. This is the only network use.
- Local-only storage (SharedPreferences + JSON).
- **Unit tests** (`app/src/test/...`): `ReconciliationTest` (spec example, categorised deductions incl. signed discrepancy-resolver items, monthly vs all-time independence, several payouts, overpayment, no breakup, rounding, month boundary in Asia/Kolkata, month range, progress, FY boundary/range/summary) and `SalaryParserTest` (reference SMS amount, payer, UTR key, credit/debit, dates). Run by CI before every build. The repository/viewmodel layer (edit/delete/apply-adjustment) needs an Android `Context` and is NOT unit tested (no instrumentation test setup in this project yet); it was checked by hand against the code. The v0.14.0, v0.15.0 and v0.15.1 UI work (layout only, no calculation changes beyond the tested `YearSummary` maths) was also checked by hand only - these sessions had no Android toolchain to render a preview or run on a device.

## Improvement roadmap (owner's specs: "Salary Tracker - UI/UX & Feature Improvements" and the later, larger "TOTAL SALARY - Complete App Upgrade" - the two overlap heavily and are tracked as ONE roadmap; cloud sync is DROPPED because no salary data may leave the device)
Priorities (from the owner, latest spec first): correctness, data safety, UI/UX quality, features. Rules: preserve data/architecture/design, no extra navigation tabs, small tested groups, keep release signing and update compatibility, never silently classify an unexplained amount, never touch the master breakup when editing one transaction, attach payslip files and present exports as personal records (not official payslips).
- **Group 1 (DONE in 0.12.0)**: calculation core + tests + CI test step; month selector; gross / deductions / received; clearer total label; empty state; duplicate prevention on all paths; no more first-frame 0 total.
- **Group 2 (DONE in 0.13.0, UI refined in 0.14.0; unverified on device)**: transaction detail screen (view everything, edit amount/source/date/itemized deductions, delete with confirmation, original message in full); discrepancy resolver bottom sheet (Loss of Pay / Overtime-Bonus / Advance Recovery / Professional Tax / Custom Adjustment, before/after, applies to one payout); stable entry `id` for reliable edit/delete. 0.14.0 then tightened the month card (collapsible reconciliation details, thinner progress bar, Unexplained kept prominent) and fixed the Add salary button overlapping the transaction list, purely as a UI/UX pass - no calculations, storage or navigation changed.
- **Group 3 (PARTIALLY DONE in 0.15.0)**: Financial Year selector + FY totals card + text search (amount/employer-sender/date) in All History - DONE. Still pending: a salary calendar of credit dates; a clear manual vs SMS-imported badge on entry cards; duplicate SMS detection feedback (so the user can see why an SMS was skipped as a duplicate); a monthly comparison chart (Compose Canvas, no chart library) and dedicated gross/net/deduction history views beyond the FY card's totals.
- **Group 4**: SMS rules improved to match EITHER a bank SMS header (e.g. HDFCBK) OR an employer keyword in the body (e.g. DKH MOTORS LLP), both user-configurable; duplicate detection also considers bank account last 4 digits when available; optional automatic salary SMS capture with a local notification per the owner's permission/background rules (needs explicit enable, never uploads SMS).
- **Group 5**: Settings -> Salary Breakup gets a Save Changes action, editable item names and validation; optional statutory calculators (EPF employee 12% with optional ₹15,000 wage ceiling, ESI employee 0.75% with ₹21,000 gross eligibility, Professional Tax with state/slab selection) clearly marked as depending on eligibility, never assumed for everyone; Salary Revision History ("Effective From" month/year, preserves the old breakup, historical months keep using the revision that was active then).
- **Group 6**: Backup & Restore (export to JSON, export to CSV, export to PDF statement clearly marked as a personal record and not an official payslip, restore from JSON with confirmation and duplicate/overwrite protection); attach a payslip PDF/image to a transaction (detail screen).
- **Group 7**: optional app lock (BiometricPrompt via `androidx.biometric`, approved by the owner; device-credential fallback, never stores biometric data, never locks the user out of their own records); Settings reorganised into named sections (Salary Breakup, Salary Revisions, SMS Import, Notifications, Security, Backup & Restore, App Updates, About); haptics; final UI polish.

## APK signing (why "App not installed" happened)
Android only updates an installed app if the new APK is signed with the SAME key. Before v0.7.1 every CI run generated a new random debug key, so updates failed.
- **Debug APK (`app-debug.apk`) - the one to install and the one the update checker downloads**: signed with a fixed, NON-secret key committed as `keystore/debug.jks.b64` (PKCS12, alias `androiddebugkey`, password `android`). CI decodes it; `app/build.gradle.kts` applies it to the `debug` build type when the file exists.
- **Release APK**: signed with the user's private key only if repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` are set (GitHub repo -> Settings -> Secrets and variables -> Actions -> New repository secret); otherwise unsigned. Different signature from debug -> never switch between them without uninstalling. The update checker ignores it.
- Local Android Studio builds use Studio's own debug key -> uninstall before switching between a Studio install and a CI APK.

## Stored data (all on device, SharedPreferences `salary_tracker_prefs`)
- `entries`: JSON array of salary entries `{id, amount, timestamp, sender, rawMessage, deductions:[{name, amount}]}`. Entries from before 0.10.0 have no `deductions` and load with an empty list. Entries from before 0.13.0 have no `id`: one (a random UUID) is assigned on load and saved once. Entries with sender "Pasted" get their timestamp corrected from the SMS date on load.
- `breakup`: `{"earnings":[{name, amount}],"deductions":[...]}` typed in Settings. Nothing is built in.
- senders: user-typed sender names (`SenderRepository`).

## How SMS parsing works (no AI, no bank-specific templates)
`SalaryParser` is rule-based. Reference SMS the user gave (Canara Bank NEFT credit):
`An amount of INR 11,314.00 has been credited to XXXXX12054 on 01/12/2026 towards NEFT by Sender DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587, FEDERAL BANK, INFORMATION TECH, UTR FBPT263351790804, Total Avail. Bal INR 13669.18- Canara Bank`
1. `extractAmount`: `Rs`/`Rs.`/`INR`/`₹` + number; amounts shortly after balance words are skipped -> 11,314.00, not 13669.18.
2. `details(text)` -> `SmsDetails(payer, bank, account)`.
3. `dedupKey(text)`: UTR/RRN/Ref No regex `\b(?:utr|rrn|ref\.?\s*no\.?)[^A-Za-z0-9]{0,3}([A-Za-z0-9]{8,})`, else normalized text.
4. `messageTime(text)`: date (and optional time) written in the SMS; null if none.
5. `parseManual` (pasted, lenient: rejects debit-only), `parse` (silent scan, strict), `isCreditAlert` (import list).
Limitation: a number with no Rs/INR/₹ marker is not detected. Group 4 of the roadmap adds matching on a bank SMS header OR an employer keyword, both configurable; not implemented yet.

## Architecture
```
app/src/main/java/com/salarytracker/
├── MainActivity.kt          # edge-to-edge, SMS permission request, Compose entry
├── data/
│   ├── SalaryEntry.kt, SalaryParser.kt (+ParseResult, SmsDetails), SalaryRepository.kt (now also update(id, entry))
│   ├── Reconciliation.kt    # MonthSummary + YearSummary + Reconciliation (pure, tested): monthOf, monthRange, allTimeReceived, summarize, financialYearOf, financialYearRange, summarizeFinancialYear
│   ├── SenderRepository.kt, SenderScanner.kt, SettingsRepository.kt, SalaryBreakup.kt (BreakupItem, Breakup, BreakupRepository)
│   ├── UpdateRepository.kt  # AppLinks, ReleaseInfo, UpdateState, UpdateRepository
│   ├── SmsReceiver.kt       # live BroadcastReceiver (strict rules)
│   └── SmsInboxReader.kt    # scanInbox (strict, silent) + scanReport (import)
└── ui/
    ├── SalaryViewModel.kt   # entries (repository StateFlow), total, breakup, senders, manualSenders, candidates, otherCredits, scanInfo, scanError, addFromText, addManualEntry, updateEntry, applyAdjustment
    ├── Format.kt            # formatRupees (en-IN), formatDate (date only at midnight)
    ├── theme/, components/ (BentoCard, HatchedProgress (optional height param), PillTabs, PillButton (min 48dp, Role.Button), ScreenHeader, StableAmountText, FormField/SheetField)
    └── screens/             # DashboardScreen (Home + MonthCard + FinancialYearCard + routes Home/Settings/Import/Detail), AddSalarySheet, DiscrepancySheet, TransactionDetailScreen, SettingsScreen, ImportScreen
app/src/test/java/com/salarytracker/data/   # ReconciliationTest, SalaryParserTest (JUnit 4.13.2, the only test dependency)
app/src/main/res/ (icon, strings, xml/file_paths.xml)
keystore/ (debug.jks.b64 = shared debug key, keystore.properties.example)
```
Dependencies: Compose BOM 2024.02.00, material-icons-extended, Kotlin 1.9.22 / compiler 1.5.10, AGP 8.2.2, JUnit (test). No networking library (HttpURLConnection + org.json).

## Build locally
Open in Android Studio (Hedgehog+), sync, run. Unit tests: `gradle testDebugUnitTest`.

## CI: GitHub Actions workflow (automatic test + build + release)
`.github/workflows/release.yml` runs on every push to `main` (and manually):
1. Decodes the shared debug keystore.
2. **Runs unit tests (`gradle testDebugUnitTest`); a failing test stops the job, so nothing is released.**
3. Builds the debug APK (a failing build also stops the job), then attempts a release APK (`continue-on-error`).
4. Release number = existing release count + 1 -> tag `N`.
5. Writes `release_notes.md`: `versionName: X.Y.Z`, `versionCode: N` (from `app/build.gradle.kts`), blank line, commit message. **The in-app update checker depends on these lines.**
6. Publishes `Release N (vX.Y.Z)` with the APK(s).

➡️ Releases: https://github.com/abhim5yu/salary-tracker-app/releases
➡️ Workflow runs: https://github.com/abhim5yu/salary-tracker-app/actions

Debug tip: download the failed run's logs zip and grep for `e: file:///` (Kotlin compile errors), `What went wrong` or `FAILED` (unit tests).

### Enabling signed release builds in CI (optional)
Repo Secrets: `KEYSTORE_BASE64` (`base64 -w0 release.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

## Release signing locally ("keys")
No private keystore is ever committed (the shared debug key is intentionally public and non-secret). Generate one with `keytool -genkey -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias salarytracker`, put it in `keystore/` (gitignored), copy `keystore/keystore.properties.example` to `keystore/keystore.properties` and fill it in.

## Known issues
- **0.15.0 and 0.15.1 were never compiled, run or screenshotted by their author (no Android toolchain in those sessions).** CI (tests + build) is the first real run; read the CI log first if anything fails. 0.15.1 touches only `DashboardScreen.kt`, `PillButton.kt` and `app/build.gradle.kts` (version) - if CI fails, start there.
- 0.15.1: the Add salary button now lives in a bar below the list (no overlay), which costs roughly 70-80dp of list height on every screen; not checked on a real device or on small/large screens. Content is not width-capped on tablets / landscape (stretches full width as before).
- 0.15.1: the Discrepancy sheet's own close icon (40dp) and its chip pills were left as they were (the pills inherit the new 48dp minimum from `PillButton`); the Review difference sheet and the other screens were not otherwise touched.
- Group 3 is only partially done: no salary calendar, no manual-vs-SMS badge, no duplicate-detection feedback, no chart yet (see "Improvement roadmap").
- The FY totals card does not accent the Unexplained figure in lime the way the month card does (`Metric` has no accent variant yet) - cosmetic only, the number itself is correct.
- The discrepancy resolver and the transaction edit form were checked by hand against the code, not run on a device or covered by an instrumentation test (they need an Android `Context`, and this project has no instrumentation test setup yet - only pure-Kotlin JVM unit tests).
- When a month has more than one payout, the discrepancy resolver lets the user pick which payout an adjustment is added to (default = the most recent); it does not split one adjustment across several payouts.
- Attaching a payslip PDF/image to a transaction is NOT implemented yet (roadmap group 6).
- The Home "Latest" tab still shows the latest 5 entries overall regardless of FY/search (by design - FY + search only apply to "All history").
- Update checker never run on a device (see v0.11.0 notes): installs older than 0.11.0 must be updated by hand once; "install unknown apps" must be allowed; GitHub API allows ~60 requests/hour per IP; an update signed with another key is refused.
- Import by sender found nothing on the user's phone after 0.10.2 (cause unknown: SMS not in this phone's provider / permission restricted / text differs). 0.10.3 added diagnostics and an "Other credit messages" fallback. NEXT STEP: ask the user for a screenshot of the import screen.
- Amounts without a Rs/INR/₹ marker are not detected. Sender match is plain "contains" text; group 4 adds a bank-header-OR-employer-keyword rule.
- A pasted SMS with a date but no time shows the date only. A real timestamp at exactly 00:00:00.000 would display as date only.
- Breakup items cannot be edited in place yet, and there are no statutory calculators or salary revision history yet (group 5).
- No backup/restore or export yet (group 6). No biometric lock yet (group 7).
- The silent start-up strict scan and the SMS receiver still auto-add matching messages.
- Gradle wrapper jar isn't committed; CI installs Gradle directly. Release APK never run on a device (R8 minify risk). Release numbering counts existing releases.

## Remaining tasks
- Confirm 0.15.1 (and 0.15.0): CI green (tests + build), then on a real phone check: Add salary bar never covers a card at the end of the list, Review difference appears whenever Unexplained is shown, Gross/Itemized deductions/Received amounts fit on a narrow phone and with large font size, ⋮ / month arrows / Show details are easy to tap, All history shows the FY pill selector + FY totals + search box, picking a different FY updates the totals and list, search actually filters, "Latest" tab is unaffected
- Finish group 3: salary calendar, manual-vs-SMS badge, duplicate-detection feedback, monthly chart
- Improvement roadmap groups 4-7 (see above; this now also covers everything in the owner's "TOTAL SALARY" spec)
- Get the user's screenshot of the import screen (and, if the dashboard still isn't quite right, a screenshot of that too)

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

### v0.15.1 (final UX polish pass - Home screen only, no new features)
Owner asked for 8 polish items and explicitly "no redesign, new features, dependencies or unrelated changes", keeping the dark lime Nothing-inspired look, calculations, storage, settings, navigation and update mechanism untouched. Items 2 (SMS preview 2 lines + ellipsis) and most of 5 (expandable reconciliation details) were already in place from 0.14.0 and were left as they were.
- Changes made: (1) **Add salary button**: Home is now a `Column` - `LazyColumn` (`weight(1f)`, bottom content padding 132dp -> 16dp) above a bottom bar (`background`, 20dp sides, 8dp top, 12dp bottom) holding the unchanged-looking Add salary pill at the bottom-right, so the list can never run underneath it at any screen height or font scale; the sheets/scrims stay in the outer `Box`. (3) Entry card: spacing 5dp -> 6dp, message preview alpha 0.7 -> 0.85 (readability). (4) `Metric` (month + FY cards): amount is single-line (`maxLines = 1`, `softWrap = false`) and shrinks 16sp -> min 11sp via `onTextLayout`/`didOverflowWidth` instead of wrapping; label max 2 lines; the tile rows are bottom-aligned so amounts line up when a label wraps. (5/6) `MonthCard`: new `hasUnexplained = abs(s.unexplained) >= 0.005` now drives the lime **Unexplained** row, the "not counted as deductions" note and the **Review difference** button (before, they keyed on `difference != 0`, which hid them when received matched expected but itemized deductions had been over-entered, and showed a "Unexplained 0" row + button after a difference was fully itemized); the "Itemized on this month's payouts" detail row shows when the difference is non-zero or anything is itemized. (7) Touch targets/accessibility: `PillButton` `heightIn(min = 48.dp)` + `Role.Button`; month arrows 40 -> 48dp with `enabled` passed to `clickable` (disabled is announced) and `Role.Button`; entry ⋮ 36 -> 48dp with `Role.Button` and content description "More options for ₹X payout"; Show details row `heightIn(min = 48.dp)`, `Role.Button`, `stateDescription` Expanded/Collapsed; Settings pill `Box` merges semantics and reports "Update available" when the dot shows; month label/payout count `maxLines = 1`, label padding 8 -> 4dp to make room for the bigger arrows. (8) Different screen sizes: handled by construction (stacked layout, shrinking amounts, bottom-aligned tiles) - NOT verified visually.
- Features added or modified: none (presentation + accessibility only). Calculations, `Reconciliation`, `DiscrepancySheet`, storage, navigation, Settings and `UpdateRepository` untouched.
- Files affected: ui/screens/DashboardScreen.kt, ui/components/PillButton.kt, app/build.gradle.kts (0.15.1 / versionCode 23), README.md.
- Architecture and technical decisions: stacking the list and the button (instead of keeping an overlay with a fixed inset) was chosen because a fixed inset cannot guarantee "never overlaps" with big fonts or short screens; the button keeps its position and style. The 48dp minimum and `Role.Button` live in the shared `PillButton` so every pill benefits (FY pills, chips in the Discrepancy sheet, Settings pill, sheet buttons grew to 48dp where they were smaller). The Unexplained logic uses `s.unexplained` directly (already the single source of truth from `Reconciliation.summarize`); no maths changed. No new dependencies.
- Tests performed and their results: NONE run. This session had no Android/Gradle toolchain (the sandbox cannot reach Google Maven) and cannot read GitHub Actions results, so nothing was compiled, no unit test was executed and no screen was rendered. The change was pushed to `main`; CI (`release.yml`: unit tests -> debug build -> release) is the first real verification and a failing run publishes nothing. Existing unit tests (`ReconciliationTest`, `SalaryParserTest`) are unaffected in theory (no data-layer file changed).
- Known issues / remaining tasks: see "Known issues" and "Remaining tasks" above (0.15.1 bullets).

### v0.15.0 (roadmap group 3, partial: Financial Year selector, FY totals, All History search)
User re-sent the full "TOTAL SALARY - Complete App Upgrade" spec with no new instructions attached to it - treated as "continue the merged roadmap", so this is group 3 of the 7-group roadmap (the spec's own section 7 "All History"), picked over its own group-3 (SMS rules/auto-capture) because it's the safer, more self-contained next step and the roadmap in this README already had it as group 3.
- Changes made: `data/Reconciliation.kt` gained `YearSummary` (startMonth, endMonth, count, hasBreakup, gross, received, expectedNet, difference, categorised, unexplained, itemized, and a computed `label` like "2026-27"), `financialYearOf(month)` (FY starts 1 April), `financialYearRange(entries, now, zone)` (list of FY starting years from the earliest entry to the current FY), and `summarizeFinancialYear(entries, breakup, fyStartYear, zone)` (sums the `MonthSummary` of every month in that FY that actually has a payout - a month with nothing recorded adds nothing). `DashboardScreen.kt`: when the "All history" tab is selected and there's at least one entry, a new item shows a horizontally-scrolling FY pill row, a new `FinancialYearCard` composable (payout count + Received, and when a breakup exists also Gross/Itemized deductions/Unexplained), and a `SheetField` search box; `visibleEntries` for that tab is now filtered to the selected FY and, if the search box has text, to entries whose formatted amount, sender/payer, or formatted date contains it (case-insensitive); an empty-result message is shown when the filter leaves nothing. The "Latest" tab (`tabIndex == 0`) is completely unaffected - still the 5 most recent entries overall, no FY/search applied.
- Features added or modified: Financial Year selector + FY totals card + text search, all scoped to the "All history" tab only.
- Files affected: data/Reconciliation.kt, ui/screens/DashboardScreen.kt, app/src/test/java/com/salarytracker/data/ReconciliationTest.kt (4 new cases: FY boundary, FY range, FY summary with one month, FY summary across two months, empty-FY summary), app/build.gradle.kts (0.15.0 / versionCode 22), README.md.
- Architecture and technical decisions: FY totals are built entirely from the existing `summarize()` per month and summed, so there is exactly one source of truth for the per-month maths - no new calculation paths to keep in sync, and `Reconciliation.summarize`/`MonthSummary` themselves were not touched (existing tests for them are untouched and still valid). A month with zero payouts contributes 0 to every FY total rather than, say, the full expected gross for a month nobody was paid in, matching the existing "never assume" philosophy. Search is a simple in-memory filter over already-loaded entries (no new storage, no index) since the dataset is a single person's salary history, not expected to be large. `SheetField` (already shared since 0.13.0) is reused for the search box rather than writing a new text field. No new dependencies, colors or navigation routes.
- Tests performed and their results: 4 new `ReconciliationTest` cases for the FY maths (boundary at Apr 1, range from first entry to current FY, a single-month FY summary matching the spec's gross-13000/net-12122/difference-808 example, a two-month FY summary, and an empty FY summary) added - not executed by the author (no toolchain in this session, as in every prior version). The new `DashboardScreen.kt` UI (FY pills, FinancialYearCard, search filtering) has no automated test and was not run on a device or screenshotted.
- Known issues / remaining tasks: see the sections above.

### v0.14.0 (UI refinement: dashboard spacing, collapsible reconciliation, FAB overlap fix)
User request ("UI Refinement - Total Salary") said a screenshot was attached, but no file was actually present in the conversation - proceeded from the written description plus the existing `DashboardScreen.kt`/`HatchedProgress.kt` code (already loaded earlier in this session). This is a pure UI/UX pass: no calculations, storage, navigation routes or feature behaviour changed.
- Changes made: `HatchedProgress` gained an optional `height` param (default unchanged at 18dp; `MonthCard` now uses 10dp) and slightly tighter hatch spacing/stroke so it still reads well thinner. `MonthCard`: the three tiles and Difference row are unchanged, but **Unexplained** is now always shown right under Difference (bold, lime) when the month doesn't match, while **Expected net**, **Received in bank** and **Itemized on this month's payouts** moved into a new collapsible "Show details / Hide details" row (collapsed by default per month, `remember(s.month)`, animated chevron + expand/shrink). **Review difference** stays visible outside the collapsed section whenever there's a gap. Card-level `Column` spacing 14dp -> 12dp; reconciliation rows 6dp. `HomeScreen`: `LazyColumn` top padding 16dp -> 14dp, vertical arrangement 16dp -> 14dp, and **bottom content padding raised to 132dp** (was 110dp) with the floating Add salary button's own padding changed to a plain 20dp-end/24dp-bottom offset, so the button's reserved footprint is clearly inside that inset and can no longer sit over the last entry card's text or ⋮ menu. `EntryCard` tightened: 48dp icon -> 44dp, source+date now share one row ("Source • Date", ellipsized) instead of two separate lines, row spacing 4dp -> 5dp, ⋮ target 40dp -> 36dp - all to read as more compact per the "keep transaction cards compact" ask.
- Features added or modified: none (presentation only). Existing Review difference / View details / Edit / Delete / Remove actions are all still wired exactly as in 0.13.0.
- Files affected: ui/components/HatchedProgress.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.14.0 / versionCode 21), README.md.
- Architecture and technical decisions: kept everything in the existing `MonthCard`/`EntryCard` composables rather than splitting them further, since the owner's rule is "modify only the necessary UI components"; the collapse state is local `remember` (not persisted) and intentionally resets to collapsed when the month changes, so switching months doesn't carry over an expanded section that no longer makes sense; no new dependencies; colors/typography/BentoCard radius/background all untouched (still `#0D0E0C` / `#171916` / `#D4FF33` from the existing `theme/` files, not re-checked file-by-file this session since nothing there needed to change).
- Tests performed and their results: none of the existing reconciliation/parser tests needed changes (no calculation touched) and they were not re-run (no toolchain in this session, as in every prior version). The layout change itself has no automated test and was not run on a device or screenshotted - verify the four bullets under "Remaining tasks" on a real phone or emulator before trusting it.
- Known issues / remaining tasks: see the sections above, especially the missing-screenshot note.

### v0.13.0 (improvement spec, group 2: transaction detail + discrepancy resolver)
The owner also sent a larger, more detailed upgrade spec ("TOTAL SALARY - Complete App Upgrade") in this session. It was NOT started as a separate project: it was compared against the existing 6-group roadmap (they overlap heavily - reconciliation, transaction management, SMS, breakup/statutory, revisions, backup, biometric) and merged into the SAME roadmap, now 7 groups (see "Improvement roadmap"). This version is group 2.
- Changes made: `SalaryEntry` gained a stable `id: String` (UUID), persisted and migrated for older saves on load; `SalaryRepository.remove` now matches by id and gained `update(id, entry)`; `SalaryViewModel` gained `updateEntry(...)` and `applyAdjustment(entryId, name, amount)`; new `TransactionDetailScreen.kt` (view everything about one payout, edit amount/source/date/itemized deductions, delete with an `AlertDialog` confirmation, full original message); new `DiscrepancySheet.kt` (categorise Unexplained into Loss of Pay / Overtime-Bonus / Advance Recovery / Professional Tax / Custom Adjustment, with a before/after preview and a payout picker when a month has more than one); `DashboardScreen.kt` got a `Route.Detail`, a ⋮ "View details" menu item, and a "Review difference" button on the month card (shown only when the month's Difference does not match); `AddSalarySheet.kt`'s `SheetField` was extracted to `ui/components/FormField.kt` so it is shared instead of duplicated.
- Features added or modified: transaction view/edit/delete; discrepancy (unexplained-amount) categorisation with before/after and a choice of which payout it applies to.
- Files affected: data/SalaryEntry.kt, data/SalaryRepository.kt, ui/SalaryViewModel.kt, ui/screens/DashboardScreen.kt, ui/screens/AddSalarySheet.kt, ui/screens/TransactionDetailScreen.kt (new), ui/screens/DiscrepancySheet.kt (new), ui/components/FormField.kt (new), app/src/test/java/com/salarytracker/data/ReconciliationTest.kt (2 new cases for signed discrepancy items), app/build.gradle.kts (0.13.0 / versionCode 20), README.md.
- Architecture and technical decisions: a discrepancy-resolver item is just another `BreakupItem` appended to the target payout's `deductions` list, so `Reconciliation.summarize` needed NO changes - `categorised`/`unexplained` already handle it, including negative amounts (Overtime/Bonus), which the existing maths already supported since `BreakupItem.monthly` was never restricted to positive numbers; editing an entry replaces it in place by `id` and never touches the salary breakup or any other entry, satisfying the owner's "never silently classify" and "never touch the master breakup" rules; delete requires an explicit confirm dialog; when a month has 2+ payouts the user, not the app, picks which one an adjustment lands on.
- Tests performed and their results: two new `ReconciliationTest` cases (negative item for an overpayment, positive item for a shortfall) added; NOT executed by the author (no toolchain in this session). The repository/viewmodel edit-delete-adjust path needs an Android `Context` and has no instrumentation test in this project, so it was checked by hand only. CI result pending; nothing was run on a device.
- Known issues / remaining tasks: see the sections above.

### v0.12.0 (improvement spec, group 1: calculation core + reconciliation)
The owner supplied a spec document ("Salary Tracker - UI/UX & Feature Improvements") and approved two new dependencies: JUnit (unit tests) and `androidx.biometric` (app lock, group 6/now 7, not added yet). Work is split into groups (see Improvement roadmap); this version is group 1. Cloud sync from the earlier mockup plan is dropped (the spec forbids sending salary data off the device).
- Changes made: new `data/Reconciliation.kt` (`MonthSummary`, `Reconciliation`); `DashboardScreen.kt` Home rebuilt around it (hero total relabelled as received in bank, `MonthCard` with month selector, gross / itemized deductions / received tiles, reconciliation rows, empty state); `SalaryRepository.addEntry` now uses the same duplicate rules as `addManual` (UTR/text key, or same sender + timestamp + amount); `SalaryViewModel.entries` is the repository StateFlow, `total` and `senders` use `SharingStarted.Eagerly` with real start values; unit tests added; CI runs `gradle testDebugUnitTest` before building; `junit:junit:4.13.2` added as `testImplementation`.
- Features added or modified: month selector, gross vs deductions vs received, expected-vs-received difference with itemized/unexplained split, empty state, clearer total label, duplicate prevention on all entry paths.
- Files affected: data/Reconciliation.kt (new), data/SalaryRepository.kt, ui/SalaryViewModel.kt, ui/screens/DashboardScreen.kt, app/src/test/java/com/salarytracker/data/ReconciliationTest.kt (new), app/src/test/java/com/salarytracker/data/SalaryParserTest.kt (new), app/build.gradle.kts (0.12.0 / versionCode 19), .github/workflows/release.yml, README.md.
- Architecture and technical decisions: calculations live in one pure object so they can be tested without Android; the month a payout belongs to = its credit date in the device time zone; "deductions" in the UI means itemized ones only (typed in Settings or on the payout); the gap between expected and received that nobody itemized is called "Unexplained" and is never added to deductions (spec section 3); the all-time hero total is the sum of bank credits and is labelled so; the update checker, SMS parsing and storage formats are unchanged (existing data loads as before).
- Tests performed and their results: unit tests written (10 reconciliation + 7 parser). NOT executed by the author (no toolchain, no Gradle available in the authoring session); expected outcomes were checked by hand against the code. CI result pending. Not tested on a device.
- Known issues / remaining tasks: see the sections above.

### v0.11.0 (update checker + About, from the owner's master instructions)
User request: "Add check for update inside app, and add important stuff by checking your instructions". The owner's instructions (sections 18-20) require a Settings screen with About, an in-app update checker and a release workflow whose releases the checker can read.
- Changes made: new `data/UpdateRepository.kt`; Settings got an **App update** card and an **About** card; Home Settings pill shows a dot when an update is available and runs one quiet check per launch; manifest got `INTERNET`, `REQUEST_INSTALL_PACKAGES` and a FileProvider; new `res/xml/file_paths.xml`; workflow writes `versionName:` / `versionCode:` + commit message into the release notes, names the release `Release N (vX.Y.Z)`, auto-generated notes off.
- Decisions: the release tag stays a plain counter (1, 2, 3), so version info travels in the release notes. The checker picks the debug APK (fixed key) and ignores the unsigned release APK. Verification = size, optional SHA-256 digest, package name, newer versionCode matching the notes, same signing certificate. User must tap Install (never silent). No new libraries.
- Files affected: data/UpdateRepository.kt, res/xml/file_paths.xml, AndroidManifest.xml, .github/workflows/release.yml, ui/screens/SettingsScreen.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.11.0 / versionCode 18), README.md. The handover block was also corrected to the owner's exact wording.
- Tests: none (no toolchain). Update flow never run on a device.

### v0.10.3 (import still empty: diagnostics + manual fallback)
After 0.10.2 the import screen still showed nothing; cause unknown. `SmsInboxReader.scanReport()` returns `ScanReport(matches, otherCredits, scanned)`; `SalaryViewModel` fills `candidates`, `otherCredits`, `scanInfo`; `ImportScreen` shows how many messages were read and, when nothing matched, a list of other credit messages to import by hand. Files: data/SmsInboxReader.kt, ui/SalaryViewModel.kt, ui/screens/ImportScreen.kt, app/build.gradle.kts (0.10.3 / versionCode 17), README.md.

### v0.10.2 (import by sender fix)
The two saved salaries are not why the scan was empty. Likely cause: `ORDER BY date DESC LIMIT 3000` as sort order (rejected by Android 11+) with every exception swallowed. Fixed (no LIMIT; scan throws; error shown). `SalaryViewModel.senders` = typed senders + payer names parsed from saved messages; `manualSenders` = typed only; "Remove sender" only for typed names. Kept tap-to-import. Files: data/SmsInboxReader.kt, ui/SalaryViewModel.kt, ui/screens/ImportScreen.kt, app/build.gradle.kts (0.10.2 / versionCode 16), README.md.

### v0.10.1 (fixes after user tested 0.10.0)
Remove moved into the ⋮ menu; date = date written in the SMS (`SalaryParser.messageTime`, `formatDate` hides the time at midnight, old "Pasted" entries corrected on load); entry cards expand on tap; hero total stable (whole-rupee count-up, `StableAmountText`; ASSUMPTION: "go till lakhs, not after that" = no decimals / stable at lakh-sized totals); import lists already-saved messages under "Already saved (N)". Files: ui/Format.kt, data/SalaryParser.kt, data/SalaryRepository.kt, ui/SalaryViewModel.kt, ui/components/StableAmount.kt, ui/screens/DashboardScreen.kt, ui/screens/ImportScreen.kt, app/build.gradle.kts (0.10.1 / versionCode 15), README.md.

### v0.10.0 (mockup group 1)
Add Salary bottom sheet + floating button, manual entry form with itemized deductions, `SalaryEntry.deductions`, source on cards, "Dec payout" / "Deductions (itemized)" lines (replaced in 0.12.0 by the month card). Custom overlay sheet instead of `ModalBottomSheet`. Files: data/SalaryEntry.kt, data/SalaryRepository.kt, ui/SalaryViewModel.kt, ui/screens/AddSalarySheet.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.10.0 / versionCode 14), README.md.

### v0.9.0
The built-in company salary breakup was removed; the user types earnings/deductions (`Breakup` + `BreakupRepository`, key `breakup`); `SettingsScreen` has Add earning / Add deduction forms, computed totals, read-only Annual tab. Files: data/SalaryBreakup.kt, ui/SalaryViewModel.kt, ui/screens/SettingsScreen.kt, ui/screens/DashboardScreen.kt, app/build.gradle.kts (0.9.0 / versionCode 13), README.md.

### v0.8.0
No preset / auto-detected senders (the user adds names); chip name = typed name; tap chip -> list -> tap amount to import; duplicates avoided (`SalaryParser.dedupKey`). Added `SenderRepository`, `SmsInboxReader.scanForSender()`, `ImportScreen`, `Route.Import(sender)`. Files: SenderRepository.kt, SalaryParser.kt, SmsInboxReader.kt, SalaryRepository.kt, SalaryViewModel.kt, DashboardScreen.kt, ImportScreen.kt, app/build.gradle.kts (0.8.0 / versionCode 12), README.md. Regex checked with a Python equivalent.

### v0.7.1
Bug: "App not installed" when updating. Root cause: CI debug APK signed with a different random key on every run. Fix: fixed non-secret debug keystore `keystore/debug.jks.b64`, decoded by the workflow, `sharedDebug` signing config. Required a one-time uninstall.

### v0.7.0
Import by payer named inside the SMS with auto-detected chips (replaced in 0.8.0). Added `SmsDetails`/`SalaryParser.details()`.

### v0.6.0
Mockup UI (header + Settings pill, hero total, import card, paste card, tabs, entry cards) and a static company salary breakup (made user-entered in 0.9.0). Navigation via `Crossfade` over a private `Route` sealed class + `BackHandler`. `material-icons-extended`, neutral black dark palette, edge-to-edge.

### v0.5.1
Fix from CI log: `PillButton.kt:49 Unresolved reference: padding` (missing import).

### v0.5.0
Releases numbered 1, 2, 3: tag = count of existing releases + 1, name `Release N`.

### v0.4.0
Paste-to-add flow: `ParseResult`, `extractAmount`, lenient `parseManual`; hero total, paste card, `PillButton`.

### v0.3.0
Adaptive launcher icon (`mipmap-anydpi-v26`, `drawable/ic_launcher_foreground.xml`, background `#1A1C16`, monochrome layer).

### v0.2.2
Fixed `android.pm.PackageManager` -> `android.content.pm.PackageManager`; inbox scan in `LaunchedEffect(Unit)`.

### v0.2.1
CI failed at `android-actions/setup-android@v3` (obsolete `tools` package). Removed it; runners ship an Android SDK; `sdk.dir=$ANDROID_HOME` in `local.properties`.

### v0.2.0
Added `.github/workflows/release.yml` (debug + optional signed release, auto GitHub Release). Gradle runs directly (`gradle/actions/setup-gradle`) because the wrapper jar was never committed.

### v0.1.0
Initial scaffold: Gradle project, SMS parsing/receiving, local repository, Compose Bento UI dashboard, release-signing config.
