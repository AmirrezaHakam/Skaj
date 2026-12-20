# Spec 003 — Local submissions and published weeks

- **Status:** Implemented
- **Owner:** Skaj

## Goal

Staff and managers using the same installation can exchange weekly submissions and published assignments offline, including after app restart.

## In-Scope / Non-Goals

- H-01 and H-02 store one versioned document per branch ID and Tehran Saturday start time in epoch milliseconds, with one submission and positive edit count per staff ID. Staff and manager use the same upcoming week. The staff profile also shows published assignments for the current week.
- A stored submission replaces the fixture for that staff member and week. A repeated submission of the same draft consumes no additional edit. A rejected or failed write keeps the last acknowledged state available for retry.
- Publication validates the latest requests and saves the full weekly schedule before reporting success. Draft edits are local and the last published schedule remains available to staff until replaced or withdrawn.
- H-03 acknowledges Android preference writes off the UI thread. H-04 pins PR-Agent and limits its token to reading contents and writing PR comments.
- Excluded are all Medium and Low findings, dependencies, cross-device sync, authentication changes, and workflow changes beyond H-04.

## Files Allowed to Edit

- `SPECS/003-local-week-persistence.md`
- `.github/workflows/ai-review.yml`
- `shared/src/commonMain/kotlin/org/example/project/{App,RosterStorage,ScheduleRepository}.kt`
- `shared/src/commonMain/kotlin/org/example/project/domain/ScheduleDraft.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/manager/{ManagerDashboardScreen,ManagerScheduleViewModel,SchedulePublishDialog}.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/staff/{StaffScheduleScreen,ScheduleConfirmationScreen,StaffScheduleViewModel,StaffProfileScreen}.kt`
- `shared/src/androidMain/kotlin/org/example/project/Platform.android.kt`
- `shared/src/jvmMain/kotlin/org/example/project/RosterStorage.jvm.kt`
- `shared/src/webMain/kotlin/org/example/project/RosterStorage.web.kt`
- `shared/src/commonTest/kotlin/org/example/project/ui/manager/{RosterPersistenceTest,SchedulePersistenceTest}.kt`
- `shared/src/commonTest/kotlin/org/example/project/ui/staff/StaffScheduleViewModelTest.kt`
- `shared/src/jvmTest/kotlin/org/example/project/LiveWeekTest.kt`

## Acceptance Tests

### Happy path

- A staff submission and revision survive fresh repository and ViewModel instances with the same count and appear for the matching manager week.
- Acknowledged publication restores the exact assignments in the manager and staff flows, and acknowledged withdrawal removes staff visibility.

### Edge case / invalid input

- Staff members, branches, and weeks remain distinct. Duplicate or stale submissions cannot consume an extra edit or overwrite a newer revision.
- A conflicting schedule does not change the stored snapshot.

### Offline / error state

- A denied write stays a draft or an unconfirmed submission, retains retryable input, and reports the error. A rejected roster write returns false.
- Old roster data keeps its existing key and format. The PR-Agent workflow uses LF and a remotely resolved 40-character revision.
