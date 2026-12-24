package com.chesscoach.app.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ThemePreset(
    val id: String,
    val label: String,
    val isLight: Boolean,
    val isGlass: Boolean = false,
    val defaultAccentId: String = "emerald",
) {
    SLATE_DARK("slate_dark", "Slate Dark", isLight = false, isGlass = false, defaultAccentId = "emerald"),
    CRIMSON_GLASS("crimson_glass", "Crimson Glass", isLight = false, isGlass = true, defaultAccentId = "ruby"),
    SAPPHIRE_GLASS("sapphire_glass", "Sapphire Glass", isLight = false, isGlass = true, defaultAccentId = "blue"),
    EMERALD_GLASS("emerald_glass", "Emerald Glass", isLight = false, isGlass = true, defaultAccentId = "emerald"),
    AURORA_GLASS("aurora_glass", "Aurora Glass", isLight = false, isGlass = true, defaultAccentId = "violet"),
    WARM_STUDIO("warm_studio", "Warm Studio", isLight = false, isGlass = false, defaultAccentId = "amber"),
    AMOLED("amoled", "Midnight", isLight = false, isGlass = false, defaultAccentId = "emerald"),
    LIGHT("light", "Crisp Light", isLight = true, isGlass = false, defaultAccentId = "emerald");

    companion object {
        val allowed: List<ThemePreset> = listOf(
            SLATE_DARK,
            CRIMSON_GLASS,
            SAPPHIRE_GLASS,
            EMERALD_GLASS,
            AURORA_GLASS,
            WARM_STUDIO,
            AMOLED,
            LIGHT,
        )

        fun fromId(id: String): ThemePreset = entries.firstOrNull { it.id == id } ?: SLATE_DARK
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
): CoachPalette {
    val accentSoft = accent.color.copy(
        alpha = when {
            preset.isLight -> 0.14f
            preset.isGlass -> 0.24f
            else -> 0.18f
        }
    )
    return when (preset) {
        ThemePreset.SLATE_DARK -> CoachPalette(
            isLight = false,
            isGlass = false,
            background = Color(0xFF14171A),
            surface = Color(0xFF1C2025),
            surfaceElevated = Color(0xFF252A31),
            surfaceHigh = Color(0xFF30363F),
            border = Color(0xFF2F353D),
            textPrimary = Color(0xFFF0F2F5),
            textSecondary = Color(0xFFB3BCC7),
            textMuted = Color(0xFF7F8A96),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF5FA2F8),
            warning = Color(0xFFE5B83B),
            warningSoft = Color(0x33E5B83B),
            mistake = Color(0xFFEF8A24),
            danger = Color(0xFFE5534B),
            dangerSoft = Color(0x2EE5534B),
            brilliant = Color(0xFF26B8CE),
            book = Color(0xFFC9A66F),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF5FA2F8),
        )
        ThemePreset.CRIMSON_GLASS -> CoachPalette(
            isLight = false,
            isGlass = true,
            background = Color(0xFF0E0508),
            surface = Color(0xA6230D14),
            surfaceElevated = Color(0xB830121C),
            surfaceHigh = Color(0xCC411926),
            border = Color(0x47FF6B85),
            textPrimary = Color(0xFFFFF4F6),
            textSecondary = Color(0xFFD9BCC4),
            textMuted = Color(0xFFA6858E),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF76B4FF),
            warning = Color(0xFFF5C451),
            warningSoft = Color(0x36F5C451),
            mistake = Color(0xFFFF8F3D),
            danger = Color(0xFFFF5263),
            dangerSoft = Color(0x33FF5263),
            brilliant = Color(0xFF39D2E8),
            book = Color(0xFFDEB680),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFFFF758F),
            glowPrimary = Color(0x88FF1E47),
            glowSecondary = Color(0x66B8143F),
            glowTertiary = Color(0x55FF5C8A),
            glassSheenTop = Color(0x2BFFFFFF),
            glassBorderTop = Color(0x66FFA4B5),
            glassBorderBottom = Color(0x18FFFFFF),
        )
        ThemePreset.SAPPHIRE_GLASS -> CoachPalette(
            isLight = false,
            isGlass = true,
            background = Color(0xFF050A14),
            surface = Color(0xA60E1B30),
            surfaceElevated = Color(0xB8162845),
            surfaceHigh = Color(0xCC1F3659),
            border = Color(0x476BB8FF),
            textPrimary = Color(0xFFF2F7FF),
            textSecondary = Color(0xFFBACAE0),
            textMuted = Color(0xFF8396B0),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF66B2FF),
            warning = Color(0xFFF2C14E),
            warningSoft = Color(0x33F2C14E),
            mistake = Color(0xFFF59133),
            danger = Color(0xFFFF5C66),
            dangerSoft = Color(0x30FF5C66),
            brilliant = Color(0xFF38DCF2),
            book = Color(0xFFD9B67E),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF66D1FF),
            glowPrimary = Color(0x801D78FF),
            glowSecondary = Color(0x600EA5E9),
            glowTertiary = Color(0x524F46E5),
            glassSheenTop = Color(0x29FFFFFF),
            glassBorderTop = Color(0x66A8DCFF),
            glassBorderBottom = Color(0x18FFFFFF),
        )
        ThemePreset.EMERALD_GLASS -> CoachPalette(
            isLight = false,
            isGlass = true,
            background = Color(0xFF050F0B),
            surface = Color(0xA60D2119),
            surfaceElevated = Color(0xB8132E23),
            surfaceHigh = Color(0xCC1C3E30),
            border = Color(0x4452E09E),
            textPrimary = Color(0xFFF1FAF5),
            textSecondary = Color(0xFFB5D1C2),
            textMuted = Color(0xFF7FA390),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF64B5F6),
            warning = Color(0xFFF0C246),
            warningSoft = Color(0x33F0C246),
            mistake = Color(0xFFF5922E),
            danger = Color(0xFFFA5D58),
            dangerSoft = Color(0x30FA5D58),
            brilliant = Color(0xFF2ED9E8),
            book = Color(0xFFD9B67B),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF4ADE80),
            glowPrimary = Color(0x7810B981),
            glowSecondary = Color(0x58059669),
            glowTertiary = Color(0x4E14B8A6),
            glassSheenTop = Color(0x26FFFFFF),
            glassBorderTop = Color(0x5EA6F4CE),
            glassBorderBottom = Color(0x18FFFFFF),
        )
        ThemePreset.AURORA_GLASS -> CoachPalette(
            isLight = false,
            isGlass = true,
            background = Color(0xFF090512),
            surface = Color(0xA6190F2E),
            surfaceElevated = Color(0xB8241642),
            surfaceHigh = Color(0xCC311F57),
            border = Color(0x4AC296FF),
            textPrimary = Color(0xFFF8F4FF),
            textSecondary = Color(0xFFCBBFE0),
            textMuted = Color(0xFF9687B0),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF6CC4FF),
            warning = Color(0xFFF5C656),
            warningSoft = Color(0x33F5C656),
            mistake = Color(0xFFFF913D),
            danger = Color(0xFFFF5978),
            dangerSoft = Color(0x30FF5978),
            brilliant = Color(0xFF40E0F5),
            book = Color(0xFFDEBC87),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF6CC4FF),
            glowPrimary = Color(0x7C9333EA),
            glowSecondary = Color(0x62EC4899),
            glowTertiary = Color(0x5406B6D4),
            glassSheenTop = Color(0x2BFFFFFF),
            glassBorderTop = Color(0x66E1C4FF),
            glassBorderBottom = Color(0x18FFFFFF),
        )
        ThemePreset.WARM_STUDIO -> CoachPalette(
            isLight = false,
            isGlass = false,
            background = Color(0xFF1C1A17),
            surface = Color(0xFF25221E),
            surfaceElevated = Color(0xFF2F2B26),
            surfaceHigh = Color(0xFF3B3630),
            border = Color(0xFF3E3933),
            textPrimary = Color(0xFFF2EEE6),
            textSecondary = Color(0xFFBBB4A7),
            textMuted = Color(0xFF8C857A),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF66A4F0),
            warning = Color(0xFFE6B830),
            warningSoft = Color(0x33E6B830),
            mistake = Color(0xFFEF8A17),
            danger = Color(0xFFE05248),
            dangerSoft = Color(0x2EE05248),
            brilliant = Color(0xFF21B5CC),
            book = Color(0xFFC8A46E),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF66A4F0),
        )
        ThemePreset.AMOLED -> CoachPalette(
            isLight = false,
            isGlass = false,
            background = Color(0xFF000000),
            surface = Color(0xFF101214),
            surfaceElevated = Color(0xFF181B1F),
            surfaceHigh = Color(0xFF23272C),
            border = Color(0xFF262A30),
            textPrimary = Color(0xFFF4F6F8),
            textSecondary = Color(0xFFAEB6C0),
            textMuted = Color(0xFF7B838D),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF65A8FA),
            warning = Color(0xFFEDC03C),
            warningSoft = Color(0x33EDC03C),
            mistake = Color(0xFFF2922B),
            danger = Color(0xFFEA5B53),
            dangerSoft = Color(0x2EEA5B53),
            brilliant = Color(0xFF2AC0D6),
            book = Color(0xFFD0AE77),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF65A8FA),
        )
        ThemePreset.LIGHT -> CoachPalette(
            isLight = true,
            isGlass = false,
            background = Color(0xFFF5F4F0),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFECEAE4),
            surfaceHigh = Color(0xFFE0DDD5),
            border = Color(0xFFD8D4CB),
            textPrimary = Color(0xFF1A1C1E),
            textSecondary = Color(0xFF4E555E),
            textMuted = Color(0xFF757B84),
            accent = accent.color,
            onAccent = accent.onColor,
            accentSoft = accentSoft,
            accentBlue = Color(0xFF246BCE),
            warning = Color(0xFF9F7100),
            warningSoft = Color(0x22D49B00),
            mistake = Color(0xFFC76600),
            danger = Color(0xFFC2322B),
            dangerSoft = Color(0x1AC2322B),
            brilliant = Color(0xFF0A8599),
            book = Color(0xFF8C662F),
            boardLight = board.light,
            boardDark = board.dark,
            boardLastLight = board.lastLight,
            boardLastDark = board.lastDark,
            boardSelect = accent.color,
            boardHint = Color(0xFF246BCE),
        )
    }
}

private val DefaultPalette = buildCoachPalette(ThemePreset.SLATE_DARK, AccentOption.EMERALD, BoardPalette.FOREST)

val LocalCoachPalette = staticCompositionLocalOf { DefaultPalette }

/** Reactive accessor returning the currently active theme palette. */
object CoachColors {
    val isLight: Boolean @Composable get() = LocalCoachPalette.current.isLight
    val isGlass: Boolean @Composable get() = LocalCoachPalette.current.isGlass
    val Background: Color @Composable get() = LocalCoachPalette.current.background
    /** Transparent on glass themes so the blurred ambient orbs glow through every screen. */
    val ScreenBackground: Color
        @Composable get() = if (LocalCoachPalette.current.isGlass) Color.Transparent else LocalCoachPalette.current.background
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

/**
 * Full-bleed Apple-style ambient backdrop: draws soft, blurred-looking radial glow orbs
 * over a deep base canvas on glass themes (works smoothly on Android 10–16 without API 31 blur).
 */
@Composable
fun CoachAmbientBackdrop(modifier: Modifier = Modifier) {
    val p = LocalCoachPalette.current
    Canvas(modifier = modifier) {
        drawRect(color = p.background)
        if (!p.isGlass) return@Canvas

        val w = size.width
        val h = size.height

        // Top-left primary ambient glow orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.glowPrimary, p.glowPrimary.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(w * 0.14f, h * 0.10f),
                radius = w * 0.92f,
            ),
            radius = w * 0.92f,
            center = Offset(w * 0.14f, h * 0.10f),
        )

        // Mid-right secondary ambient glow orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.glowSecondary, p.glowSecondary.copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.92f, h * 0.44f),
                radius = w * 0.88f,
            ),
            radius = w * 0.88f,
            center = Offset(w * 0.92f, h * 0.44f),
        )

        // Bottom-left tertiary glow orb behind nav bar & coaching panel
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(p.glowTertiary, p.glowTertiary.copy(alpha = 0.16f), Color.Transparent),
                center = Offset(w * 0.25f, h * 0.88f),
                radius = w * 0.95f,
            ),
            radius = w * 0.95f,
            center = Offset(w * 0.25f, h * 0.88f),
        )

        // Subtle glossy diagonal light sheen across the glass canvas
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.06f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.03f),
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            )
        )
    }
}

/**
 * Applies a crisp Apple-style glossy frosted border & specular top sheen when a glass theme
 * is active, falling back to a clean flat surface on non-glass themes.
 */
@Composable
fun Modifier.coachGlassSurface(
    shape: Shape = RoundedCornerShape(CoachDimens.RadiusMd),
    baseColor: Color = CoachColors.SurfaceElevated,
    borderWidth: Dp = 1.dp,
): Modifier {
    val p = LocalCoachPalette.current
    if (!p.isGlass) {
        return this
            .clip(shape)
            .background(baseColor)
            .border(borderWidth, p.border, shape)
    }
    val sheen = Brush.verticalGradient(
        colors = listOf(
            p.glassSheenTop,
            Color.White.copy(alpha = 0.03f),
            Color.Transparent,
        )
    )
    val rim = Brush.verticalGradient(
        colors = listOf(p.glassBorderTop, p.glassBorderBottom)
    )
    return this
        .clip(shape)
        .background(baseColor)
        .background(sheen)
        .border(borderWidth, rim, shape)
}

/** Unified mobile spacing, radius, and touch-target design tokens. */
object CoachDimens {
    val SpaceXs = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val RadiusSm = 6.dp
    val RadiusMd = 10.dp
    val RadiusLg = 14.dp
    val MinTouch = 44.dp
    val TopBarHeight = 48.dp
    val BottomBarHeight = 56.dp
    val TabStripHeight = 38.dp
    val SegmentedHeight = 38.dp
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
        "Brilliant" -> if (light) Color(0xFF0A8599) else Color(0xFF1BC5DE)
        "Great" -> if (light) Color(0xFF1D63C9) else Color(0xFF4A90FF)
        "Best" -> if (light) Color(0xFF288A3E) else Color(0xFF43B860)
        "Excellent" -> if (light) Color(0xFF4E8C22) else Color(0xFF87CF42)
        "Good" -> if (light) Color(0xFF237A6B) else Color(0xFF4BB8A6)
        "Book" -> if (light) Color(0xFF966D2E) else Color(0xFFD4A862)
        "Inaccuracy" -> if (light) Color(0xFFA67C00) else Color(0xFFF0BE28)
        "Mistake" -> if (light) Color(0xFFC76200) else Color(0xFFF28320)
        "Blunder" -> if (light) Color(0xFFC22E27) else Color(0xFFEA4B42)
        else -> if (fallbackHex.isNotEmpty()) parseHexColor(fallbackHex, CoachColors.TextPrimary) else CoachColors.TextPrimary
    }
}

val TabularMono = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
)

@Composable
fun ChessCoachTheme(
    preset: ThemePreset = ThemePreset.SLATE_DARK,
    accent: AccentOption = AccentOption.EMERALD,
    board: BoardPalette = BoardPalette.FOREST,
    content: @Composable () -> Unit,
) {
    val palette = buildCoachPalette(preset, accent, board)
    val scheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accentBlue,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.accentBlue,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
        )
    }

    val typography = Typography(
        headlineSmall = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, lineHeight = 24.sp),
        titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, lineHeight = 22.sp),
        titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.textPrimary, lineHeight = 19.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, color = palette.textPrimary, lineHeight = 21.sp),
        bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, color = palette.textSecondary, lineHeight = 17.sp),
        labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = palette.textSecondary),
        labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = palette.textMuted),
    )

    CompositionLocalProvider(LocalCoachPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = typography,
            content = content,
        )
    }
}
