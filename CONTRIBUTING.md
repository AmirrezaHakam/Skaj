# Contributing to Skaj

Thank you for your interest in contributing to **Skaj**.

## Prerequisites

- JDK 17
- Android SDK platform `android-37.1` (for Android builds and lint)

## Workflow

1. Fork the repository and create a branch from `main` (for example, `feat/your-feature` or `fix/your-bug`).
2. Keep changes focused and scoped to a single issue or specification (see `SPECS/` for feature spec templates).
3. Do not commit local secrets, `.env` files, or generated `.xlsx` exports.
4. Ensure all relevant checks pass before opening a pull request.

## Verification Commands

Run from the repository root (use `.\gradlew.bat` on Windows PowerShell):

```bash
# Kotlin typecheck
./gradlew :shared:compileKotlinJvm :webApp:compileKotlinWasmJs

# Unit tests
./gradlew :shared:jvmTest :androidApp:testDebugUnitTest

# Android lint
./gradlew :androidApp:lintDebug

# Build all targets
./gradlew :androidApp:assembleDebug :desktopApp:assemble :webApp:jsBrowserDistribution
```

## Pull Requests

- Fill out the pull request template completely, including verification steps and screenshots for UI changes.
- Keep diffs clean with LF line endings and no unrelated formatting changes.
