package com.chesscoach.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class ThemePreset(val id: String, val label: String, val isLight: Boolean) {
    SLATE_DARK("slate_dark", "Slate Dark", false),
    WARM_STUDIO("warm_studio", "Warm Studio", false),
    AMOLED("amoled", "AMOLED", false),
    LIGHT("light", "Crisp Light", true);

    companion object {
        fun fromId(id: String): ThemePreset = entries.firstOrNull { it.id == id } ?: SLATE_DARK
    }
}

enum class AccentOption(val id: String, val label: String, val color: Color, val onColor: Color) {
    EMERALD("emerald", "Emerald", Color(0xFF4FB864), Color(0xFF0C1A10)),
    BLUE("blue", "Ocean", Color(0xFF4B8FE8), Color(0xFF0A1626)),
    AMBER("amber", "Amber", Color(0xFFE0A326), Color(0xFF1F1604)),
    CORAL("coral", "Coral", Color(0xFFE06B58), Color(0xFF230D09)),
    TEAL("teal", "Teal", Color(0xFF2DB3A6), Color(0xFF071E1B));

    companion object {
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
    SLATE_BLUE("slate_blue", "Slate", Color(0xFFDDE3EA), Color(0xFF6E88A3), Color(0xFF9DC3E8), Color(0xFF6B99C7)),
    CHARCOAL("charcoal", "Stone", Color(0xFFD6D5D2), Color(0xFF73726E), Color(0xFFC4C191), Color(0xFF93905E));

    companion object {
        fun fromId(id: String): BoardPalette = entries.firstOrNull { it.id == id } ?: FOREST
    }
}

@Immutable
data class CoachPalette(
    val isLight: Boolean,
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
)

fun buildCoachPalette(
    preset: ThemePreset,
    accent: AccentOption,
    board: BoardPalette,
): CoachPalette {
    val accentSoft = accent.color.copy(alpha = if (preset.isLight) 0.14f else 0.18f)
    return when (preset) {
        ThemePreset.SLATE_DARK -> CoachPalette(
            isLight = false,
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
        ThemePreset.WARM_STUDIO -> CoachPalette(
            isLight = false,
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
    val Background: Color @Composable get() = LocalCoachPalette.current.background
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
