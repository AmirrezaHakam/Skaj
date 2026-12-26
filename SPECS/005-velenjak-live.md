# Spec 005 — Live Velenjak sign-in and weekly scheduling

- **Status:** Approved Phase 3
- **Owner:** Skaj pilot lead
- **Date:** 2026-12-23

## Goal

Use verified Supabase identities to collect availability, manage staff and review and publish branch schedules on Android and Web. Preserve the separate offline demo build.

## In-Scope / Non-Goals

Use the P2 tables and revision-checked RPCs. Add trusted first-login completion, a safe current-profile projection, current policy and server time, browser preflight and atomic draft replacement. Personnel code and role are set on creation. Existing profile edits follow the P2 patch allowlist. Exclude claim delivery, Phase 4 continuity, exports and deployment.

## Files Allowed to Edit

- This spec, shared/build.gradle.kts and androidApp/src/main/AndroidManifest.xml
- Under shared/src/commonMain/kotlin/org/example/project, App.kt, pilot/*.kt, ui/staff/StaffScheduleViewModel.kt and ui/staff/StaffScheduleScreen.kt
- Under shared/src/{androidMain,jvmMain,webMain,jsMain,wasmJsMain,jvmAndAndroidMain}/kotlin/org/example/project, pilot/*.kt and androidMain's Platform.android.kt
- shared/src/{commonTest,jvmTest}/kotlin/org/example/project/pilot/*.kt
- supabase/migrations/003_skaj_live.sql and supabase/functions/{first-password,admin-create-staff}/index.ts
- Public constants generated under shared/build only

## Acceptance Tests

- Verify VLN plus Persian or Arabic digits maps to a single lowercase email prefix. Preserve password bytes. Reject malformed input. Verify the gate blocks navigation until a trusted change and fresh login.
- Verify JSON matches P2 field names, nullable seats, Unix milliseconds, revisions and preserved dormant choices. Only acknowledge server-confirmed saves. Retain the draft and retry ID after transport failure.
- Exercise configured and demo builds, role-based reads, no-week and locked views, refresh, submit, roster creation and edits. Run shared allTests, Web distribution, repository checks and git diff --check.

## Configuration and verification

The shared Gradle task reads only the HTTPS project origin from `SUPABASE_URL` and the publishable key from `SUPABASE_ANON_KEY`. Supply both in the build environment. Set `-PskajDemo=true` or omit both to build the isolated demo. Browser and desktop sessions live in memory. Android stores encrypted session data in the app's no-backup directory using Android Keystore.

Apply migration 003 after 001 and 002 and deploy both Edge Functions for a configured pilot. The first-password endpoint verifies the temporary credential, forwards the password change to Auth, revokes sessions, then clears the profile gate through a privileged RPC. A failed completion keeps the gate closed and may require administrator recovery. The manager panel uses the P2 temporary-password delivery contract.

Local verification includes the PostgreSQL migration chain, identity and policy projections, stale draft rejection, atomic replacement and publication, and a simulated password-change failure and retry. Real-device sign-in and the two-device submission and publication cycle require deployment.
