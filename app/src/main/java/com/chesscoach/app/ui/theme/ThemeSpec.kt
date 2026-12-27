package com.chesscoach.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Semantic surface elevation role passed to [studioSurface]. */
enum class SurfaceRole {
    /** Lowest window background (opaque canvas). */
    Canvas,
    /** Primary content containers such as cards, bars, and grouped sections. */
    Surface,
    /** Interactive controls, dialogs, sheets, and nested panels. */
    Raised,
    /** Active or emphasized inner pills, chips, and selected rows. */
    High,
    /** Primary filled call-to-action button background. */
    Accent,
    /** Softly tinted accent selection background. */
    AccentSoft,
    /** Recessed inputs, code/FEN fields, and track wells. */
    Inset,
}

/**
 * Defines *how* a surface is painted — never its size or padding.
 * Adding a new visual treatment (e.g. Retro 98 bevels or Hacker terminal frames)
 * only requires handling it once inside SurfaceRenderer.kt.
 */
@Immutable
sealed interface SurfaceStyle {
    data object Flat : SurfaceStyle

    data class FrostedGlass(
        val sheenTop: Color,
        val rimTop: Color,
        val rimBottom: Color,
        val surfaceAlpha: Float = 0.72f,
        val raisedAlpha: Float = 0.80f,
    ) : SurfaceStyle

    data class Beveled3D(
        val highlight: Color,
        val shadow: Color,
        val innerHighlight: Color = highlight.copy(alpha = 0.72f),
        val innerShadow: Color = shadow.copy(alpha = 0.65f),
        val bevelWidth: Dp = 1.dp,
    ) : SurfaceStyle

    data class Terminal(
        val lineWidth: Dp = 1.dp,
    ) : SurfaceStyle
}

/** Defines the full-bleed backdrop painted behind every screen. */
@Immutable
sealed interface BackdropSpec {
    data class Solid(val color: Color) : BackdropSpec

    data class Scanlines(
        val base: Color,
        val lineColor: Color,
        val spacingDp: Float = 3f,
    ) : BackdropSpec

    data class AmbientBlur(
        val base: Color,
        val primaryOrb: Color,
        val secondaryOrb: Color,
        val tertiaryOrb: Color,
        val sheenAlpha: Float = 0.05f,
        val blurRadiusDp: Float = 72f,
    ) : BackdropSpec
}

/** Corner radii profile. Strictly radius only — never layout dimensions. */
@Immutable
data class ShapeProfile(
    val sm: Dp = 8.dp,
    val md: Dp = 10.dp,
    val lg: Dp = 14.dp,
    val xl: Dp = 18.dp,
)

/** Complete semantic color tokens consumed by all UI primitives and screens. */
@Immutable
data class StudioColorTokens(
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceHigh: Color,
    val inset: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val info: Color,
    val warning: Color,
    val warningSoft: Color,
    val mistake: Color,
    val danger: Color,
    val dangerSoft: Color,
    val brilliant: Color,
    val book: Color,
)

/**
 * Pure declarative skin definition.
 * Every theme in [ThemeRegistry] produces one immutable [ThemeSpec].
 */
@Immutable
data class ThemeSpec(
    val id: String,
    val label: String,
    val category: String,
    val isLight: Boolean,
    val colors: StudioColorTokens,
    val surfaceStyle: SurfaceStyle,
    val backdrop: BackdropSpec,
    val shapes: ShapeProfile = ShapeProfile(),
    val useMonoBody: Boolean = false,
    val supportsCustomAccent: Boolean = true,
    val defaultAccentId: String = "emerald",
) {
    val isGlass: Boolean get() = surfaceStyle is SurfaceStyle.FrostedGlass
}
