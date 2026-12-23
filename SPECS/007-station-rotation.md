# Spec 007: Cashier and Salon rotation

- **Status:** Active
- **Owner:** Skaj
- **Date:** 2026-12-24

## Goal

Reserve experienced staff for bar coverage and spread weekly station work.

## In-Scope / Non-Goals

### In scope

- Rank Cashier and Salon candidates by 2, 3, 4 then 5 stars. Count both cashier shifts together.
- Charge 10 points per extra cashier and 25 per extra Salon during selection and improvement.

- Preserve shortage coverage by discounting Night placements that block a requested opening by 10 points.

### Non-Goals

- No changes to eligibility, locks, quotas, UI or persistence.

## Files Allowed to Edit

- `SPECS/007-station-rotation.md`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchScheduleSolver.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BalancedSchedulingTest.kt`

## Acceptance Tests

### Happy path

- Prefer lower eligible ratings and rotate both stations across workers.

### Edge case / invalid input

- Prefer repeating Cashier over Salon when forced. Preserve locks and permit repeats under shortages.

### Offline / error state

- Verify deterministic local schedules with `:shared:allTests` and check whitespace with `git diff --check`.
