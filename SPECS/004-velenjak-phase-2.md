# Spec 004 — Velenjak pilot data and Supabase foundation

- **Status:** Implemented locally
- **Owner:** Skaj pilot lead
- **Date:** 2026-12-23

## Goal

Preserve the confirmed roster and source artifacts privately, remove those identities from the demo, and lay the Supabase foundation described in the Velenjak pilot spec.

## Scope

Use uppercase confirmed personnel codes and their lowercase form as the complete synthetic Auth address prefix. Require active branch membership, a cleared password gate and same-branch ownership or administrative authority on each protected operation. Keep application client integration, claim redemption, password change and publication continuity out of this phase. Apply migrations and provision real accounts only in an explicitly authorized Supabase environment. The smoke test uses synthetic accounts and a disposable open draft week.

## Files Allowed to Edit

- `.gitignore` and this spec
- `supabase/seed_velenjak.local.json`, `supabase/credentials.local.txt` and `supabase/credentials-lock.local.json` (ignored)
- `scripts/seed_velenjak_auth.py` and `scripts/smoke_test_rls.py`
- `supabase/migrations/001_skaj_pilot_schema.sql` and `supabase/migrations/002_skaj_pilot_rls.sql`
- `supabase/functions/admin-create-staff/index.ts`
- `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/DemoBranchFixture.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/Auth.kt`
- `shared/src/commonTest/kotlin/org/example/project/domain/PersianDigitsTest.kt`
- `shared/src/jvmTest/kotlin/org/example/project/ui/auth/AuthFlowTest.kt`
- Remove the four binary artifacts listed in the pilot spec after verifying private copies.
- Store the encrypted archive of the six originals and its manifest outside the checkout.

## Acceptance Tests

- [x] Verify all 16 private profiles and two byte-for-byte restores of the encrypted originals. The Windows user-scoped backup under `%LOCALAPPDATA%/Skaj/Private backups` contains the original six inputs, the seed and a SHA-256 manifest. The seed retains the 14 original request strings.
- [x] Verify clean tracked-source privacy scan, ignore rules and removal of the bundled workbook from the Web distribution.
- [x] Apply both migrations to an isolated PostgreSQL instance and exercise repeat roster restore, key constraints, anonymous and gated access, self-only availability, assignment permissions and publication snapshots with local fixtures.
- [x] Check Auth link rollback in PostgreSQL, handler validation and replay with simulated upstream responses, and provisioning recovery after an ambiguous Auth response with synthetic accounts.
- [x] Run `./gradlew :shared:allTests :webApp:jsBrowserDistribution --console=plain` and `git diff --check`. The build exited successfully with the JDK 17 launcher and the repository-configured JDK 21 Gradle daemon.
- [x] Run the repository lint, typecheck, unit-test and build commands. The combined run exited successfully. The Android app's standalone unit-test task reported `NO-SOURCE`.

Deploy with public signups disabled. Bootstrap the manager with trusted provisioning and retain the password gate until a trusted password-change flow is available. If Edge Functions use an internal Supabase origin, set `SKAJ_AUTH_ISSUER` to the verified issuer URL for that project.

The HTTP smoke test requires a Supabase project with the migrations applied and synthetic test accounts. No Supabase credentials were supplied to the execution environment. Live provisioning, hosted artifact cleanup and the historical schedule import were outside the local verification.
