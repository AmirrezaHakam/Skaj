# Spec 002 — Compact auto-schedule setup

- **Status:** Implemented, Android lint dependency unavailable
- **Owner:** Skaj
- **Date:** 2026-12-19

## Goal

Give each manager a compact mode menu and start each setup with Second Hall off.

## In-Scope / Non-Goals

### In scope

- One leadership card, manual-only slot pickers and local setup defaults.

### Non-Goals

- Changing scheduling rules, holiday flags, storage or the default solver API.

## Files Allowed to Edit

- `SPECS/002-compact-auto-setup.md`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/AutoScheduleSetupScreen.kt`
- `shared/src/commonTest/kotlin/org/example/project/ui/manager/ManagerScheduleViewModelTest.kt`

## Acceptance Tests

### Happy path

- [x] Opening setup defaults to Exclude and previews 96 slots. Each selected day adds one.

### Edge case / invalid input

- [x] Previously included leadership and second hall days do not carry into a fresh setup. Manual choices exclude restricted stations.

### Offline / error state

- [x] Cancelling the local preview preserves the original schedule, holidays and locks.
