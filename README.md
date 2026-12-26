# Skaj

[![Kotlin](https://img.shields.io/badge/Kotlin-2.5.0-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Compose Multiplatform](https://img.shields.io/badge/Compose%20Multiplatform-1.13.0-4285F4?logo=jetpackcompose&logoColor=white)](https://www.jetbrains.com/compose-multiplatform/)
[![Platforms](https://img.shields.io/badge/Platforms-Android%20%7C%20Desktop%20%7C%20Web-brightgreen)](#tech-stack--architecture)

A Kotlin Multiplatform and Compose Multiplatform staff shift-scheduling application targeting Android, Desktop (JVM), and Web (Wasm & JS), featuring Persian RTL UI, automated roster optimization, Supabase-backed authentication, and RTL XLSX export.

## Key Features

- **Cross-Platform Shared UI & Logic:** Single Compose Multiplatform codebase in `shared/` targeting Android (`androidApp/`), Desktop JVM (`desktopApp/`), and Web Wasm/JS (`webApp/`).
- **Automated Shift Solver:** Optimizes weekly schedules with balanced daily coverage, station and mid-shift star-tier priorities, cashier rotation, fairness weights, cross-week continuity, and per-employee weekly off-days overrides.
- **Staff Availability & Manager Roster Panel:** Role-based staff submission and manager roster editing with local persistence across Android, JVM, JS, and Wasm targets.
- **Supabase Integration:** Authentication, database schema, Row-Level Security (RLS) policies, and edge functions under `supabase/`.
- **RTL XLSX Export:** Generates editable 3-sheet RTL Excel workbooks for weekly schedules.
- **Persian RTL Design System:** Bundled Vazirmatn typography with light and dark themes.

## Tech Stack & Architecture

- **Language:** Kotlin (`2.5.0`)
- **UI Framework:** Compose Multiplatform (`1.13.0`), Material 3 (`1.13.0`)
- **Serialization & Async:** `kotlinx-serialization-json`, `kotlinx-coroutines`
- **Backend / Auth:** Supabase (PostgreSQL migrations, RLS, Edge Functions)
- **Targets:**
  - `androidApp/` — Android application (`minSdk 24`, `targetSdk 37`)
  - `desktopApp/` — JVM Desktop application
  - `webApp/` — Browser targets (Kotlin/Wasm and Kotlin/JS)
  - `shared/` — Shared Compose UI, solver engine, models, and platform abstractions (`commonMain`, `androidMain`, `jvmMain`, `webMain`, `wasmJsMain`, `jsMain`)

## Prerequisites

- **JDK 17** (Temurin recommended)
- **Android SDK** with platform `android-37.1` (for Android builds and lint)
- **Gradle Wrapper** (included via `./gradlew` / `.\gradlew.bat`)

## Installation & Quick Start

Clone the repository:

```bash
git clone https://github.com/AmirrezaHakam/Skaj.git
cd Skaj
```

> On Windows PowerShell, use `.\gradlew.bat` in place of `./gradlew`.

### Run the Apps

- **Android (debug build):**
  ```bash
  ./gradlew :androidApp:assembleDebug
  ```
- **Desktop (JVM):**
  ```bash
  ./gradlew :desktopApp:run
  # or with hot reload:
  ./gradlew :desktopApp:hotRun --auto
  ```
- **Web (Kotlin/Wasm — modern browsers):**
  ```bash
  ./gradlew :webApp:wasmJsBrowserDevelopmentRun
  ```
- **Web (Kotlin/JS — broader browser support):**
  ```bash
  ./gradlew :webApp:jsBrowserDevelopmentRun
  ```

### Run Verification & Tests

- **Typecheck (JVM & Wasm):**
  ```bash
  ./gradlew :shared:compileKotlinJvm :webApp:compileKotlinWasmJs
  ```
- **Unit Tests:**
  ```bash
  ./gradlew :shared:jvmTest :androidApp:testDebugUnitTest
  ```
- **Platform-Specific Tests:**
  ```bash
  ./gradlew :shared:testAndroidHostTest
  ./gradlew :shared:wasmJsTest
  ./gradlew :shared:jsTest
  ```
- **Android Lint:**
  ```bash
  ./gradlew :androidApp:lintDebug
  ```
- **Full Build (Android, Desktop, Web):**
  ```bash
  ./gradlew :androidApp:assembleDebug :desktopApp:assemble :webApp:jsBrowserDistribution
  ```

## Project Structure

```text
.
├── androidApp/          # Android application entry point
├── desktopApp/          # JVM Desktop application entry point
├── webApp/              # Kotlin/Wasm & Kotlin/JS web entry point
├── shared/              # Shared Compose Multiplatform UI, solver & tests
├── supabase/            # SQL migrations, RLS policies & edge functions
├── docs/                # Project documentation
├── SPECS/               # Feature specifications
├── scripts/             # Utility scripts
├── gradle/              # Version catalog (libs.versions.toml) & wrapper
├── build.gradle.kts     # Root Gradle build configuration
└── settings.gradle.kts  # Multi-module Gradle settings
```

## Contributing & Security

- Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
- To report a security vulnerability, see [SECURITY.md](SECURITY.md).
- Release history and milestones are tracked in [CHANGELOG.md](CHANGELOG.md).

## License

No license file is currently present in this repository. All rights reserved by the repository owner unless otherwise specified.
