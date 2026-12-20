# Spec 000: <Short, outcome-focused title>

> Template. Copy this file to `SPECS/NNN-<slug>.md` before starting work; the copy is the active spec.
> Keep it short and concrete. If the work grows, update this spec and get approval before editing outside it.

- **Status:** Draft
- **Owner:** <name>
- **Date:** <YYYY-MM-DD>

## Goal

<Describe the single outcome this change delivers and why it matters. One or two sentences.>

## In-Scope / Non-Goals

### In scope

- <Behavior or deliverable that is part of this change>
- <Behavior or deliverable that is part of this change>

### Non-Goals

- <Related change that is explicitly out of scope>
- <Refactor, dependency, or cleanup that must not be bundled in>

## Files Allowed to Edit

Only edit the paths listed here. If another file is needed, update this spec and get approval first. If the list grows beyond 3 files, present a short plan before editing.

- `<path/to/file>`
- `<path/to/test-file>`

## Acceptance Tests

Replace these examples with concrete, runnable checks. Every item must pass before the work is done.

### Happy path

- [ ] Given `<valid input>`, when `<action>`, then `<expected visible result>`.

### Edge case / invalid input

- [ ] Given `<boundary value or malformed input>`, when `<action>`, then `<clear error or defined fallback without crashing>`.

### Offline / error state

- [ ] Given `<dependency unavailable, timeout, or permission failure>`, when `<action>`, then `<explicit error surfaced and no partial/corrupt state>`.
