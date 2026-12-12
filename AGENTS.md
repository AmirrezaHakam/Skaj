# Earthy Cafe design system

Build compact, mobile-first Persian screens with the warmth and tactile controls of a modern fintech app. Use the shared CafeTheme, RTL layout direction, bundled Vazirmatn, zero letter spacing and tabular digits (`tnum`) for every number, time and date.

- Use the semantic colors in `ui/theme/Color.kt` through MaterialTheme or LocalCafeColors. Light screens use a cream #FEFAE0 canvas, white #FFFFFF cards and #E5DEC2 borders. Dark screens use #141A0E canvas, #1E2616 cards and #334223 borders.
- Give cards 16.dp corners, 2.dp shadow elevation, 0.dp tonal elevation and a 1.dp warm border. Use 12.dp horizontal and 10.dp vertical card padding with 8.dp gaps. Keep at least three complete day cards visible on the initial phone screen.
- Give action buttons and equal-width shift tiles 12.dp corners. Use olive primary for selected shifts, the submit action and a filled-note indicator. Use secondary for recessed tracks and neutral controls. Prefer compact custom pill switches and preserve accessible roles, labels and checked states.
- Keep the week, deadline, theme and simulation controls in a compact app bar. Dock the submit action in a surface with 4.dp shadow and 0.dp tonal elevation.
- Use caramel warning colors for locks and special conditions. Use warningAccent for the mandatory-note field. Reserve destructive color for rule violations. Show inline errors only after interaction with that day or a submit attempt. The footer may show red after a submit attempt or an exceeded Off quota.
