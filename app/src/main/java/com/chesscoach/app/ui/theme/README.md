# Theme & Layout Invariance (`ui/theme/`)

- `StudioMetrics.kt` — locked 8 dp spacing, chrome heights, and `48.dp` minimum touch targets. Do NOT vary these per theme.
- `ThemeSpec.kt` — semantic color/border/atmosphere token contract for all 7 Studio themes.
- `ThemeRegistry.kt` — registry of Obsidian Studio, Frosted Glass, OLED, Paper, Hacker, Material You, and Retro 98.
- `SurfaceRenderer.kt`, `Theme.kt` — centralized surface styling & Material 3 theme bridge.
