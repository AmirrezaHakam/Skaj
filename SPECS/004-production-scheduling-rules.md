# Spec 004: Production scheduling rules

- **Status:** Complete
- **Owner:** Codex
- **Date:** 2026-12-25

## Goal

Apply the revised scheduling and weekly leave rules to production on main.

## In-Scope / Non-Goals

- Give four-shift staff three rest days and one ordinary shift preference day. Default the other days to open and require an explanation for exceptions.
- Make Middle optional when submitting. Balance one-star Morning, Middle and Night assignments within hard constraints and coverage.
- Persist weekly leave in personnel profiles and exclude affected staff from request readiness and solver assignments.
- Review-specific app files, web branding and live roster changes are out of scope.

## Files Allowed to Edit

- `SPECS/004-production-scheduling-rules.md`
- `shared/src/commonMain/kotlin/org/example/project/domain/ScheduleDraft.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/StaffPolicyConfig.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchScheduleSolver.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/DemoBranchFixture.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchSchedulingModels.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/SchedulingRules.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/RequestExporter.kt`
- `shared/src/commonMain/kotlin/org/example/project/RosterStorage.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/components/SchedulePrimitives.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/RequestsOverview.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/ManagerDashboardScreen.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/StaffOverview.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/StaffProfileEditor.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/ManagerScheduleViewModel.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/staff/StaffScheduleScreen.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/staff/StaffProfileScreen.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/staff/StaffSummary.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/staff/ScheduleConfirmationScreen.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/ScheduleDraftTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/StaffPolicyConfigTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BranchSchedulingModelsTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BranchScheduleSolverTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/ui/staff/StaffScheduleViewModelTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/ui/manager/RosterPersistenceTest.kt`

## Acceptance Tests

### Happy path

- [x] Four-shift staff can take three rest days and submit without Middle.
- [x] Flexible one-star staff have a shift-count spread of at most one.
- [x] A supervisor on leave does not count as pending and receives no assignments.

### Edge case / invalid input

- [x] Reject a fourth rest day, a second ordinary preference and blank special-condition explanations.
- [x] Preserve solver locks and constraints for active staff and ignore stale locks for staff on leave.

### Offline / error state

- [x] Leave survives local roster reload, defaults to absent in old roster data and applies only to its selected week.
- [x] Run shared tests and Git whitespace checks.

## Verification

- Shared tests passed on JVM (114), Android host (108), JavaScript (109) and Wasm (109).
- Git whitespace check passed. The tracked file list contains no Velenjak roster seed or migration SQL.
- Android lint, JVM and Wasm typechecks, and the Android, desktop and web builds passed. The Android app unit-test task reported no sources.
