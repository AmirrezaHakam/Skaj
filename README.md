<div align="center">
  <img src="docs/media/logo.png" width="100" alt="Skaj cup and calendar logo">
  <h1>Skaj</h1>
  <p>A multiplatform shift-scheduling app that turns staff preferences into weekly café schedules on Android, desktop and the web.</p>
  <p>
    <img src="https://img.shields.io/badge/Kotlin-Multiplatform-6946B8?style=flat" alt="Kotlin Multiplatform">
    <img src="https://img.shields.io/badge/Compose-Multiplatform-315C9B?style=flat" alt="Compose Multiplatform">
    <img src="https://img.shields.io/badge/Android-JVM%20Desktop-35422E?style=flat" alt="Android and JVM desktop">
    <img src="https://img.shields.io/badge/Web-JS%20%2B%20Wasm-70513C?style=flat" alt="Web with JavaScript and WebAssembly">
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-35422E?style=flat" alt="MIT License"></a>
  </p>
  <p>
    <a href="#overview">Overview</a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="#features">Features</a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#setup">Setup</a> ·
    <a href="#roadmap">Roadmap</a>
  </p>
</div>

## Overview

- **Staff** choose a weekly shift target, mark rest days and submit their availability in a Persian right-to-left interface.
- **Managers** review requests, generate a draft and see which stations still need coverage before exporting the week.

## Screenshots

<table>
  <tr>
    <th width="34%">Shift Schedule — Desktop Light Mode</th>
    <th width="46%">Staff Management — Desktop Light Mode</th>
    <th width="20%">Mobile View — Dark Mode</th>
  </tr>
  <tr>
    <td align="center" valign="top"><a href="docs/media/screen-schedule.png"><img src="docs/media/screen-schedule.png" width="100%" alt="Manager’s draft schedule with station assignments, shift times and open positions"></a></td>
    <td align="center" valign="top"><a href="docs/media/screen-staff.png"><img src="docs/media/screen-staff.png" width="100%" alt="Staff member’s weekly request with three shift preferences and two rest days"></a></td>
    <td align="center" valign="top"><a href="docs/media/screen-mobile.png"><img src="docs/media/screen-mobile.png" width="100%" alt="Dark mobile schedule with four daily cards and a pinned submit button"></a></td>
  </tr>
</table>

Select a screenshot to open the full-size demo view.

## Features

| Scheduling decision | How Skaj handles it |
| --- | --- |
| Who can cover a station? | Checks roles, one-to-five-star skill ratings and eligibility for tasks such as opening, cashier duty and floor service. |
| When can each person work? | Records morning, mid-shift, night or flexible availability for each day, with space for notes. |
| Who needs time off? | Checks weekly rest days against the shift target and individual leave allowances. |
| How many people are needed? | Adjusts staffing for weekdays, weekends, holidays and days when a second hall opens. |
| Where are the gaps? | Shows unfilled positions in the draft and supports weekly Excel export. |

## Architecture

Kotlin Multiplatform shares scheduling rules and Compose UI across three application modules.

```mermaid
flowchart TD
    S["shared · scheduling rules, state and Compose UI"]
    S --> A["androidApp · Android"]
    S --> D["desktopApp · JVM"]
    S --> W["webApp · JS and Wasm"]
```

### Project structure

```text
Skaj/
├── shared/       Shared Kotlin code and platform integrations
├── androidApp/   Android entry point
├── desktopApp/   Desktop entry point
├── webApp/       Browser entry point and web resources
├── supabase/     Backend functions and database migrations
├── docs/media/   Logos and demo screenshots
└── SPECS/        Change scope and acceptance tests
```

## Setup

### Prerequisites

Install Git, JDK 17 and Android SDK Platform 37.1 (`platforms;android-37.1`). Set `JAVA_HOME` and `ANDROID_HOME` to the corresponding installation directories. The included Gradle wrapper downloads dependencies on the first run.

Run commands from the repository root. In PowerShell, replace `./gradlew` with `.\gradlew.bat`.

### Try the web demo

Clone [Skaj](https://github.com/AmirrezaHakam/skaj), check out the revision containing this README and open the repository root.

```sh
./gradlew -PskajDemo=true :webApp:jsBrowserDevelopmentRun
```

Open the local URL printed by Gradle. Append `?demo=staff` to enter availability or `?demo=manager` to generate a schedule from sample requests. Each workspace uses in-memory fixtures. Reloading resets changes. No credentials or environment file are required.

### Other targets

Run one command at a time. For Android, connect a device or start an emulator, then open Skaj after installation.

```sh
# Android
./gradlew -PskajDemo=true :androidApp:installDebug

# JVM desktop
./gradlew -PskajDemo=true :desktopApp:run

# WebAssembly
./gradlew -PskajDemo=true :webApp:wasmJsBrowserDevelopmentRun
```

### Verification

The [CI workflow](.github/workflows/ci.yml) runs these checks and builds.

```sh
./gradlew :shared:compileKotlinJvm :webApp:compileKotlinWasmJs
./gradlew :shared:jvmTest :androidApp:testDebugUnitTest
./gradlew :androidApp:assembleDebug :desktopApp:assemble :webApp:jsBrowserDistribution
./gradlew :androidApp:lintDebug
```

## Roadmap

Proposed improvements for discussion

- Explain which staffing rule left each open station unfilled.
- Add a side-by-side comparison of two weekly drafts.
- Extend keyboard and screen reader coverage across the scheduling flow.

## Contributing

Start with the [contribution guide](CONTRIBUTING.md) and check the [changelog](CHANGELOG.md) for unreleased work.

## Security

Use fictional data in public reports. Follow the [security policy](SECURITY.md) to report vulnerabilities privately.

## Author

[Amirreza Hakam](https://github.com/AmirrezaHakam) · [MIT License](LICENSE)
