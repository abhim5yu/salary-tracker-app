# Total Salary

A private salary tracker for Android. Record salary payments, understand your monthly deductions, and compare what you expected to receive with what reached your bank account.

Built with **Kotlin** and **Jetpack Compose**.

[Download the latest APK](https://github.com/abhim5yu/salary-tracker-app/releases/latest) · [View source code](https://github.com/abhim5yu/salary-tracker-app)

## Features

- **Salary tracking** — Add payments from SMS, your clipboard, or manual entry.
- **Monthly overview** — See your gross salary, deductions, expected pay, and amount received.
- **Salary breakdown** — Save your earnings and deductions to calculate expected net pay.
- **Attendance and leave** — Track paid leave, half days, holidays, and unpaid leave.
- **Payment history** — Browse, search, edit, and remove salary records.
- **Yearly reports** — Review financial-year totals and monthly payment trends.
- **Payment reconciliation** — Identify differences between expected pay and bank credits, then review and categorise them.
- **Duplicate protection** — Avoid adding the same salary payment more than once.
- **In-app updates** — Check for new releases and install updates from the app.

## Privacy

Your salary information is stored locally on your device. The app does not upload your salary records to a server or use cloud sync.

The app connects to GitHub only to check for updates and download releases. SMS access is used for the optional salary-message import feature.

## Download

1. Open the [latest release](https://github.com/abhim5yu/salary-tracker-app/releases/latest).
2. Download the APK.
3. Open the downloaded file and follow Android's installation prompts.

Only install APKs from releases published in this repository.

## Permissions

Some features require additional Android permissions:

| Permission | Purpose |
|---|---|
| SMS access | Find salary credit messages when you choose to import by sender |
| Internet | Check GitHub for app updates |
| Install unknown apps | Allow you to install an update downloaded by the app |

SMS import is optional. You can add salary payments manually without using it.

## Built with

- Kotlin
- Jetpack Compose
- Material 3
- Android Gradle Plugin
- JUnit

## Development

Open the project in Android Studio and allow Gradle to sync.

Run the unit tests:

```bash
gradle testDebugUnitTest
```

Build a debug APK:

```bash
gradle assembleDebug
```

The GitHub Actions workflow runs the unit tests and builds the app for releases.

## Project

- **Application ID:** `com.salarytracker`
- **Minimum Android version:** Android 8.0 (API 26)
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **License:** Not specified
