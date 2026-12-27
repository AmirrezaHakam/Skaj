# Spec 011: Skaj README media

- **Status:** Ready for review
- **Owner:** Codex
- **Date:** 2026-12-28

## Goal

Prepare the approved Skaj logo and three privacy-checked screenshots for README review.

## In-Scope / Non-Goals

### In scope

- Verify the existing logo files and capture the manager schedule and desktop and mobile staff views with Playwright.
- Use only local demo fixtures and keep each image below 500,000 bytes.

### Non-Goals

- README edits, application or build changes, live accounts, commits and pushes.

## Files Allowed to Edit

- SPECS/011-readme-media.md
- docs/media/screen-schedule.png
- docs/media/screen-staff.png
- docs/media/screen-mobile.png

## Acceptance Tests

### Happy path

- [x] Build with -PskajDemo=true and capture the three views using the manager and staff demo queries. Verify dimensions and git status.

### Edge case / invalid input

- [x] Reject blank, oversized or incomplete captures. Check all assets for real names, phone numbers, credentials and private branch details.

### Offline / error state

- [x] Block external browser requests, verify fixture-only rendering and close the browser and local server even on failure.
