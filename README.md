<p align="center">
  <img src="docs/icon.svg" width="168" height="168" alt="PaisaFlow app icon">
</p>

<h1 align="center">PaisaFlow</h1>

<h3 align="center">Your money. Your records. Your phone.</h3>

<p align="center">
An offline-first Android personal finance app built with <b>Kotlin</b> and <b>Material 3 Expressive</b>.<br>
Track what you earn and spend, see where it goes, and keep every record on your device.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Release-v1.2.0-007ec6" alt="Release v1.2.0">
  <img src="https://img.shields.io/badge/Android-8.0%2B-3ddc84?logo=android&logoColor=white" alt="Android 8.0 and later">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  <img src="https://img.shields.io/badge/Offline-first-00695a" alt="Offline first">
</p>

<p align="center">
  <a href="https://muhammedahmed18.github.io/PaisaFlow/">Website</a> ·
  <a href="https://github.com/Muhammedahmed18/PaisaFlow/releases/latest">Download latest APK</a> ·
  <a href="#features">Explore features</a> ·
  <a href="#screenshots">View screenshots</a> ·
  <a href="https://github.com/Muhammedahmed18/PaisaFlow/issues">Report an issue</a>
</p>

## Screenshots

| Home | History | Insights |
| :---: | :---: | :---: |
| <img src="docs/screenshots/home-light.png" width="250" alt="Home screen with available money, savings, this month's income and expenses, and recent entries"> | <img src="docs/screenshots/history.png" width="250" alt="History screen with search, filters and entries grouped by day"> | <img src="docs/screenshots/insights.png" width="250" alt="Insights screen comparing income with expenses and showing spending by category"> |

| Add a transaction | Categories | Dark theme |
| :---: | :---: | :---: |
| <img src="docs/screenshots/add-transaction.png" width="250" alt="Add transaction sheet with amount, account, category, date and note"> | <img src="docs/screenshots/categories.png" width="250" alt="Expense categories with this month's spending in each"> | <img src="docs/screenshots/home-dark.png" width="250" alt="Home screen in the dark theme"> |

<sub>Rendered from the app's own screens in a simulator (Robolectric), not captured on a phone, so the system status bar is missing. All names and amounts are made-up sample data.</sub>

## Features

- **Income and expenses** with a category, account, date, optional time and note.
- **Multiple accounts** such as cash, bank or savings, with opening balances and transfers between them. An account can be left out of the balance and totals.
- **History** with search and filters by type, account, category and date.
- **Insights** that compare income with expenses and break down spending by category for this month, last month or chosen dates.
- **Categories** you can add, edit, reorder and archive.
- **CSV export and import**, with a preview and duplicate detection before anything is saved. Reads CSV files from other apps and banks too: you confirm which column is which.
- **Appearance:** light, dark and system themes, pure black, and wallpaper colours on Android 12 and later.
- **Currencies:** PKR by default, or USD, EUR, GBP, AED and SAR. One currency applies to the whole app and amounts are not converted.

Monthly budgets, recurring transactions and full backup and restore are not in the app yet. See the [roadmap](ROADMAP.md).

## Privacy

- No account, ads or analytics, and the app does not ask for internet permission.
- Data stays on the device. Android cloud backup and device transfer are turned off for the app.
- Uninstalling the app deletes its data. Export a CSV first if you want to keep your entries. The CSV file is not encrypted.

## Tech stack

| Area | Used |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 1.5.0, Navigation 3 |
| Architecture | MVVM with repositories |
| Storage | Room 3 (SQLite), DataStore for settings |
| Android versions | 8.0 (API 26) and later |

Money is stored as whole minor units (paisa) in integers, never as floating point.

## Getting started

### Requirements

- A recent Android Studio that supports Android Gradle Plugin 9.5
- Android SDK Platform 37.1
- An Android phone or emulator running Android 8.0 or later

### Build and run

1. Clone the repository:

   ```bash
   git clone https://github.com/Muhammedahmed18/PaisaFlow.git
   ```

2. Open the folder in Android Studio and let Gradle sync.
3. Choose a device and press **Run**.

### Tests and lint

```powershell
.\gradlew testDebugUnitTest lintDebug
```

On macOS or Linux use `./gradlew`.

## Project structure

```text
app/src/main/java/com/paisaflow/app/
├── data/     Database, repositories, settings and CSV files
├── domain/   Money, balances, date ranges and CSV rules
└── ui/       Compose screens, view models and theme
```

## Releases

Pushing a version tag such as `v1.1.0` runs the tests, builds a signed APK and publishes it under [Releases](https://github.com/Muhammedahmed18/PaisaFlow/releases). See [docs/RELEASING.md](docs/RELEASING.md) for the one-time signing setup.

## Project documents

- [Product specification](PROJECT_SPEC.md)
- [Technical decisions](TECHNICAL_DECISIONS.md)
- [UI and UX guidelines](UI_UX_GUIDELINES.md)
- [Roadmap](ROADMAP.md)
