package com.chesscoach.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Compatibility preset facade backed by [ThemeRegistry].
 * Phase 1 exposes 4 contrasting starter skins (Obsidian Studio, Frosted Glass,
 * OLED Midnight, Crisp Paper) proving the pluggable engine handles flat, blurred
 * glass, true black, and light modes under identical component geometry.
 */
enum class ThemePreset(
    val id: String,
    val label: String,
    val isLight: Boolean,
    val isGlass: Boolean = false,
    val defaultAccentId: String = "emerald",
) {
    OBSIDIAN_STUDIO(
        id = ThemeRegistry.ID_OBSIDIAN,
        label = "Obsidian Studio",
        isLight = false,
        isGlass = false,
        defaultAccentId = "emerald",
    ),
    FROSTED_GLASS(
        id = ThemeRegistry.ID_FROSTED_GLASS,
        label = "Frosted Glass",
        isLight = false,
        isGlass = true,
        defaultAccentId = "ruby",
    ),
    OLED_MIDNIGHT(
        id = ThemeRegistry.ID_OLED,
        label = "OLED Midnight",
        isLight = false,
        isGlass = false,
        defaultAccentId = "blue",
    ),
    CRISP_PAPER(
        id = ThemeRegistry.ID_PAPER,
        label = "Crisp Paper",
        isLight = true,
        isGlass = false,
        defaultAccentId = "emerald",
    ),
    MATERIAL_YOU(
        id = ThemeRegistry.ID_MATERIAL_YOU,
        label = "Material You",
        isLight = false,
        isGlass = false,
        defaultAccentId = "blue",
    ),
    HACKER_TERMINAL(
        id = ThemeRegistry.ID_HACKER,
        label = "Hacker Terminal",
        isLight = false,
        isGlass = false,
        defaultAccentId = "emerald",
    ),
    RETRO_98(
        id = ThemeRegistry.ID_RETRO_98,
        label = "Retro 98",
        isLight = true,
        isGlass = false,
        defaultAccentId = "blue",
    );

    companion object {
        val allowed: List<ThemePreset> = listOf(
            OBSIDIAN_STUDIO,
            FROSTED_GLASS,
            OLED_MIDNIGHT,
            CRISP_PAPER,
            MATERIAL_YOU,
            HACKER_TERMINAL,
            RETRO_98,
        )

        fun fromId(id: String): ThemePreset {
            val resolved = ThemeRegistry.resolveId(id)
            return entries.firstOrNull { it.id == resolved } ?: OBSIDIAN_STUDIO
        }
    }
}

enum class AccentOption(val id: String, val label: String, val color: Color, val onColor: Color) {
    EMERALD("emerald", "Emerald", Color(0xFF4FB864), Color(0xFF0C1A10)),
    RUBY("ruby", "Ruby", Color(0xFFE52D4F), Color(0xFFFFFFFF)),
    ROSE("rose", "Rose", Color(0xFFFF5C8A), Color(0xFF290512)),
    BLUE("blue", "Ocean", Color(0xFF4A9EFF), Color(0xFF05182E)),
    VIOLET("violet", "Violet", Color(0xFFA77BFF), Color(0xFF16082E)),
    AMBER("amber", "Amber", Color(0xFFF0B429), Color(0xFF221600)),
    TEAL("teal", "Teal", Color(0xFF2FD0C2), Color(0xFF04211E)),
    CORAL("coral", "Coral", Color(0xFFFF7A59), Color(0xFF2A0C04));

    companion object {
        val allowed: List<AccentOption> = entries.toList()
        fun fromId(id: String): AccentOption = entries.firstOrNull { it.id == id } ?: EMERALD
    }
}

enum class BoardPalette(
    val id: String,
    val label: String,
    val light: Color,
    val dark: Color,
    val lastLight: Color,
    val lastDark: Color,
) {
    FOREST("forest", "Forest", Color(0xFFDEE3CF), Color(0xFF6B8A5C), Color(0xFFCDD471), Color(0xFF9BAA42)),
    WALNUT("walnut", "Walnut", Color(0xFFE5D2B5), Color(0xFF9B714C), Color(0xFFDFC76B), Color(0xFFB8993C)),
    RUBY("ruby", "Ruby", Color(0xFFF2E2E5), Color(0xFF8C3F4F), Color(0xFFF5B7C2), Color(0xFFC94B63)),
    SLATE_BLUE("slate_blue", "Slate", Color(0xFFDDE3EA), Color(0xFF6E88A3), Color(0xFF9DC3E8), Color(0xFF6B99C7)),
    OBSIDIAN("obsidian", "Obsidian", Color(0xFFD9DEE6), Color(0xFF4F596B), Color(0xFF99C8FA), Color(0xFF5384C4)),
    CHARCOAL("charcoal", "Stone", Color(0xFFD6D5D2), Color(0xFF73726E), Color(0xFFC4C191), Color(0xFF93905E));

    companion object {
        val allowed: List<BoardPalette> = listOf(FOREST, WALNUT, RUBY, SLATE_BLUE, OBSIDIAN, CHARCOAL)
        fun fromId(id: String): BoardPalette = entries.firstOrNull { it.id == id } ?: FOREST
    }
}

/**
 * Compatibility projection of [ThemeSpec] + [BoardPalette] so legacy screens
 * inherit all new tokens seamlessly until rewritten in Phases 2–4.
 */
@Immutable
data class CoachPalette(
    val isLight: Boolean,
    val isGlass: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHigh: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val accentBlue: Color,
    val warning: Color,
    val warningSoft: Color,
    val mistake: Color,
    val danger: Color,
    val dangerSoft: Color,
    val brilliant: Color,
    val book: Color,
    val boardLight: Color,
    val boardDark: Color,
    val boardLastLight: Color,
    val boardLastDark: Color,
    val boardSelect: Color,
    val boardHint: Color,
    val glowPrimary: Color = Color.Transparent,
    val glowSecondary: Color = Color.Transparent,
    val glowTertiary: Color = Color.Transparent,
    val glassSheenTop: Color = Color.Transparent,
    val glassBorderTop: Color = Color.Transparent,
    val glassBorderBottom: Color = Color.Transparent,
)

fun buildCoachPalette(
    preset: ThemePreset,
    accent: AccentOption,
    board: BoardPalette,
): CoachPalette = ThemeRegistry.build(preset.id, accent).toCoachPalette(board)

fun ThemeSpec.toCoachPalette(board: BoardPalette): CoachPalette {
    val c = colors
    val glassStyle = surfaceStyle as? SurfaceStyle.FrostedGlass
    val ambient = backdrop as? BackdropSpec.AmbientBlur
    return CoachPalette(
        isLight = isLight,
        isGlass = isGlass,
        background = c.canvas,
        surface = c.surface,
        surfaceElevated = c.surfaceRaised,
        surfaceHigh = c.surfaceHigh,
        border = c.border,
        textPrimary = c.textPrimary,
        textSecondary = c.textSecondary,
        textMuted = c.textMuted,
        accent = c.accent,
        onAccent = c.onAccent,
        accentSoft = c.accentSoft,
        accentBlue = c.info,
        warning = c.warning,
        warningSoft = c.warningSoft,
        mistake = c.mistake,
        danger = c.danger,
        dangerSoft = c.dangerSoft,
        brilliant = c.brilliant,
        book = c.book,
        boardLight = board.light,
        boardDark = board.dark,
        boardLastLight = board.lastLight,
        boardLastDark = board.lastDark,
        boardSelect = c.accent,
        boardHint = c.info,
        glowPrimary = ambient?.primaryOrb ?: Color.Transparent,
        glowSecondary = ambient?.secondaryOrb ?: Color.Transparent,
        glowTertiary = ambient?.tertiaryOrb ?: Color.Transparent,
        glassSheenTop = glassStyle?.sheenTop ?: Color.Transparent,
        glassBorderTop = glassStyle?.rimTop ?: Color.Transparent,
        glassBorderBottom = glassStyle?.rimBottom ?: Color.Transparent,
    )
}

private val DefaultSpec = ThemeRegistry.build(ThemeRegistry.ID_OBSIDIAN, AccentOption.EMERALD)
private val DefaultPalette = DefaultSpec.toCoachPalette(BoardPalette.FOREST)

val LocalThemeSpec = staticCompositionLocalOf { DefaultSpec }
val LocalBoardPalette = staticCompositionLocalOf { BoardPalette.FOREST }
val LocalCoachPalette = staticCompositionLocalOf { DefaultPalette }

/** Reactive accessor returning the active theme palette (kept for compatibility). */
object CoachColors {
    val isLight: Boolean @Composable get() = LocalCoachPalette.current.isLight
    val isGlass: Boolean @Composable get() = LocalCoachPalette.current.isGlass
    val Background: Color @Composable get() = LocalCoachPalette.current.background
    val ScreenBackground: Color
        @Composable get() = if (LocalThemeSpec.current.backdrop is BackdropSpec.AmbientBlur) {
            Color.Transparent
        } else {
            LocalCoachPalette.current.background
        }
    val Surface: Color @Composable get() = LocalCoachPalette.current.surface
    val SurfaceElevated: Color @Composable get() = LocalCoachPalette.current.surfaceElevated
    val SurfaceHigh: Color @Composable get() = LocalCoachPalette.current.surfaceHigh
    val Border: Color @Composable get() = LocalCoachPalette.current.border
    val TextPrimary: Color @Composable get() = LocalCoachPalette.current.textPrimary
    val TextSecondary: Color @Composable get() = LocalCoachPalette.current.textSecondary
    val TextMuted: Color @Composable get() = LocalCoachPalette.current.textMuted
    val Accent: Color @Composable get() = LocalCoachPalette.current.accent
    val OnAccent: Color @Composable get() = LocalCoachPalette.current.onAccent
    val AccentSoft: Color @Composable get() = LocalCoachPalette.current.accentSoft
    val AccentBlue: Color @Composable get() = LocalCoachPalette.current.accentBlue
    val Warning: Color @Composable get() = LocalCoachPalette.current.warning
    val WarningSoft: Color @Composable get() = LocalCoachPalette.current.warningSoft
    val Mistake: Color @Composable get() = LocalCoachPalette.current.mistake
    val Danger: Color @Composable get() = LocalCoachPalette.current.danger
    val DangerSoft: Color @Composable get() = LocalCoachPalette.current.dangerSoft
    val Brilliant: Color @Composable get() = LocalCoachPalette.current.brilliant
    val Book: Color @Composable get() = LocalCoachPalette.current.book
    val BoardLight: Color @Composable get() = LocalCoachPalette.current.boardLight
    val BoardDark: Color @Composable get() = LocalCoachPalette.current.boardDark
    val BoardLastLight: Color @Composable get() = LocalCoachPalette.current.boardLastLight
    val BoardLastDark: Color @Composable get() = LocalCoachPalette.current.boardLastDark
    val BoardSelect: Color @Composable get() = LocalCoachPalette.current.boardSelect
    val BoardHint: Color @Composable get() = LocalCoachPalette.current.boardHint
    val GlowPrimary: Color @Composable get() = LocalCoachPalette.current.glowPrimary
    val GlowSecondary: Color @Composable get() = LocalCoachPalette.current.glowSecondary
    val GlowTertiary: Color @Composable get() = LocalCoachPalette.current.glowTertiary
    val GlassSheenTop: Color @Composable get() = LocalCoachPalette.current.glassSheenTop
    val GlassBorderTop: Color @Composable get() = LocalCoachPalette.current.glassBorderTop
    val GlassBorderBottom: Color @Composable get() = LocalCoachPalette.current.glassBorderBottom
}

/** Delegates directly to [StudioBackdrop] — single source of truth. */
@Composable
fun CoachAmbientBackdrop(modifier: Modifier = Modifier) {
    StudioBackdrop(modifier = modifier, spec = LocalThemeSpec.current)
}

/** Delegates directly to [Modifier.studioSurface] — zero duplicate rendering logic. */
@Composable
fun Modifier.coachGlassSurface(
    shape: Shape = RoundedCornerShape(LocalThemeSpec.current.shapes.md),
    baseColor: Color = CoachColors.SurfaceElevated,
    borderWidth: Dp = StudioMetrics.Hairline,
): Modifier = this.studioSurface(
    role = SurfaceRole.Raised,
    shape = shape,
    borderWidth = borderWidth,
    overrideBaseColor = baseColor,
)

/** Unified metrics aligned to [StudioMetrics] invariant contract. */
object CoachDimens {
    val SpaceXs = StudioMetrics.SpaceXs
    val SpaceSm = StudioMetrics.SpaceSm
    val SpaceMd = StudioMetrics.SpaceMd
    val SpaceLg = StudioMetrics.SpaceLg
    val RadiusSm = 8.dp
    val RadiusMd = 10.dp
    val RadiusLg = 14.dp
    val MinTouch = StudioMetrics.MinTouchTarget
    val TopBarHeight = StudioMetrics.TopBarHeight
    val BottomBarHeight = 56.dp
    val TabStripHeight = 40.dp
    val SegmentedHeight = StudioMetrics.SegmentedHeight
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFFB3BCC7)): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        when (cleaned.length) {
            6 -> Color(("FF$cleaned").toLong(16))
            8 -> Color(cleaned.toLong(16))
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

/** High-contrast classification colors adjusted for light and dark themes. */
@Composable
fun moveClassColor(cls: String, fallbackHex: String = ""): Color {
    val light = CoachColors.isLight
    return when (cls) {
        "Forced" -> if (light) Color(0xFF5D6D7E) else Color(0xFF95A5A6)
        "Book" -> if (light) Color(0xFF8A653A) else Color(0xFFA88865)
        "Brilliant" -> if (light) Color(0xFF0F8C86) else Color(0xFF1BACA6)
        "Great" -> if (light) Color(0xFF336690) else Color(0xFF5C8BB0)
        "Best" -> if (light) Color(0xFF558024) else Color(0xFF96BC4B)
        "Miss" -> if (light) Color(0xFFCC4437) else Color(0xFFFF7769)
        "Tricky" -> if (light) Color(0xFF7A3A94) else Color(0xFF9B59B6)
        "Blunder" -> if (light) Color(0xFFA82421) else Color(0xFFCA3431)
        "Mistake" -> if (light) Color(0xFFBA6E15) else Color(0xFFE58F2A)
        "Inaccuracy" -> if (light) Color(0xFFA87D0E) else Color(0xFFF7C045)
        "Good" -> if (light) Color(0xFF4D7340) else Color(0xFF95AF8A)
        "Excellent" -> if (light) Color(0xFF4D7340) else Color(0xFF96AF8B)
        else -> if (fallbackHex.isNotEmpty()) parseHexColor(fallbackHex, CoachColors.TextPrimary) else CoachColors.TextPrimary
    }
}

/** Tabular monospace style backed by bundled JetBrains Mono. */
val TabularMono = TextStyle(
    fontFamily = MonoFontFamily,
    fontFeatureSettings = "tnum",
)

@Composable
fun ChessCoachTheme(
    preset: ThemePreset = ThemePreset.OBSIDIAN_STUDIO,
    accent: AccentOption = AccentOption.EMERALD,
    board: BoardPalette = BoardPalette.FOREST,
    pieceSet: com.chesscoach.app.ui.components.PieceSet = com.chesscoach.app.ui.components.PieceSet.CLASSIC,
    arrowPrefs: com.chesscoach.app.ui.components.ArrowPreferences = com.chesscoach.app.ui.components.ArrowPreferences(),
    motionPrefs: com.chesscoach.app.ui.components.MotionPreferences = com.chesscoach.app.ui.components.MotionPreferences(),
    soundPrefs: com.chesscoach.app.ui.components.SoundPreferences = com.chesscoach.app.ui.components.SoundPreferences(),
    specOverride: ThemeSpec? = null,
    content: @Composable () -> Unit,
) {
    val spec = specOverride ?: ThemeRegistry.build(preset.id, accent)
    val palette = spec.toCoachPalette(board)
    val c = spec.colors
    val scheme = if (spec.isLight) {
        lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            secondary = c.info,
            background = c.canvas,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surfaceRaised,
            onSurfaceVariant = c.textSecondary,
            outline = c.border,
            error = c.danger,
        )
    } else {
        darkColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            secondary = c.info,
            background = c.canvas,
            onBackground = c.textPrimary,
            surface = c.surface,
            onSurface = c.textPrimary,
            surfaceVariant = c.surfaceRaised,
            onSurfaceVariant = c.textSecondary,
            outline = c.border,
            error = c.danger,
        )
    }
    val shapes = Shapes(
        small = RoundedCornerShape(spec.shapes.sm),
        medium = RoundedCornerShape(spec.shapes.md),
        large = RoundedCornerShape(spec.shapes.lg),
    )

    CompositionLocalProvider(
        LocalThemeSpec provides spec,
        LocalBoardPalette provides board,
        LocalCoachPalette provides palette,
        com.chesscoach.app.ui.components.LocalPieceSet provides pieceSet,
        com.chesscoach.app.ui.components.LocalArrowPreferences provides arrowPrefs,
        com.chesscoach.app.ui.components.LocalMotionPreferences provides motionPrefs,
        com.chesscoach.app.ui.components.LocalSoundPreferences provides soundPrefs,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = buildStudioTypography(spec),
            shapes = shapes,
            content = content,
        )
    }
}
