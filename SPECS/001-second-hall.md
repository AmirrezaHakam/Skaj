# Spec 001 — Select second hall days

- **Status:** Implemented, Android lint dependency unavailable
- **Owner:** Skaj
- **Date:** 2026-12-19

## Goal

Let managers select extra Salon coverage without changing other stations or holidays.

## In-Scope / Non-Goals

### In scope

- Compact Persian day chips, live capacity and explicit or inherited second hall settings.
- Keep valid locks and warn when the second Salon slot disappears.

### Non-Goals

- Changes to leadership participation, the dashboard holiday controls, fixtures or exports.

## Files Allowed to Edit

- `SPECS/001-second-hall.md`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchSchedulingModels.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchScheduleSolver.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/ManagerScheduleViewModel.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/AutoScheduleSetupScreen.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BranchScheduleSolverTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/ui/manager/ManagerScheduleViewModelTest.kt`

## Acceptance Tests

### Happy path

- [x] Selected days each add one slot, keeping holiday flags and leadership selections.

### Edge case / invalid input

- [x] An empty set removes every second hall including Friday. Null preserves existing settings.

### Offline / error state

- [x] Local preview and cancellation leave locks intact. Generation reports removed locks.
