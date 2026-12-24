# Spec 008: Cashier rotation

- **Status:** Active
- **Owner:** Skaj

## Goal

Give fresh eligible workers Cashier assignments ahead of repeat workers.

## In scope

- Count both Cashier shifts together and add 10 points of marginal cost per prior assignment.
- Retain star tier as the tie-breaker at equal Cashier counts and preserve Salon rotation in swaps.

## Files Allowed to Edit

- `SPECS/008-cashier-rotation.md`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/BranchScheduleSolver.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/scheduling/BalancedSchedulingTest.kt`

## Acceptance Tests

- Fresh 3★ and 4★ workers beat a 2★ worker with one or two Cashier assignments.
- Cashier repeats remain possible and Salon repeats cost 25 points.
- Run `:shared:allTests` and `git diff --check`.
