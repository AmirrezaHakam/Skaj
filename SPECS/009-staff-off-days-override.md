# Spec 009: Per-employee weekly off-day quotas

## Goal

Managers can set or reset a recurring weekly off-day quota in the employee editor. Staff availability and automated scheduling use the same effective quota.

## In scope and non-goals

- Use the existing RTL chip controls in the create and edit forms.
- Store a nullable profile override and retain custom week rules when it is unset. Live scheduling treats the old generated 4→2, 5→1, 6→1 map as the canonical 4→2, 5→2, 6→1 default. Stored historical policy snapshots stay intact.
- Bound the override at the profile target and cap it again if staff choose a higher target for an individual week.
- Flag already-submitted requests that exceed the new override before scheduling. Preserve submitted choices.
- Existing permissions, archived schedules, deployment, and unrelated policy settings are outside this change.

## Files Allowed to Edit

- `SPECS/009-staff-off-days-override.md`
- `shared/src/commonMain/kotlin/org/example/project/pilot/AdminPanel.kt`
- `shared/src/commonMain/kotlin/org/example/project/pilot/PilotData.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/StaffPolicyConfig.kt`
- `shared/src/jvmTest/kotlin/org/example/project/pilot/PilotTest.kt`
- `supabase/functions/admin-create-staff/index.ts`
- `supabase/migrations/005_staff_off_days_override.sql`

## Acceptance Tests

- [x] An unset override uses 2, 2, and 1 off days for targets 4, 5, and 6 under the default policy.
- [x] A valid explicit override affects availability and solver input. Resetting it restores the week policy.
- [x] Negative and impossible profile overrides are rejected. A higher weekly target caps the effective quota.
- [x] A failed profile write surfaces an error and leaves the form open. An existing request over the new quota is surfaced before solving.

## Verification

- Shared tests cover policy defaults, invalid values, solver input, and retry after a failed write. Android debug build and diff checks pass.
- The migration applied twice to an isolated local PostgreSQL instance. SQL checks covered defaults, zero, capping, preserving bonus edits, and the staff RPCs for creation, retry, rejection, and reset.
- Form error handling was reviewed in code. The live Supabase project and interactive manager UI were outside verification.
