package com.chesscoach.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object CoachColors {
    val Background = Color(0xFF1E1D1A)
    val Surface = Color(0xFF262421)
    val SurfaceElevated = Color(0xFF2F2D2A)
    val SurfaceHigh = Color(0xFF3A3733)
    val Border = Color(0xFF3D3A35)
    val TextPrimary = Color(0xFFF0EDE6)
    val TextSecondary = Color(0xFFB9B4AA)
    val TextMuted = Color(0xFF8D887E)
    val Accent = Color(0xFF6CBF3C)
    val AccentSoft = Color(0xFF2D3C25)
    val AccentBlue = Color(0xFF5C9BF5)
    val Warning = Color(0xFFE6B800)
    val Mistake = Color(0xFFEF8A17)
    val Danger = Color(0xFFE0443A)
    val Brilliant = Color(0xFF1BB3C9)
    val Book = Color(0xFFC8A46E)

    val BoardLight = Color(0xFFD8D0B8)
    val BoardDark = Color(0xFF6B8556)
    val BoardLastLight = Color(0xFFCDD16F)
    val BoardLastDark = Color(0xFF9EA53E)
    val BoardSelect = Color(0xFF6CBF3C)
    val BoardHint = Color(0xFF5C9BF5)
}

fun parseHexColor(hex: String, fallback: Color = CoachColors.TextSecondary): Color {
    return try {
        val cleaned = hex.removePrefix("#")
        if (cleaned.length == 6) {
            Color(("FF$cleaned").toLong(16))
        } else if (cleaned.length == 8) {
            Color(cleaned.toLong(16))
        } else fallback
    } catch (_: Exception) {
        fallback
    }
}

private val DarkScheme = darkColorScheme(
    primary = CoachColors.Accent,
    onPrimary = Color(0xFF141C0F),
    secondary = CoachColors.AccentBlue,
    background = CoachColors.Background,
    onBackground = CoachColors.TextPrimary,
    surface = CoachColors.Surface,
    onSurface = CoachColors.TextPrimary,
    surfaceVariant = CoachColors.SurfaceElevated,
    onSurfaceVariant = CoachColors.TextSecondary,
    outline = CoachColors.Border,
    error = CoachColors.Danger,
)

private val CoachTypography = Typography(
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary, lineHeight = 22.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, color = CoachColors.TextPrimary, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, color = CoachColors.TextSecondary, lineHeight = 17.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextSecondary),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextMuted),
)

val TabularMono = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
)

@Composable
fun ChessCoachTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = CoachTypography,
        content = content
    )
}
