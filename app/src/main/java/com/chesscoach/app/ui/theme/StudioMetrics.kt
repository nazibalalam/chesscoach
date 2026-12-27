package com.chesscoach.app.ui.theme

import androidx.compose.ui.unit.dp

/**
 * LAYOUT INVARIANCE CONTRACT.
 *
 * All spacing, control heights, icon sizes, and touch targets live here and are
 * intentionally locked outside [ThemeSpec]. Swapping between Obsidian Studio,
 * Frosted Glass, OLED, Paper, Hacker, Material You, or Retro 98 never changes
 * button sizes, padding, or board proportions.
 */
object StudioMetrics {
    // 8 dp spatial rhythm (with 2 / 4 dp micro steps)
    val Space2xs = 2.dp
    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp

    // Invariant chrome & control heights
    val TopBarHeight = 56.dp
    val ButtonHeight = 44.dp
    val CompactButtonHeight = 36.dp
    val SegmentedHeight = 40.dp
    val ListRowMinHeight = 56.dp

    // Accessibility invariant: every interactive target reserves >= 48 dp
    val MinTouchTarget = 48.dp

    // Invariant icon sizing
    val IconXs = 14.dp
    val IconSm = 16.dp
    val IconMd = 20.dp
    val IconLg = 24.dp

    // Max content width on tablets / wide windows
    val MaxContentWidth = 680.dp
    val Hairline = 1.dp
}
