# Salary Tracker

Pure Kotlin + Jetpack Compose Android app. Copy-paste a salary SMS (or import credit SMS by who paid you),
the app finds the amount, saves it, and shows the running total in big text at the top. Soft Bento UI.

**Version:** 0.7.1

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

## APK signing (IMPORTANT - why "App not installed" happened)
Android only updates an installed app if the new APK is signed with the SAME key. Before v0.7.1 the CI debug APK was signed with the runner's auto-generated debug key, and every CI run is a brand-new VM, so every build had a different signature -> update failed with "App not installed".
Now:
- **Debug APK (`app-debug.apk`) - the one to install**: signed with a fixed, NON-secret key committed as `keystore/debug.jks.b64` (base64 of `debug.jks`, PKCS12, alias `androiddebugkey`, password `android`). CI decodes it to `keystore/debug.jks`; `app/build.gradle.kts` uses it for the `debug` build type when the file exists. All CI debug builds from 0.7.1 on update each other.
- **Release APK (`app-release*.apk`)**: signed with the user's private key only if the repo secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` are set; otherwise it is unsigned. It has a DIFFERENT signature from the debug APK, so never switch between debug and release installs without uninstalling first. Release also has R8 minify enabled and has never been run on a device.
- Local Android Studio builds use Android Studio's own debug key (different again) -> uninstall before switching between a Studio install and a CI APK.
- One-time cost: an app installed from a pre-0.7.1 APK has a different signature, so it must be uninstalled once (saved entries are lost; re-add by paste or import).

## Salary breakup data (static, edit in `data/SalaryBreakup.kt`)
Monthly: Basic 6,500; HRA 2,600; Conveyance Allowance 1,300; Special Allowance 600; City Compensatory Allowance 2,000 -> Sub Total 13,000. Deductions: PF Employee 780, ESI Employee 98 -> 878. Net Pay 12,122.
Annual: components x12 (Basic 78,000; HRA 31,200; Conveyance 15,600; Special 7,200; City Comp 24,000; Others 0) -> Regular salary 1,56,000 + Others 14,436 = My Salary 1,70,436.
The 13,000 monthly gross drives the progress bar on Home.

## How SMS parsing works (no AI, no bank-specific templates)
`SalaryParser` is rule-based. Reference SMS the user gave (Canara Bank NEFT credit):
`An amount of INR 11,314.00 has been credited to XXXXX12054 on 01/12/2026 towards NEFT by Sender DKH MOTORS LLP, IFSC FDRL0009001, Sender A/c XXXX7587, FEDERAL BANK, INFORMATION TECH, UTR FBPT263351790804, Total Avail. Bal INR 13669.18- Canara Bank`
1. `extractAmount`: regex finds `Rs`/`Rs.`/`INR`/`₹` + number (commas incl. 1,23,456.00 ok). Amounts within ~20 chars after balance words (`bal`, `avl`, `avail`, `limit`) are skipped -> picks 11,314.00 and ignores the 13669.18 balance. First remaining amount wins.
2. `details(text)` -> `SmsDetails(payer, bank, account)`: payer = text after `by Sender` up to `, IFSC` / `, Sender A/c` (-> `DKH MOTORS LLP`); bank = trailing `- <Name> Bank` (-> `Canara Bank`); account = value after `credited to` (-> `XXXXX12054`). Derived on the fly from `rawMessage` (no stored fields, no data migration). Regexes were checked against the reference SMS with a Python equivalent.
3. `parseManual` (pasted text, lenient): rejects only debit-only messages.
4. `parse` (silent start-up scan, strict): needs salary keyword AND credit keyword AND no debit keyword.
5. `isCreditAlert` (import list): credited/deposited/received/salary words and no debit words (unless a salary word is present).
Limitations: a number with no Rs/INR/₹ marker is not detected; the payer regex only knows the `by Sender <name>, IFSC|Sender A/c` wording (other formats fall under "Other credits" until a pattern is added to `payerPattern`).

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
- Payer detection only understands the `by Sender <name>, IFSC ...` wording seen so far.
- Salary breakup is static (not editable in-app).
- Silent start-up strict scan may re-add an entry the user removed if that SMS contains a salary keyword.
- Progress bar is hatched (original spec); the user's mockup showed a solid bar - switch in `HatchedProgress.kt` if wanted.
- Gradle wrapper jar isn't committed; CI installs Gradle directly.
- Release APK never run on device; R8 minify could break something.
- Release numbering counts existing releases; deleting a release can cause a tag collision.
- The authoring AI has no Android toolchain: code is verified only through the user's CI logs and screenshots. The user's install of 0.7.0 built fine (screenshot showed the app icon) but failed to update with "App not installed" (signature mismatch, fixed in 0.7.1).

## Remaining tasks
- Confirm 0.7.1 installs over itself on the next build (2 consecutive debug APKs must update each other)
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

### v0.7.1
- Bug: user could not update the app: Android showed "App not installed" when installing `app-debug (5).apk` over the existing install (even after the user added signing keys as repo secrets).
- Root cause: signature mismatch. The CI debug APK used the auto-generated `~/.android/debug.keystore` of the GitHub runner; every run is a fresh VM so every build had a different debug signature. The user's secrets only affect the release APK (not the debug one they were installing).
- Fix: generated a fixed non-secret debug keystore (PKCS12, alias `androiddebugkey`, storepass/keypass `android`), committed its base64 as `keystore/debug.jks.b64`; workflow step "Decode shared debug keystore" writes `keystore/debug.jks`; `app/build.gradle.kts` adds signing config `sharedDebug` and applies it to the `debug` build type when `keystore/debug.jks` exists. `.gitignore` already ignores `keystore/*.jks` (the b64 file is not ignored).
- User must uninstall the old app ONCE (different signature) and install the new `app-debug.apk`; entries are lost (local storage), re-add via paste/import. After that, updates work.
- Files affected: `keystore/debug.jks.b64` (new), `.github/workflows/release.yml`, `app/build.gradle.kts` (0.7.1 / versionCode 11), `README.md`.
- Tests: keystore generated and base64-encoded in the authoring sandbox with `keytool`; not built or installed there (no Android toolchain).

### v0.7.0
- User correction of v0.6.0: "Import messages by sender" must work by the PAYER named inside the SMS (example: `... by Sender DKH MOTORS LLP, IFSC ...`, bank = Canara Bank, credited account XXXXX12054), not by SMS sender ID.
- Removed `Sender` enum / `scanBySender`. Added `SmsDetails` + `SalaryParser.details()`, `SmsInboxReader.scanCredits()`, `SalaryViewModel.credits/payers/loadCredits()`; Home chips per payer + "Other credits"; `Route.Import(payer: String?)`; `ImportScreen(viewModel, payer, onBack)`.
- Tests: payer/bank/account/amount extraction checked with a Python regex equivalent against the reference SMS.

### v0.6.0
- Mockup UI (header + Settings pill, hero total, import card, paste card, Latest/All history pills, entry cards with briefcase/Remove/⋮) and company salary breakup in a Settings screen (`SalaryBreakup.kt`, static). Progress = latest credit / monthly gross 13,000 (reproduces the mockup's 87%). Navigation via `Crossfade` over a private `Route` sealed class + `BackHandler`. Added `material-icons-extended`, neutral black dark palette with `outline` card border, edge-to-edge + `DeviceDefault.NoActionBar`.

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
