# Spec 006: Balanced automatic scheduling

- **Status:** Approved
- **Owner:** Skaj
- **Date:** 2026-12-24

## Goal

Balance Morning and Night coverage while preserving qualification, strength and continuity rules.

## In-Scope / Non-Goals

### In scope

- Fill supervisors, bakers, cashiers and salon before balanced anchors and general coverage. Fill Mid last and improve without reducing block strength.
- Prefer specific requests where possible. Rank Mid by increasing stars, moving three stars first for Morning shortages or no four stars. Explain the rule in manager review.
- Share the peak fallback threshold with Excel. Spread Night, peak and long runs, discourage adjacent phase switches and excessive one-star Mid work.

### Non-Goals

- No changes to locks, eligibility, leadership modes, weekly limits, persistence or dependencies.

## Files Allowed to Edit

- `SPECS/006-balanced-scheduling.md`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchScheduleSolver.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchSchedulingModels.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/ScheduleWorkbook.kt`
- `shared/src/commonMain/kotlin/org/example/project/pilot/AdminPanel.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/SchedulePublishDialog.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BranchScheduleSolverTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BalancedSchedulingTest.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/ScheduleExportTest.kt`
- `shared/src/jvmTest/kotlin/org/example/project/domain/scheduling/WorkbookTest.kt`

## Acceptance Tests

### Happy path

- Verify cashier and salon precedence, balanced deficits, flexible swaps, Mid order and weekly one-star balance in deterministic solver tests.
- Verify exact fairness costs, both Mid note triggers, and peak fallback at three three-stars in the solver and exported formula.

### Edge case / invalid input

- Reject two three-stars as peak fallback. Preserve invalid lock rejection and hard constraints during improvements.

### Offline / error state

- Preserve deterministic demo schedules and explicit failure when continuity is unavailable. Run `:shared:allTests` and `git diff --check`.
