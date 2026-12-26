# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/).

## [Unreleased]

### Added
- Per-employee weekly off-days override in the Manager Panel.
- Cross-week scheduling continuity and editable 3-sheet RTL XLSX export.
- Live Supabase authentication, staff availability submission, and admin roster UI.
- Supabase schema, Row-Level Security (RLS) policies, and edge functions.
- Balanced daily coverage, mid-shift and station star-tier priorities, and fairness weights in the shift solver.
- Local persistence for manager roster edits across Android, Desktop (JVM), Web (JS), and Web (Wasm).
- 1–2 star tiers, explicit mid-shift support, and weekly mid-shift rules.
- Repository documentation and community health templates (`CONTRIBUTING.md`, `SECURITY.md`, `CHANGELOG.md`, and issue templates).

### Fixed
- Prioritized fresh staff over star tier for cashier rotation in the shift solver.
- Polished RTL auth UI, role-path guard, autofill, and `.env` fallback handling.
