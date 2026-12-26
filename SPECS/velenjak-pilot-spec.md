# Velenjak one-month pilot

Draft for implementation review · 2026-12-23 · Owner proposed: Skaj pilot lead

## Goal and files allowed to edit

By the end of Week 2, the Velenjak team can sign in with personnel codes and passwords, submit availability across devices, add staff through an administrator, safely schedule consecutive weeks and export editable Excel workbooks on Web and Android. Use Weeks 3–4 to run real weekly cycles and verify recovery.

Phase 1 permits only `SPECS/velenjak-pilot-spec.md`. Everything below describes future work. Before implementation, agree each phase's file list, dependencies and verification under AGENTS.md. No seed, migration, workbook, configuration or source change is part of Phase 1.

## P2 — Data preservation and scrub plan

At audited HEAD `7289547`, preserve these six tracked inputs before changing any of them.

| Tracked path | Evidence and subsequent action |
|---|---|
| `shared/src/commonMain/kotlin/org/example/project/domain/scheduling/DemoBranchFixture.kt` | Current 16 profiles, skills, targets, live week, holidays, extra hall and 14 imported requests. Replace real values with synthetic equivalents preserving test invariants. |
| `shared/src/commonMain/kotlin/org/example/project/domain/Auth.kt` | Real names in successful logins and demo users. Reconcile aliases, scrub identities and remove embedded credential allowlists from production. |
| `skaj_shared_sources.zip` | Contains older Auth and fixture copies with differing roles and ratings. Preserve separately and remove the tracked archive. |
| `design_ref/هفته سوم اذر.xlsx` | Historical named assignments with spelling and date discrepancies. Preserve the original and remove this tracked workbook. |
| `docs/skaj_test_schedule_28_azar.xlsx` | Editable schedule, requests, capabilities, ratings and coverage. Preserve original bytes and remove tracked export. |
| `webApp/src/webMain/resources/skaj_test_schedule_28_azar.xlsx` | Byte-identical copy. Record both paths, remove bundled copy and purge deployed copies and caches. |

1. First add these repository ignore patterns in P2. Verify before creating any private file. Ignoring does not untrack existing files. Leave unrelated tracked design assets alone.

   ```gitignore
   *.local.sql
   design_ref/
   *.xlsx
   ```

2. Keep access-restricted, encrypted originals outside the checkout with a SHA-256 manifest, source commit, path and extraction date. Prepare **gitignored** `supabase/seed_velenjak.local.sql` as a transactional, rerunnable import keyed by branch and stable staff ID. Exclude credentials, auth tokens, claim secrets and demo passwords. Keep it outside migrations, build resources, logs and CI. Never ship this file.
3. Use current fixture IDs as stable text keys. Preserve raw names, role, stars, all three skills, target, request flags, notes, days, week configuration, dated slot assignments and gaps. Reconcile auth aliases including the `App.kt` staff-ID translation. Obtain actual personnel codes from the branch. Never infer them from demo identifiers. Require manager resolution of mismatches before activation. Preserve unknown cells and conflicting source values in restricted staging with provenance. Do not overwrite newer records from the ZIP or count generated request weeks as real submissions.
4. Restore twice in isolated staging. Compare every field and assignment to the reviewed manifest. Expect 16 unique people (1 manager, 1 assistant, 2 supervisors, 12 baristas), 14 live requests, 4 baker-qualified staff and 97 live slots. Keep the two absent requests absent and preserve historical warnings even where current validation would reject a new request. Securely reconcile any newer device-local edits before cutover. Stop on unexplained differences.
5. Only after verified restore and branch sign-off, scrub the two sources and remove the four binaries from tracking. Tests reference fixture IDs, aggregate counts and edited ratings. Keep assertions intact with synthetic data. `LiveWeekTest` generates `build/live-week.tsv` and must run on synthetic data. Scan tracked text, archives, build artifacts and hosted assets for the original names and exports. Removal leaves Git history and old downloads intact. Review access, exposure and any history cleanup separately.

## P2–P3 — Supabase contract v1

### Compatibility and transport

`Auth.kt` defines `UserRole.Staff/Manager`, `AuthenticatedUser(id, displayName, role, username, isDemo)`, `InvalidCredentialsException` and suspend `AuthRepository` methods for restoration, two demo logins, separate staff/manager sign-ins returning `Result`, and sign-out. `DemoAuthRepository` delays, checks hardcoded identifier/password sets, normalizes passwords and stores only an in-memory session. Pilot builds must disable demo entry and fixture fallback. Retain the interface boundary, map profile ID to user ID and code to username, and derive navigation from the verified profile. Preserve all four backend roles independently of the two UI roles.

`gradle/libs.versions.toml` declares kotlinx-serialization-json 1.11.0 and kotlin-browser wrappers. No Ktor, Supabase SDK or XLSX library was found in the audited declarations. Use direct HTTPS REST for Auth, PostgREST RPCs and Edge Functions. Share request/response codecs via kotlinx.serialization JSON trees and a cancellable common transport interface. Use browser fetch on JS/Wasm and HTTPS URL connections on Android/JVM off the UI thread. Restrict destinations to the configured project origin, reject redirects, bound response sizes and timeouts and cancel work on sign-out. No new dependency assumed.

`RosterStorage` currently backs roster v3 and per-week `ScheduleRepository` documents via Android SharedPreferences, JVM files and browser localStorage. Keep these out of authentication. Replace demo merging in `ManagerScheduleViewModel.prepareWeek`, request refresh, publication and roster updates with branch-scoped repository operations. Preserve the last acknowledged state during failures. Never upload local demo values automatically.

### Relational model

PostgreSQL v1. Fields required unless marked `?`. IDs are UUIDs generated server-side except stable text staff IDs and day-local slot IDs. All mutable records carry `revision bigint default 1` and `updated_at timestamptz default now()`. Check expected revision before mutation. Reject unknown schema versions and invalid enums. Omitted patch fields stay unchanged. Explicit null clears only nullable fields. Use composite foreign keys to enforce branch consistency even on privileged writes.

| Table | Columns and constraints |
|---|---|
| `branches` | `id uuid PK, slug text unique, display_name text, timezone text='Asia/Tehran', active boolean=true`. Fixed pilot slug `velenjak`. |
| `staff_profiles` | `branch_id uuid FK, id text, auth_user_id uuid? unique FK auth.users, personnel_code text, display_name text, role text, star_rating smallint, can_baker_open boolean=false, can_cashier boolean, can_floor boolean, default_target_shifts smallint, active boolean=false, must_change_password boolean=true`. PK (branch_id,id), unique (branch_id,personnel_code). Unlinked profiles remain inactive. Deactivate rather than delete. |
| `schedule_weeks` | `id uuid PK, branch_id uuid FK, starts_at_ms bigint, locks_at_ms bigint, dates jsonb, range_label text, status_label text, compact_status_label text, holidays jsonb=[], extra_salon_days jsonb=[], second_hall_days jsonb?, leadership_modes jsonb={}, leadership_pre_assignments jsonb={}, policy jsonb, roster_snapshot jsonb, schema_version int=1, draft_version bigint=1, published_version bigint?, published_at timestamptz?, archived_at timestamptz?, cloned_from uuid?, previous_published_version bigint?`. Unique (branch_id,starts_at_ms) and (branch_id,id). Clone reference stays in branch. |
| `availability_submissions` | `branch_id uuid, week_id uuid, staff_id text, target smallint=5, selections jsonb, policy_snapshot jsonb, submit_count int>0, submitted_at timestamptz, request_id uuid`. PK (branch_id,week_id,staff_id). FK to week and profile. No row means missing. |
| `schedule_assignments` | `branch_id uuid, week_id uuid, version bigint, day smallint, slot_id text, station text, time_label text, slot_index int>=1, staff_id text?, locked boolean=false, unassigned_reason text?`. PK (branch_id,week_id,version,day,slot_id). FK to week and optional profile. Unique occupied seat per staff/day/version. Store empty seats too. |

- Roles are `manager`, `assistant_manager`, `shift_supervisor`, `barista`. Stars 1–5, all leadership exactly 5. Targets 4–6, fixed at 4 for manager and assistant, otherwise default 5. Default cashier and floor independently to stars > 1 and no fixed cap. Persist explicit flags. Fixed-cap roles cannot work cashier or Salon regardless of flags.
- Week starts Saturday 00:00 Tehran, locks 48 hours earlier. Both timestamps use Unix milliseconds. Day keys 0–6 mean Saturday–Friday. Store seven Jalali date triples (year, month, day). Preserve label snapshots, default compact label to status label and recompute live labels and `isLocked` from server time. Day sets use unique arrays. Preserve `AutoScheduleSetupScreen`'s explicit empty second hall set, distinct from null inheriting week demand including Friday/holidays. Leadership modes by ID are Exclude (default), ManualPreAssign or AutoInclude. Preassignments map each ID to unique {day,slotId} pairs.
- Snapshot roster order and all eight `BranchStaffProfile` fields per version. Freeze published configuration, roster, policy and request revisions with their full values in version-keyed week JSON snapshots (`version_snapshots jsonb={}` on `schedule_weeks`). A draft edit cannot mutate a published view. Derive `hasPublishedSchedule` from the pointer and `published` from equality with draft version. UI dialogs, selection, progress and banners are transient.
- Policy stores `offDaysByTarget` (4→2, 5→1, 6→1), `allowedPostSubmitEdits` (1) and `staffOverrides` by ID with optional target quota overrides and `bonusEdits` (0). Counts nonnegative. Preserve each draft's effective policy and sparse day map with `shifts` (set of Morning, Mid, Night, Open), `off=false`, `note=""`, `specialConditions=false`. Missing days read as defaults. Preserve dormant choices under rest and distinguish default weekends from explicit availability.
- Preserve station names OpenSupervisor, OpenBar, BakerOpen, MorningCashier, Middle, CloseSupervisor, CloseBar, NightCashier and Salon. Derive shift from station. Retain exact time labels, index and slot ID even when Middle times vary. Recompute diagnostics using the corresponding roster snapshot.

### Authentication, authorization and add-staff

Normalize personnel codes by trimming, converting Persian/Arabic digits to ASCII and lowercasing ASCII letters. Proposed pattern `[a-z0-9]{1,32}`, preserve leading zeros. Compose `<branch><code_lower>@skaj.internal` internally, e.g. ` ۰۰۷A ` → `velenjak007a@skaj.internal`. Keep the password byte-for-byte unchanged. Disable email confirmation and public signup. Use provisioned accounts only. Bind sessions by verified Auth subject, never by client-supplied role, email or username. Prevent synthetic address changes from rebinding profiles.

Only a publishable key and the user's access token may reach clients. Keep `service_role` exclusively in trusted server secrets. Browser sessions stay in memory for the pilot. Android may restore refresh credentials from Keystore-backed protected storage. Revalidate expiry, revocation, branch, profile and password gate on restore. Clear credentials, private state and pending work on sign-out or account switch. Never log credentials, codes, names, notes or tokens.

An active temporary-password account may only read its own gate status, change password or sign out. A trusted endpoint verifies the current session and temporary credential, validates a distinct new password under project policy, updates Auth, revokes prior sessions and clears `must_change_password` only after success. Require fresh login. Enforce a server-side session cutoff for previously issued tokens (`staff_profiles.sessions_valid_after timestamptz?`, compare verified issuance time). On partial failure keep access closed and offer administrator recovery. Never accept a client flag update.

Enable RLS on all five tables. Deny anonymous access and direct client mutations. Use narrow, parameterized RPCs for writes and restricted projections for sensitive columns. Check live active branch/profile via `auth.uid()`, password gate, session cutoff, ownership and branch on every operation. Use fixed search paths, least privilege and explicit execute grants for privileged functions. Do not expose snapshots via raw week reads to staff. Proposed permissions follow least privilege.

| Resource within own branch | manager | assistant_manager | shift_supervisor | barista |
|---|---|---|---|---|
| branches | read | read | read | read |
| staff_profiles | read team, manage non-manager profiles | read scheduling fields | own safe fields | own safe fields |
| schedule_weeks | read, configure, clone, archive, publish/withdraw | read, edit draft | safe dates/status | safe dates/status |
| availability_submissions | read team, submit own | read team, submit own | read/submit own | read/submit own |
| schedule_assignments | read all, edit draft, export | read all, edit draft, export | own published | own published |
| provision/reset staff | yes, non-managers only | deny | deny | deny |

Bootstrap the first manager out of band. No self-promotion, client role edits, cross-branch IDs or staff access to peers' ratings. Deny by default on lookup errors. Test policies directly with each user token, including attempts to bypass the UI. See [Supabase RLS](https://supabase.com/docs/guides/database/postgres/row-level-security) and [server-side user creation](https://supabase.com/docs/reference/javascript/auth-admin-createuser).

**POST `/functions/v1/admin-create-staff`** requires Bearer JWT and an idempotency UUID. Verify signature, issuer, audience, expiry and subject, then resolve current manager authority and branch server-side. Accept personnel_code, display_name, role, star_rating, optional three skill flags, default_target_shifts and delivery mode (`temporary_password` or `claim_code`). Reject blank names, invalid combinations, supplied branch/auth IDs or privilege fields. Generate the staff ID server-side.

1. Reserve the normalized code and inactive profile under uniqueness constraints. Create/link the synthetic Auth user with a server-generated temporary password. Activate only after linkage. Return 201 with staff_id, delivery, must_change_password=true and the one-time temporary password via the protected response. Manager delivers privately. Never persist plaintext credentials.
2. For fallback delivery, reserve an inactive profile and return 201 with staff_id, delivery=claim_code, a high-entropy single-use claim_code and expires_at (15 minutes). Keep only its digest, expiry, attempt count and consumed state in private server storage. A rate-limited redemption endpoint validates branch, code and claim, atomically reserves redemption, provisions the linked account with the chosen password, then consumes the claim and clears the gate. Expired, replayed or invalid claims return the same generic failure. No open signup. Reissue invalidates earlier claims.
3. Return 400 with field errors, 401 invalid session, 403 insufficient authority, 409 duplicate code or conflicting retry, 429 throttled, 503 provisioning unavailable. Replays return existing status without redisclosing secrets. Reconcile uncertain Auth outcomes by operation ID before retry. Quarantine partial accounts, compensate only resources created by that operation and alert on cleanup failure. Never downgrade a failed authorization to claim mode.

### Staff submission

Submit an authenticated full draft for the selected week with request UUID and expected count. Derive staff ID from session. In one transaction check server deadline, archive, role cap, current policy, edit allowance, rest/notes, explicit weekly Mid, daily choices and night conflicts. Use existing `ScheduleDraft.errors()` semantics. Show blocked mornings inline and destructive errors only on submit. Count active explicit choices excluding rest and default weekends.

First accepted submission returns count 1. Identical replay consumes no edit. A changed draft at count 1 normally returns 2. Reject a further change without bonus, stale counts or locked weeks without overwriting data. Re-fetch on conflict. On timeout keep the unsent draft in session, show pending/error and retry with the same ID after reconciliation. Never show success before acknowledgement. Managers refresh actual submissions across devices without synthetic filler.

## P4 — Continuity, archive and Excel

**Boundary rule.** Load the same branch's immediately preceding Tehran week by calendar date, including archives. Use its last authoritative published Friday assignments, never requested availability. A Friday Night (including Salon) forbids all Saturday Morning seats for that staff ID. Mid and Night remain eligible subject to normal checks. Open availability cannot override this. For the first pilot week require a confirmed prior-Friday import or explicit verified empty baseline. Distinguish missing history from a network failure. Allow draft review while unresolved, block generation and publication until verified.

- Pass immutable prior-night IDs and predecessor version through `BranchScheduleSolver.generate` into `Plan.conflict`, `eligible` and `freeze`. Extend `SchedulingRules.shiftConflict` at index 0 and `BranchStaffProfile.conflict`. Share the check with `ScheduleDraft.isMorningBlocked`, setup options, candidates, `validLocks`, manual assignment, regeneration and `ScheduleExport.hardConflicts`. Reject invalid locks/preassignments explicitly. Explain the prior Friday inline in Persian.
- At publication lock neighboring weeks in date order, recheck current versions, latest submissions, quotas and both boundaries server-side. Reject a Friday change conflicting with an already published next Saturday. Invalidate stale successor drafts after predecessor changes. No partial publish or silent withdrawal of an authoritative boundary. Keep the old published version visible until atomic replacement or permitted withdrawal.
- **ساخت هفته جدید از هفته قبل** creates one draft seven local calendar days later. Copy recurring policy defaults, active roster references, leadership modes and recurring hall preferences. Recompute dates, deadlines, holiday demand and previous-night context. Clear one-off holiday/hall overrides, bonus edits, preassignments, locks, requests, counts, assignments and publication. Confirm preview before creation. On duplicate return existing week without mutation. Archive completed weeks read-only with versioned inputs, publication and export capability. Cloning never changes the source.

**In-app XLSX.** Existing `ScheduleExport.formatAsCsv` copies CSV and `RequestExporter` uses text `saveExportFile`. Keep both. Add a common immutable export model and binary save contract. Generate UTF-8 OOXML parts and a ZIP container in common Kotlin (stored entries with CRC-32, relationships, content types, styles, validations and workbook metadata). No JVM-only Apache POI. Save `skaj-velenjak-YYYY-MM-DD-vN.xlsx` using the selected Saturday and revision, MIME `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`. Web JS/Wasm downloads a Blob and releases its URL. Android writes through the system document picker off the main thread. Show cancellation or write failure and allow retry without modifying schedule state.

Export one authorized, consistent draft or published/archive snapshot. Label branch, Jalali date range, version and publication status. Produce exactly three RTL sheets.

| Sheet | Required contents |
|---|---|
| برنامه هفتگی | Seven rows, day and date, OpenSupervisor, OpenBar ×2, BakerOpen, MorningCashier, Middle by distinct time (08, 09, 10, 14 starts), CloseSupervisor, CloseBar ×4, NightCashier, Salon ×2. Label actual times. Disable absent seats, distinguish vacancies and locks. Editable active seats use roster dropdowns with unique display labels for duplicate names. |
| درخواست‌ها و هشدارها | One row per roster member with unique label, name, role, stars, baker/cashier/floor flags, target, Saturday–Friday choices, rest count/quota, submit status/count, notes, assigned count and warnings. Distinguish missing, default weekend, rest, special and explicit shifts. Include vacancy reasons by day/slot. |
| وضعیت پوشش و قدرت | Day, shift, peak/ordinary, supervisor present, four-star and three-star counts, vacancies, current strength and initial result. Morning and Night for seven days. Recalculate from edited seats using the designated supervisor and existing `evaluateShiftBlock` thresholds. |

Use workbook-defined ranges and helper cells within these sheets. Escape XML and encode user values as literal strings, including formula-like prefixes. Only application-owned formulas are allowed. No macros, external links, credentials or personnel codes. Validate workbook opening and recalculation in Excel. Workbook edits stay local and never implicitly publish.

## Non-goals

Multi-branch SaaS administration or billing, WhatsApp automation, public self-signup and workbook re-import are outside this month.

## Acceptance tests and exit gates

| Phase | Required evidence before exit |
|---|---|
| P2 · Week 1 | Verified private restore and repeat import with counts above, scrub scan clean, no live fixture fallback. Round-trip all fields including null vs empty hall days, dormant selections, vacant slots and historical warnings. Reject invalid ratings, duplicate codes and mismatched branch FKs. Interrupted import rolls back. |
| P3 · Week 2 | On two devices verify normalized login, password gate, add-staff and claim redemption, submit → manager refresh → publish → staff read. Exercise every matrix cell with synthetic accounts in two branches, including anonymous, expired, disabled and stale sessions. Duplicate concurrent creation produces one account. Replay, timeout, denied writes and offline retry preserve acknowledged state and counts. |
| P4 · Week 2 | Place staff A on Friday Salon. Saturday OpenBar for A fails in solver, lock, manual and publish paths, including concurrent predecessor change. Friday Mid permits Saturday Morning. Check year rollover, missing predecessor, clone twice, immutable archive and offline failure. Open Web and Android exports in Excel without repair, edit a dropdown and verify recalculation, duplicate names, literal formula-like notes and cancelled save. |
| P5 · Weeks 3–4 | Branch manager accepts two consecutive weekly cycles. Rehearse restore and rollback in staging, verify prior publication survives failed replacement, review redacted auth/write/export errors and confirm no private seed, keys or real demo assets in distributables. Record build, device/browser, results and unresolved blockers. Hold rollout on any access leak, data loss or boundary violation. |

Run from the root in PowerShell. P2 checks ignore rules and the tracked inventory after scrub. The final command should list no tracked workbooks, local seeds or source ZIP.

```powershell
rtk git check-ignore -v supabase/seed_velenjak.local.sql design_ref/probe.txt probe.xlsx
rtk git ls-files -- '*.local.sql' '*.xlsx' 'skaj_shared_sources.zip'
```

P2–P3 database checks below require future local Supabase configuration, migrations and SQL policy tests. Use an isolated synthetic test project. These checks are not configured or run in Phase 1.

```powershell
rtk proxy supabase db lint --local
rtk proxy supabase test db
```

P2–P5 run the relevant narrow tests during development and the full repository checks before phase sign-off with JDK 17 and Android SDK 37.1. P3–P5 also require the device, browser and failure cases above. Record each exit code. A missing command is an unverified gate.

```powershell
rtk git diff --check
rtk proxy .\gradlew.bat :androidApp:lintDebug
rtk proxy .\gradlew.bat :shared:compileKotlinJvm :webApp:compileKotlinWasmJs
rtk proxy .\gradlew.bat :shared:jvmTest :androidApp:testDebugUnitTest
rtk proxy .\gradlew.bat :androidApp:assembleDebug :desktopApp:assemble :webApp:jsBrowserDistribution
```
