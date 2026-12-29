# Earthy Cafe design system

Use CafeTheme, Persian RTL, bundled Vazirmatn, zero letter spacing and tabular Persian digits. Isolate times and phone numbers with LRI/PDI. Keep 16.dp gutters and the 430.dp phone shell with three complete initial day cards. From 680.dp use horizontal schedule rows and two-column review.

- Light canvas #FAF6EC, grouped cards #F0E8D8, primary actions #35422E with #FAF6EC ink. Selections use #E6EAD9 with #35422E outlines and checks. Reserve #703D2D on #F3E0D4 for notes and deadlines.
- Dark canvas #191C17, cards #242920, controls #30352B, selections #394535 with #B7C7A7 outlines, primary #BBCBAA with #202C1C ink, notes and deadlines #F4C8B2 on #49332B.
- Use 16.dp grouped corners, 12.dp tiles and buttons, 24.dp dialogs, 8–12.dp gaps, 1.dp warm dividers and zero tonal elevation. Only dialogs and grounded docks cast shadows.
- Headline sizes are 22/30 and 18/26 sp, titles 15/22 and 14/20, body 13/20 and labels 15/20, 13/18 and 11/16.
- Scroll the toolbar above the pinned week controls. Keep the submit dock outside the list. Use named, focusable controls at least 44.dp square, switch semantics for rest and the original PowerOff symbol. Keep the RTL back arrow pointing right.
- Explain blocked mornings inline. Show destructive validation only after submit. Count explicit active shift choices, excluding rest and default weekends. Use quiet read-only tags and distinguish default availability.

# AGENTS.md — AI Coding Agent Instructions

You are working in a spec-driven repository. These instructions are the shared source of truth for every coding agent and tool. Follow them for all work.

## Commands (Ground Truth)

Run these from the repository root with JDK 17 and Android SDK platform 37.1. In PowerShell use `.\gradlew.bat` in place of `./gradlew`.

| Check | Command |
| --- | --- |
| Android lint | `./gradlew :androidApp:lintDebug` |
| Kotlin typecheck | `./gradlew :shared:compileKotlinJvm :webApp:compileKotlinWasmJs` |
| Tests | `./gradlew :shared:jvmTest :androidApp:testDebugUnitTest` |
| Build | `./gradlew :androidApp:assembleDebug :desktopApp:assemble :webApp:jsBrowserDistribution` |

The pre-commit hook runs `git diff --cached --check` and `./gradlew :shared:compileKotlinJvm :shared:jvmTest`. CI runs the full table.

- Run the narrowest relevant check while iterating, then all applicable checks before declaring done.
- If a command is not configured yet, say so explicitly; never invent a passing result.

## Workflow

1. Before non-trivial work, copy `SPECS/000-template.md` to the next `SPECS/NNN-<slug>.md` and fill it in. That file is the active spec for the task.
2. If the task touches more than 3 files, present a short plan (files, changes, verification) and wait for approval before editing.
3. Read the relevant code first. Keep changes minimal and limited to the active spec's **Files Allowed to Edit**.
4. Implement in small vertical slices. Add happy-path, edge/invalid-input, and offline/error-state tests.
5. Review your diff adversarially for bugs, security issues, and portability, especially Windows paths and line endings.

## Boundaries

- **Never weaken, skip, or delete existing tests.** Do not disable, loosen, or mark expected-fail any existing test, snapshot, assertion, or coverage threshold to make a change pass. Fix the code or add tests.
- **Ask before protected edits.** Never modify `.env*`, lockfiles (`package-lock.json`, `pnpm-lock.yaml`, `yarn.lock`, `gradle.lockfile`), `.github/`, or `.githooks/` without explicit human approval. If blocked, stop and ask; never bypass hooks or deny rules.
- **Plan large changes first.** Never edit more than 3 files without first presenting a short plan and receiving approval.
- **Respect spec scope.** Do not edit files outside **Files Allowed to Edit** in the active spec. If scope must grow, update the spec and get approval first.
- **No silent failures.** Do not add bare `except`, `except: pass`, swallowed errors, or empty `catch {}` blocks. Handle, log with context, or re-raise. Never hide failures with fake fallback data.
- **No drive-by changes.** Do not refactor unrelated code, reformat untouched files, or add dependencies without approval.
- **No secrets or bypasses.** Never commit credentials, disable checks, or use `--no-verify` to get past a failure.

- Audit state mutations, concurrency/coroutine scopes, and offline persistence changes before merging; never alter signing configs or release keys.

## Review Focus

Lifecycle leaks, thread safety, and release-readiness diffs.

## Done-When Checklist

- [ ] The active file in `SPECS/` is complete and its acceptance tests are satisfied.
- [ ] The diff is scoped strictly to the active file in `SPECS/`: only its **Files Allowed to Edit** changed, with no unrelated edits.
- [ ] Lint, typecheck, and tests were run and all exited with code `0`; build also exits `0` when the repo defines one.
- [ ] New and changed behavior is covered for happy path, edge/invalid input, and offline/error state.
- [ ] No existing test was weakened, skipped, or deleted.
- [ ] No silent `except: pass`, empty `catch {}`, or swallowed error was introduced.
- [ ] Protected paths were untouched unless explicit approval is recorded in the task or spec.
- [ ] Final diff was self-reviewed; risks and anything not verified are stated plainly.

## Living Rules (Append When a Mistake Repeats)

When the same mistake repeats, prevent it at the most durable layer:

1. Prefer a deterministic fix first: add a linter rule, a type constraint, or a regression test.
2. Otherwise, add one imperative bullet below with the exact reason the mistake happened.

<!-- Example: Always normalize Windows backslashes before matching file paths. -->

## Tool Routing

- **Context7 (MCP):** Query before writing code against fast-moving libraries (Next.js, Compose Multiplatform, Tailwind, PyTorch).
- **Spec / Track Workflow (Conductor adaptation):** Use `spec-architect` / `spec-and-contract-first` for specs and `track-plan` / `track-status` / `track-revert` under `SPECS/<track-id>/plan.md` before multi-file implementation.
- **Single-Task Loop Mode (Ralph Loop adaptation):** Only run inside `track-plan` when explicitly requested, one `[ ]` task per iteration, with a max-iteration cap, verification gate, and no auto-commits.
- **CodeRabbit:** Configured via `.coderabbit.yaml` for PR-level security (OWASP Top 10:2025) and logic reviews.
- **Mobbin:** Manual reference screenshots attached by the user when building/refactoring a screen, mapped to repo design tokens (`DESIGN.md`, `design-system-tokens`, `ui-accessibility-and-states`).
