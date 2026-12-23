# Velenjak pilot launch checklist

## Prepare and distribute the apps

1. Have the branch manager and the pilot operator agree on the Week 1 start, the escalation contact, and who can pause rollout. Confirm that the live continuity dry-run and artifact scan passed. Record the build revision and SHA-256 hashes in the private release log.
2. Upload the contents of `webApp/build/dist/js/productionExecutable/` to the approved HTTPS static host. Serve `index.html` at the pilot URL and keep the JavaScript, WebAssembly and resource files together. Open the hosted URL on a clean browser and check that the personnel-code sign-in appears. Keep the last compatible bundle for rollback.
3. Distribute `androidApp/build/outputs/apk/debug/androidApp-debug.apk` through the approved private channel. Verify the file hash before installation. On an enrolled device use the package installer or run `adb install -r androidApp-debug.apk` from the directory containing the APK. Stop on a signing mismatch and escalate before uninstalling an existing app. Restore the device's ordinary installation settings afterward.
4. Sign in on both staging devices with disposable accounts before wider distribution. Rehearse a failed network write, reconnect, refresh and check that the last acknowledged data survived. Record build, device or browser, operation, outcome and any redacted request ID. Keep credentials, names, notes and raw request bodies out of the log.

## Deliver temporary credentials privately

1. Use the local, gitignored `supabase/credentials.local.txt` journal on the authorized operator's machine. Select the most recent matching pending entry with a corresponding ready event for the same project and attempt. Confirm the recipient's identity privately and confirm the account still requires its first password change before delivery.
2. Send each person only their own personnel code and temporary password in a one-to-one DM. Verify the recipient before sending. Use a separate approved channel for the app link where practical. Keep the journal and workbook out of group chats, build folders and shared logs.
3. Have each recipient change the password at the first-login gate, sign in again with the new password, and confirm entry without sharing either password. Track completion as a status. Escalate undelivered or exposed credentials for reset.

## Run the first two weekly cycles

1. In the manager UI, select or create Week 1. Confirm the Tehran Saturday–Friday dates and lock deadline. Verify the prior Friday publication or confirm an empty baseline only after the manager verifies that no shifts were worked. If history cannot be verified, pause generation and publication.
2. Ask staff to submit availability before lock. Refresh the manager tracker and reconcile missing submissions. Check on a second device that an acknowledged submission and its latest revision are visible.
3. Generate, review vacancies and continuity warnings, save the draft, and publish. If the app reports a conflict or stale revision, refresh, recheck both adjacent weeks and current submissions, and regenerate. Confirm staff see the expected version.
4. Export the published version to XLSX. Open it in Excel, check all three RTL sheets and change an unlocked dropdown in a test copy to confirm coverage and totals recalculate. Treat the workbook as private staff data and distribute only to authorized recipients.
5. Clone or open the next week and repeat. Have the branch manager sign off after two consecutive cycles. Record any unresolved blockers, including the staging restore rehearsal and device-specific save checks.

## Recover or pause rollout

1. For a lost or exposed credential, verify the employee's identity and have the authorized Supabase operator suspend the affected profile, revoke active sessions, and issue a fresh temporary password through the approved Auth admin procedure. Preserve the existing Auth subject, set the password-change gate and advance the session cutoff before reactivation. Verify in staging that old sessions are denied and the employee must change the temporary password before giving it to them privately. Escalate partial failure with the profile still suspended.
2. Pause rollout for access leakage, lost acknowledged submissions, a failed boundary check, or repeated sign-in, publish or export failures. Record only the affected operation, timing, outcome and approved redacted identifiers. Involve the branch manager and Supabase operator.
3. For an app rollback, republish the last compatible Web bundle and supply the matching APK via the approved device channel. Check database compatibility and Android signing/version compatibility first. Rehearse database restore in staging before any database rollback.
4. Preserve the last authoritative published schedule during recovery. Use the manager UI to review and publish a corrected draft against both adjacent weeks. If the UI cannot recover, escalate to the Supabase operator for a reviewed, atomic recovery from the preserved snapshot. Verify the published version from a staff device and check the next week's boundary before resuming.
