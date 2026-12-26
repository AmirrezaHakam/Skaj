# Earthy Cafe — Skaj Design System

> **Single source of truth** for the Skaj (`اسکج`) Compose Multiplatform UI.
> Mirrors `Color.kt`, `Theme.kt`, `Type.kt`, and `AGENTS.md`.
> Any visual change starts here and in the theme files under `shared/src/commonMain/kotlin/org/example/project/ui/theme/`.

## Linked Stitch Reference

- **Project:** `Skej Cafe Scheduling UI` (`projects/17084883337335890774`, `DESIGN_V2`)
- **Role:** Layout and structure reference **only**. Skaj's **Earthy Cafe** tokens in this file and in `Color.kt` override Stitch's older Olive Moss + Caramel palette (`#606C38`, `#DDA15E`, `#BC6C25`, `#FEFAE0`).
- **Anchor Screens:**
  - **Mobile (`390–430.dp`):** `screens/weekly-schedule/WeeklySchedule.html` (paired with `WeeklyScheduleDark.html`) — defines the grouped day card, 4-column shift grid, rest switch, pinned week controls, and grounded bottom submit dock.
  - **Desktop (`>= 680.dp` / `1440.dp`):** `screens/manager-matrix-desktop/ManagerMatrixDesktop.html` (paired with `ManagerMatrixDesktopDark.html`) — defines horizontal schedule rows and two-column review layout.

### Resolved Stitch Contradiction

The remote Stitch `DESIGN.md` listed `#F4EED2` cards in its `Colors` section while stating `#FFFFFF` cards and `#F5F1D8` recessed wells in its `Elevation & Depth` section. **Resolution:** Neither `#FFFFFF` nor `#F4EED2` is used. All grouped cards use **Light `#F0E8D8` / Dark `#242920`** on **Light `#FAF6EC` / Dark `#191C17`** canvas, with tiles/controls on **Light `#FCF9F2` / Dark `#30352B`**.

---

## Color Tokens

### Light Palette

| Semantic Role | `Color.kt` / Material3 Token | Hex | Usage |
| --- | --- | --- | --- |
| Canvas / Background | `LightBackground` (`background`, `surface`, `surfaceDim`) | `#FAF6EC` | Page ground |
| Ink / Foreground | `LightForeground` (`onBackground`, `onSurface`, `onSecondaryContainer`) | `#283618` | Primary body & heading ink |
| Grouped Card | `LightCard` (`card`, `surfaceBright`, `surfaceContainerLowest`, `surfaceContainerHighest`) | `#F0E8D8` | Day cards and grouped sections |
| Tile / Secondary | `LightTile` (`tile`, `secondary`, `surfaceVariant`, `surfaceContainer`, `secondaryContainer`) | `#FCF9F2` | Unselected shift tiles & inner controls |
| Muted Surface | `LightMuted` (`muted`, `surfaceContainerLow`) | `#FFFCF5` | Grounded docks & quiet wells |
| Muted Ink | `LightMutedForeground` (`mutedForeground`, `onSurfaceVariant`, `secondary`) | `#615D50` | Secondary labels & metadata |
| Selected Tile | `LightSelectedTile` (`selectedTile`, `primaryContainer`) | `#E6EAD9` | Active shift selection background |
| Selected Outline / Primary | `LightPrimary` / `LightSelectedTileBorder` (`primary`, `onPrimaryContainer`, `switchActiveTrack`) | `#35422E` | Primary actions, active outlines & checks |
| On Primary | `LightPrimaryForeground` (`onPrimary`, `onError`, `onErrorContainer`) | `#FAF6EC` | Ink on primary & destructive fills |
| Border / Divider | `LightBorder` / `LightTileBorder` (`border`, `tileBorder`, `outlineVariant`) | `#D7CBB7` | `1.dp` warm dividers & tile outlines |
| Outline (Control) | `outline` | `#94917B` | Inactive switch thumb border & strong outlines |
| Surface High | `surfaceContainerHigh` | `#E7E3CA` | Elevated container tint where needed |
| Notes / Deadlines | `LightWarningForeground` (`warningForeground`, `tertiary`, `onTertiaryContainer`) | `#703D2D` | Text for notes, deadlines & rest quotas |
| Notes Surface | `LightWarning` (`warning`, `tertiaryContainer`) | `#F3E0D4` | Background for notes & deadlines |
| Notes Accent | `LightWarningAccent` (`warningAccent`) | `#995C44` | Subtle accent for warning indicators |
| Destructive / Error | `LightDestructive` (`error`, `errorContainer`) | `#883F37` | Validation errors (shown **only** after submit) |
| Switch Inactive Track | `LightSwitchInactiveTrack` | `#DFD8B8` | Unchecked rest toggle track |
| Switch Inactive Thumb | `LightSwitchInactiveThumb` | `#FFFDF0` | Unchecked rest toggle thumb |
| Switch Active Thumb | `LightSwitchActiveThumb` | `#FEFAE0` | Checked rest toggle thumb |

### Dark Palette

| Semantic Role | `Color.kt` / Material3 Token | Hex | Usage |
| --- | --- | --- | --- |
| Canvas / Background | `DarkBackground` (`background`, `surface`, `surfaceDim`, `surfaceContainerLowest`) | `#191C17` | Page ground |
| Ink / Foreground | `DarkForeground` (`onBackground`, `onSurface`, `onPrimaryContainer`, `onSecondaryContainer`) | `#F4EED2` | Primary body & heading ink |
| Grouped Card | `DarkCard` (`card`, `surfaceContainerHighest`) | `#242920` | Day cards and grouped sections |
| Tile / Control | `DarkTile` (`tile`, `secondary`, `surfaceVariant`, `surfaceBright`, `surfaceContainer`, `secondaryContainer`) | `#30352B` | Unselected shift tiles & inner controls |
| Muted Surface | `DarkMuted` (`muted`, `surfaceContainerLow`) | `#1A1E14` | Grounded docks & quiet wells |
| Muted Ink | `DarkMutedForeground` (`mutedForeground`, `onSurfaceVariant`, `outline`, `secondary`) | `#C7C1A6` | Secondary labels & metadata |
| Selected Tile | `DarkSelectedTile` (`selectedTile`, `primaryContainer`) | `#394535` | Active shift selection background |
| Selected Outline | `DarkSelectedTileBorder` (`selectedTileBorder`) | `#B7C7A7` | Active selection outlines & checks |
| Primary Action | `DarkPrimary` (`primary`, `switchActiveTrack`) | `#BBCBAA` | Primary action fill & active switch track |
| On Primary | `DarkPrimaryForeground` (`onPrimary`) | `#202C1C` | Ink on primary fill |
| Border / Divider | `DarkBorder` (`border`, `outlineVariant`) | `#494D40` | `1.dp` warm dividers |
| Tile Border | `DarkTileBorder` (`tileBorder`) | `#555A4A` | Unselected tile outline |
| Surface High | `surfaceContainerHigh` | `#343B29` | Elevated container tint where needed |
| Notes / Deadlines | `DarkWarningForeground` (`warningForeground`, `tertiary`, `onTertiaryContainer`) | `#F4C8B2` | Text for notes, deadlines & rest quotas |
| Notes Surface | `DarkWarning` (`warning`, `tertiaryContainer`) | `#49332B` | Background for notes & deadlines |
| Notes Accent | `DarkWarningAccent` (`warningAccent`) | `#DEA789` | Subtle accent for warning indicators |
| On Tertiary | `onTertiary` | `#2B1700` | Ink on dark tertiary fill |
| Destructive / Error | `DarkDestructive` (`error`, `errorContainer`) | `#E5A697` | Validation errors (shown **only** after submit) |
| Switch Inactive Track | `DarkSwitchInactiveTrack` | `#343B29` | Unchecked rest toggle track |
| Switch Inactive Thumb | `DarkSwitchInactiveThumb` | `#EAE4C8` | Unchecked rest toggle thumb |
| Switch Inactive Thumb Border | `DarkSwitchInactiveThumbBorder` | `#3A422E` | Unchecked rest toggle thumb outline |
| Switch Active Thumb | `DarkSwitchActiveThumb` | `#2B1700` | Checked rest toggle thumb |

---

## Elevation, Shadows & Shapes

- **Zero tonal elevation:** Cards, tiles, and controls use flat surface contrast plus `1.dp` warm dividers (`#D7CBB7` light / `#494D40` dark) instead of Material tonal elevation.
- **Shadows only on overlays & docks:** Only **dialogs** and **grounded bottom docks** cast shadows, using `LocalCafeColors.current` shadow alphas:
  - Light: `cardShadow` (`#283618` @ 4.5%), `controlShadow` (`#283618` @ 6%), `dockShadow` (`#283618` @ 7%)
  - Dark: `cardShadow` (`#000000` @ 25%), `controlShadow` (`#000000` @ 32%), `dockShadow` (`#000000` @ 35%)
- **Corner radii:**
  - Grouped cards & sections: `16.dp`
  - Tiles & buttons: `12.dp`
  - Dialogs & sheets: `24.dp`
- **Spacing & rhythm:**
  - Outer horizontal gutters: `16.dp`
  - Gaps between cards/tiles: `8.dp`–`12.dp`
  - Dividers: `1.dp`
  - Minimum interactive touch target: `44.dp × 44.dp`

---

## Responsive Layout

- **Phone shell (`< 680.dp`):** Constrained to `430.dp` max width (`390.dp` Stitch reference base), keeping three complete initial day cards visible.
- **Wide / Desktop (`>= 680.dp`):** Switch to horizontal schedule rows and two-column review layout.
- **Chrome behavior:** Scroll the toolbar above the pinned week controls. Keep the submit dock outside the scrolling list.

---

## Typography

- **Primary font:** Bundled `Vazirmatn` in **three explicit weights only**:
  - `Vazirmatn_Regular` (`FontWeight.Normal`, 400)
  - `Vazirmatn_Medium` (`FontWeight.Medium`, 500)
  - `Vazirmatn_Bold` (`FontWeight.Bold`, 700)
- **Unbundled fonts/weights:** Do **not** use `FontWeight.SemiBold` (not bundled; causes inconsistent cross-platform synthesis) and do **not** bundle `Red Hat Mono` (use `labelSmall` with `tnum` instead).
- **Tracking & digits:** `letterSpacing = 0.sp` globally; `fontFeatureSettings = "tnum"` on all styles for tabular Persian digits (`۰۱۲۳۴۵۶۷۸۹`).

| Material3 Role | Size / Line Height | Bundled Weight | Notes |
| --- | --- | --- | --- |
| `headlineLarge` | `22.sp / 30.sp` | `Bold` (700) | Screen headings |
| `headlineMedium` | `18.sp / 26.sp` | `Bold` (700) | Section headings |
| `titleMedium` | `15.sp / 22.sp` | `Bold` (700) | Card titles |
| `titleSmall` | `14.sp / 20.sp` | `Bold` (700) | Sub-titles (mapped from unbundled SemiBold) |
| `bodyMedium` | `13.sp / 20.sp` | `Medium` (500) | Body & inline guidance |
| `labelLarge` | `15.sp / 20.sp` | `Bold` (700) | Primary buttons |
| `labelMedium` | `13.sp / 18.sp` | `Medium` (500) | Secondary labels & pills (mapped from unbundled SemiBold) |
| `labelSmall` | `11.sp / 16.sp` | `Medium` (500) | Counters, times, compact tags (`tnum`; replaces `Red Hat Mono`) |

---

## Persian RTL & BiDi Rules

1. **Global direction:** `CafeTheme` provides `LocalLayoutDirection provides LayoutDirection.Rtl`. Never override back to LTR on screens or containers.
2. **Logical layout:** Use `start`/`end` padding, margins, and alignment (`Alignment.Start`, `Alignment.End`, `Arrangement.Start`, `Arrangement.End`). Avoid physical `left`/`right` or `Absolute*` modifiers.
3. **Directional icons:** Keep RTL back arrows pointing right. Do not mirror logos or non-directional symbols.
4. **BiDi isolation:** Wrap times (`۶:۳۰`, `۱۰:۰۰`, `۱۵:۰۰`), phone numbers, and LTR identifiers with Unicode **LRI/PDI** isolates (`\u2066...\u2069`).
5. **Domain controls:** Use named, focusable controls (`>= 44.dp`), proper switch semantics for rest days, and the original `PowerOff` symbol.
6. **Validation & copy:** Explain blocked mornings inline; show destructive validation **only after submit**; count explicit active shift choices (excluding rest and default weekends); use quiet read-only tags and distinguish default availability.

---

## Banned Patterns

- Nested card-in-card borders.
- Uniform gray-bordered boxes around every section.
- Unrequested gradient blobs, glows, or backdrop blur on docks.
- Decorative badges without real status meaning.
- More than one primary button per viewport.
- Hard-coded physical offsets or unbundled font weights (`SemiBold`, `Red Hat Mono`).
