# UI & Design System Rules (Compose Multiplatform)

## Aesthetic Target
Notion-inspired quiet paper-and-ink utility UI adapted with our muted sage/charcoal palette (`ui/theme/Color.kt`). Mobile-first RTL Persian.

## Hard Constraints (Never Violate)
1. **Zero hardcoded colors:** Never write `Color(0x...)` or `Color.Red/Green/Gray` inside screens or components. Always read from `MaterialTheme.colorScheme` or `LocalCafeColors.current`.
2. **Kill Material 3 tonal elevation:** On every `Surface`, `Card`, `TopAppBar`, and `NavigationBar`, explicitly set `tonalElevation = 0.dp` and `shadowElevation = 0.dp` (or `1.dp` max for floating bars). Separate surfaces using `BorderStroke(1.dp, LocalCafeColors.current.border)` instead of shadows.
3. **Notion geometry (not Material 3 pills):**
    - Action buttons & shift toggles: `RoundedCornerShape(8.dp)`, compact `heightIn(min = 38.dp)`. Never use `CircleShape` for standard buttons.
    - Day cards & panels: `RoundedCornerShape(12.dp)`, `16.dp` internal padding, `12.dp` vertical gap between cards.
4. **RTL & Persian Typography:**
    - Wrap the app root in `CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl)`.
    - Use bundled `Vazirmatn` font (`composeResources/font/`) for all text.
    - Set `letterSpacing = 0.sp` globally (negative tracking breaks connected Persian glyphs).
    - Apply `fontFeatureSettings = "tnum"` on all dates, countdowns, and shift counters (`۱ از ۲`).
5. **Semantic Color Discipline (90/10 Rule):**
    - 90% of every screen must stay neutral (`background`, `card`, `muted`, `border`).
    - Use `primary` strictly for active shift selections and the primary submit CTA.
    - Use `LocalCafeColors.current.warning` / `warningForeground` strictly for Thursday/Friday locks and `شرایط خاص` states.
    - Use `error` / `destructive` strictly for rule violations (e.g., <2 shifts selected, missing mandatory note, or exceeded Off-day quota).
    - No gradients, no glassmorphism, no decorative illustrations.