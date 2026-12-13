---
name: "اسکج (Skej) — Specialty Cafe Scheduling"
description: "Warm, tactile RTL Persian mobile design system for specialty cafe staff shift scheduling, built on olive moss, warm cream, and roasted caramel tones."
---

## Overview

**اسکج (Skej)** is a specialty cafe staff scheduling app designed for baristas and floor staff to submit weekly shift availability quickly from their phones. The visual language is **Soft & Tactile Modern Mobile UI** — warm, refined, and grounded like high-craft consumer fintech and scheduling apps (such as BluBank), avoiding flat wireframes or cluttered forms.

- **Directionality:** Strict Right-to-Left (`dir="rtl"`) layout on `<html>` for Persian (`fa`) typography, card headers, and horizontal shift grids.
- **Density & Rhythm:** Compact mobile viewport density (`390px` base width) so 3+ day cards remain clearly visible in the initial viewport with fast, thumb-friendly tap targets.
- **Tactile Craft:** Warm toasted parchment `#F4EED2` cards rest on a `#FEFAE0` warm cream canvas, separated by subtle `#DFD8B8` parchment borders and soft, diffused warm shadows rather than heavy drop shadows.

## Colors

The palette pairs earthy **Olive Moss** (`#606C38`) for primary actions and active shift selections with **Warm Cream** (`#FEFAE0`) canvas surfaces and **Deep Forest** (`#283618`) ink. **Caramel** (`#DDA15E`) and **Roasted Terracotta** (`#BC6C25`) provide warm secondary accents for countdowns, rest quotas, and notes.

- **Canvas & Surfaces:** `#FEFAE0` Warm Cream serves as the page ground; `#F4EED2` Warm Toasted Parchment cards ground each section with `#FAF6E3` cream-oat tiles and segmented tracks sitting cleanly on top.
- **Primary Selection:** `#606C38` Olive Moss paired with `#FEFAE0` Warm Cream text creates unmistakable contrast for active shift tiles, selected shift-count pills, and the primary submit button.
- **Warm Accents:** `#DDA15E` Caramel and `#BC6C25` Roasted Terracotta highlight urgency, rest-day quotas, and active note indicators without competing with primary selections.

```yaml
colors:
  primary: "#606C38"
  on-primary: "#FEFAE0"
  primary-container: "#E9F8B6"
  on-primary-container: "#171E00"
  caramel: "#DDA15E"
  on-caramel: "#2B1700"
  caramel-soft: "#FFEEDF"
  on-caramel-soft: "#482900"
  terracotta: "#BC6C25"
  on-terracotta: "#291100"
  terracotta-soft: "#FFEDE3"
  on-terracotta-soft: "#4E2600"
  surface: "#FEFAE0"
  on-surface: "#283618"
  surface-card: "#F4EED2"
  on-surface-card: "#283618"
  surface-container-low: "#FFFDF0"
  on-surface-container-low: "#283618"
  surface-container: "#FAF6E3"
  on-surface-container: "#323120"
  surface-container-high: "#E7E3CA"
  on-surface-container-high: "#323120"
  on-surface-variant: "#494835"
  outline: "#94917B"
  outline-variant: "#DFD8B8"
  error: "#BA1A1A"
  on-error: "#FFFFFF"
  dark:
    primary: "#8A965E"
    on-primary: "#171E00"
    primary-container: "#404B1B"
    on-primary-container: "#E9F8B6"
    caramel-soft: "#482900"
    on-caramel-soft: "#FFDCBB"
    terracotta: "#D4B292"
    on-terracotta: "#2B1700"
    terracotta-soft: "#33261B"
    on-terracotta-soft: "#EAD8C5"
    surface: "#161911"
    on-surface: "#F4EED2"
    surface-card: "#1F2418"
    on-surface-card: "#F4EED2"
    surface-container-low: "#1A1E14"
    on-surface-container-low: "#F4EED2"
    surface-container: "#292F20"
    on-surface-container: "#EAE4C8"
    surface-container-high: "#343B29"
    on-surface-container-high: "#EAE4C8"
    on-surface-variant: "#C7C1A6"
    outline-variant: "#3A422E"
```

## Typography

**Vazirmatn** is used across all Persian headlines, shift labels, and UI copy for its balanced geometric-humanist proportions and crisp legibility at small mobile sizes. **Red Hat Mono** supports technical fallback if needed. All dates, shift times (`۶:۳۰`, `۱۰:۰۰`, `۱۵:۰۰`), countdowns, and quota counters (`۰/۱`) use tabular numerals (`font-feature-settings: "tnum"`).

```yaml
typography:
  headline-lg:
    fontFamily: "Vazirmatn"
    fontSize: 22px
    fontWeight: 700
    lineHeight: 30px
    letterSpacing: 0px
  headline-md:
    fontFamily: "Vazirmatn"
    fontSize: 18px
    fontWeight: 700
    lineHeight: 26px
    letterSpacing: 0px
  title-md:
    fontFamily: "Vazirmatn"
    fontSize: 15px
    fontWeight: 700
    lineHeight: 22px
    letterSpacing: 0px
  title-sm:
    fontFamily: "Vazirmatn"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0px
  body-md:
    fontFamily: "Vazirmatn"
    fontSize: 13px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Vazirmatn"
    fontSize: 15px
    fontWeight: 700
    lineHeight: 20px
    letterSpacing: 0px
  label-md:
    fontFamily: "Vazirmatn"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0px
  label-sm:
    fontFamily: "Vazirmatn"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
    fontFeature: '"tnum"'
  mono-sm:
    fontFamily: "Red Hat Mono"
    fontSize: 11px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0px
    fontFeature: '"tnum"'
```

## Layout & Spacing

The layout uses a compact single-column mobile shell (`max-w-[430px] mx-auto`) on a `4px` base grid. Outer page gutters are `16px` (`gutter-md`), vertical card spacing is `10px`–`12px` so at least 3+ day cards are visible above the bottom action dock, and internal shift tile grids use `8px` (`gutter-sm`) gaps across 4 equal columns.

```yaml
spacing:
  gutter-2xs: 2px
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-10: 10px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 20px
  gutter-2xl: 24px
```

## Elevation & Depth

Hierarchy relies on **tonal layering paired with soft warm outlines and subtle ambient elevation**:

- **Page Ground (`#FEFAE0`)**: Warm cream canvas anchors the entire experience.
- **Control & Day Cards (`#FFFFFF`)**: Crisp white surfaces with a `1px` warm border (`#E7E3CA`) and a gentle warm shadow (`0 2px 8px rgba(40, 54, 24, 0.05)`) give each day card physical presence.
- **Recessed Wells (`#F5F1D8`)**: Unselected shift tiles, segmented control tracks, and utility icon buttons sit slightly recessed with `#E7E3CA` hairline borders.
- **Bottom Action Dock**: Grounded `#FFFDF0` surface with a crisp top border (`#E7E3CA`) and upward ambient shadow (`0 -6px 20px rgba(40, 54, 24, 0.06)`) separating it cleanly from scrolling cards—no backdrop blur.

## Shapes

Generous, friendly corner radii reinforce the tactile specialty-cafe aesthetic, stepping down cleanly when nested inside padded containers (`inner ≈ outer − padding`):

```yaml
rounded:
  xs: 8px
  sm: 10px
  DEFAULT: 12px
  md: 14px
  lg: 16px
  xl: 20px
  2xl: 24px
  full: 9999px
```

## Motion & Micro-interaction

Interactions feel immediate and springy, like pressing a physical espresso button or flipping a tactile switch. State transitions animate `transform`, `opacity`, and `background-color` only.

```yaml
motion:
  tap-feedback:
    duration: 120ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  toggle-slide:
    duration: 180ms
    delay: 0ms
    timingFunction: cubic-bezier(0.34, 1.56, 0.64, 1)
  surface-enter:
    duration: 240ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
```

## Voice & Content Strategy

Copy is concise, warm, and strictly in natural Persian (`fa`), using Persian digits (`۰۱۲۳۴۵۶۷۸۹`) consistently across all dates, times, and counters.

- **Action Labels:** Clear, outcome-focused Persian verbs (`ثبت برنامه` for submitting the weekly schedule).
- **Shift Terminology:** Fixed 4-slot vocabulary (`صبح`, `میانی`, `شب`, `آزاد`) with corresponding start times (`۶:۳۰`, `۱۰:۰۰`, `۱۵:۰۰`) or scope (`همه`).
- **Status Guidance:** Short, calm prompts in the bottom dock (`شیفت‌های هفته را انتخاب کنید.` or live remaining count).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Tabs** → `@components/tabs.html` — `tabs-horizontal`, `tabs-with-icon`
- **Toggle** → `@components/toggle.html` — `toggle-standard`, `toggle-label`, `toggle-description`
