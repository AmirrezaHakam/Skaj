# Spec 012: GitHub landing page

- **Status:** Review pending
- **Owner:** Codex
- **Date:** 2026-12-28

## Goal

Help a visitor understand Skaj, try the offline demo and contribute safely.

## In-Scope / Non-Goals

### In scope

- Document verified features, screenshots, architecture and local checks.
- Add an MIT license, community guides and templates. Draft repository metadata for review.

### Non-Goals

- Application, build, workflow, media and Phase 1 edits. Publishing or changing remote settings.

## Files Allowed to Edit

- `SPECS/012-github-landing.md`
- `README.md`
- `LICENSE`
- `CONTRIBUTING.md`
- `SECURITY.md`
- `CHANGELOG.md`
- `.github/PULL_REQUEST_TEMPLATE.md`
- `.github/ISSUE_TEMPLATE/bug_report.md`
- `.github/ISSUE_TEMPLATE/feature_request.md`

## Acceptance Tests

### Happy path

- Verify four local images, document links, section jumps and Gradle task names against the checkout.

### Edge case / invalid input

- Check LF endings and run the requested privacy scan. Require zero matches across the requested paths and compare any findings with the pre-edit baseline.

### Offline / error state

- Check the fixture-only launch instructions and ensure the title, screenshots and setup remain usable without remote badges.

## Verification results

All four images, local links, anchors, Gradle task names and LF checks passed. The nine edited files have zero scan matches. The full scan still matches digits in the existing action commit SHA at .github/workflows/ai-review.yml line 23.
