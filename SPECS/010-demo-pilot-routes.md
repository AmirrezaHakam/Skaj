# Spec 010: Direct offline pilot workspace routes

## Goal

Open the pilot Manager or Personnel workspace using local fixtures. Live builds ignore demo URL queries and offer a separate, explicitly labeled offline action on the signed-out login form.

## Files Allowed to Edit

- `SPECS/010-demo-pilot-routes.md`
- `shared/src/commonMain/kotlin/org/example/project/App.kt`
- `shared/src/commonMain/kotlin/org/example/project/pilot/PilotScreen.kt`
- `shared/src/commonMain/kotlin/org/example/project/pilot/PilotData.kt`
- `shared/src/commonMain/kotlin/org/example/project/pilot/DemoPilotClient.kt`
- `shared/src/commonMain/kotlin/org/example/project/ui/auth/LoginScreen.kt`
- `shared/src/jvmTest/kotlin/org/example/project/pilot/PilotTest.kt`
- `webApp/src/webMain/kotlin/org/example/project/main.kt`

## Acceptance Tests

- Demo role queries and both login shortcuts reach fixture-backed pilot workspaces.
- Invalid and duplicate route values leave the login visible. Any nonblank live origin ignores the route.
- On the live signed-out form, the offline button follows the selected role. It is unavailable during login and absent from the required password-change form. Demo entry and logout leave the live session untouched.
- Demo logout returns to login. Demo requests, profile edits, and draft changes stay in memory. Server-only operations show an error.
- Run shared tests, the Android demo build, and the diff check.

## Live login button verification

- Shared tests cover the disabled live URL route. A JVM smoke test exercised both explicit login-button roles and verified that each has fixture data and no live API.
- Shared tests, the default Android debug build, and the diff check passed. The login layout and logout transition were reviewed in code.
