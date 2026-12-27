package com.chesscoach.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Declarative registry of active themes.
 *
 * Adding or removing a theme is a single entry edit here — zero screen edits needed.
 * All 7 skins (Obsidian Studio, Frosted Glass, OLED Midnight, Crisp Paper,
 * Material You, Hacker Terminal, Retro 98) share strictly invariant geometry
 * locked in [StudioMetrics].
 */
object ThemeRegistry {
    const val ID_OBSIDIAN = "obsidian_studio"
    const val ID_FROSTED_GLASS = "frosted_glass"
    const val ID_OLED = "oled_midnight"
    const val ID_PAPER = "crisp_paper"
    const val ID_MATERIAL_YOU = "material_you"
    const val ID_HACKER = "hacker_terminal"
    const val ID_RETRO_98 = "retro_98"

    private val legacyMap = mapOf(
        "slate_dark" to ID_OBSIDIAN,
        "warm_studio" to ID_OBSIDIAN,
        "crimson_glass" to ID_FROSTED_GLASS,
        "sapphire_glass" to ID_FROSTED_GLASS,
        "emerald_glass" to ID_FROSTED_GLASS,
        "aurora_glass" to ID_FROSTED_GLASS,
        "amoled" to ID_OLED,
        "light" to ID_PAPER,
    )

    val allIds: List<String> = listOf(
        ID_OBSIDIAN,
        ID_FROSTED_GLASS,
        ID_OLED,
        ID_PAPER,
        ID_MATERIAL_YOU,
        ID_HACKER,
        ID_RETRO_98,
    )

    fun resolveId(rawId: String): String {
        val mapped = legacyMap[rawId] ?: rawId
        return if (mapped in allIds) mapped else ID_OBSIDIAN
    }

    fun build(
        rawId: String,
        accent: AccentOption,
        systemDark: Boolean = true,
        dynamicScheme: ColorScheme? = null,
    ): ThemeSpec {
        val id = resolveId(rawId)
        val accentSoftDark = accent.color.copy(alpha = 0.18f)
        val accentSoftGlass = accent.color.copy(alpha = 0.24f)
        val accentSoftLight = accent.color.copy(alpha = 0.14f)

        return when (id) {
            ID_FROSTED_GLASS -> ThemeSpec(
                id = ID_FROSTED_GLASS,
                label = "Frosted Glass",
                category = "Glass",
                isLight = false,
                defaultAccentId = "ruby",
                colors = StudioColorTokens(
                    canvas = Color(0xFF0B0A10),
                    surface = Color(0xB3191A24),
                    surfaceRaised = Color(0xC7242633),
                    surfaceHigh = Color(0xD6303344),
                    inset = Color(0x88101119),
                    border = Color(0x38FFFFFF),
                    textPrimary = Color(0xFFF6F7FA),
                    textSecondary = Color(0xFFC8CDD8),
                    textMuted = Color(0xFF939BAE),
                    accent = accent.color,
                    onAccent = accent.onColor,
                    accentSoft = accentSoftGlass,
                    info = Color(0xFF6BB5FF),
                    warning = Color(0xFFF4C54F),
                    warningSoft = Color(0x33F4C54F),
                    mistake = Color(0xFFFF913D),
                    danger = Color(0xFFFF5A68),
                    dangerSoft = Color(0x33FF5A68),
                    brilliant = Color(0xFF39D2E8),
                    book = Color(0xFFDEB680),
                ),
                surfaceStyle = SurfaceStyle.FrostedGlass(
                    sheenTop = Color(0x26FFFFFF),
                    rimTop = Color(0x52FFFFFF),
                    rimBottom = Color(0x16FFFFFF),
                    surfaceAlpha = 0.70f,
                    raisedAlpha = 0.78f,
                ),
                backdrop = BackdropSpec.AmbientBlur(
                    base = Color(0xFF0B0A10),
                    primaryOrb = accent.color.copy(alpha = 0.42f),
                    secondaryOrb = Color(0xFF3B6EF5).copy(alpha = 0.34f),
                    tertiaryOrb = Color(0xFF7C3AED).copy(alpha = 0.28f),
                    sheenAlpha = 0.04f,
                    blurRadiusDp = 84f,
                ),
                shapes = ShapeProfile(sm = 8.dp, md = 10.dp, lg = 14.dp, xl = 18.dp),
            )

            ID_OLED -> ThemeSpec(
                id = ID_OLED,
                label = "OLED Midnight",
                category = "OLED",
                isLight = false,
                defaultAccentId = "blue",
                colors = StudioColorTokens(
                    canvas = Color(0xFF000000),
                    surface = Color(0xFF0D0F13),
                    surfaceRaised = Color(0xFF151920),
                    surfaceHigh = Color(0xFF1F242D),
                    inset = Color(0xFF07080B),
                    border = Color(0xFF232933),
                    textPrimary = Color(0xFFF3F5F8),
                    textSecondary = Color(0xFFAEB6C4),
                    textMuted = Color(0xFF788292),
                    accent = accent.color,
                    onAccent = accent.onColor,
                    accentSoft = accentSoftDark,
                    info = Color(0xFF5FA8FF),
                    warning = Color(0xFFEDC03C),
                    warningSoft = Color(0x33EDC03C),
                    mistake = Color(0xFFF2922B),
                    danger = Color(0xFFEA5B53),
                    dangerSoft = Color(0x2EEA5B53),
                    brilliant = Color(0xFF2AC0D6),
                    book = Color(0xFFD0AE77),
                ),
                surfaceStyle = SurfaceStyle.Flat,
                backdrop = BackdropSpec.Solid(Color(0xFF000000)),
                shapes = ShapeProfile(sm = 8.dp, md = 10.dp, lg = 14.dp, xl = 18.dp),
            )

            ID_PAPER -> ThemeSpec(
                id = ID_PAPER,
                label = "Crisp Paper",
                category = "Light",
                isLight = true,
                defaultAccentId = "emerald",
                colors = StudioColorTokens(
                    canvas = Color(0xFFF4F3EF),
                    surface = Color(0xFFFFFFFF),
                    surfaceRaised = Color(0xFFECEAE3),
                    surfaceHigh = Color(0xFFE0DDD4),
                    inset = Color(0xFFEFEDE7),
                    border = Color(0xFFD5D1C8),
                    textPrimary = Color(0xFF181A1F),
                    textSecondary = Color(0xFF4C535E),
                    textMuted = Color(0xFF737A86),
                    accent = accent.color,
                    onAccent = accent.onColor,
                    accentSoft = accentSoftLight,
                    info = Color(0xFF246BCE),
                    warning = Color(0xFF9F7100),
                    warningSoft = Color(0x22D49B00),
                    mistake = Color(0xFFC76600),
                    danger = Color(0xFFC2322B),
                    dangerSoft = Color(0x1AC2322B),
                    brilliant = Color(0xFF0A8599),
                    book = Color(0xFF8C662F),
                ),
                surfaceStyle = SurfaceStyle.Flat,
                backdrop = BackdropSpec.Solid(Color(0xFFF4F3EF)),
                shapes = ShapeProfile(sm = 8.dp, md = 10.dp, lg = 14.dp, xl = 18.dp),
            )

            ID_MATERIAL_YOU -> {
                val isLight = !systemDark
                val tokens = if (dynamicScheme != null) {
                    StudioColorTokens(
                        canvas = dynamicScheme.background,
                        surface = dynamicScheme.surfaceContainerLow,
                        surfaceRaised = dynamicScheme.surfaceContainer,
                        surfaceHigh = dynamicScheme.surfaceContainerHigh,
                        inset = dynamicScheme.surfaceContainerLowest,
                        border = dynamicScheme.outlineVariant,
                        textPrimary = dynamicScheme.onSurface,
                        textSecondary = dynamicScheme.onSurfaceVariant,
                        textMuted = dynamicScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        accent = dynamicScheme.primary,
                        onAccent = dynamicScheme.onPrimary,
                        accentSoft = dynamicScheme.primaryContainer,
                        info = dynamicScheme.tertiary,
                        warning = if (isLight) Color(0xFF8F6500) else Color(0xFFF0C448),
                        warningSoft = if (isLight) Color(0x22C89400) else Color(0x33F0C448),
                        mistake = if (isLight) Color(0xFFBD5A00) else Color(0xFFFF9A42),
                        danger = dynamicScheme.error,
                        dangerSoft = dynamicScheme.errorContainer,
                        brilliant = if (isLight) Color(0xFF0A8599) else Color(0xFF39D2E8),
                        book = if (isLight) Color(0xFF8C662F) else Color(0xFFD9B277),
                    )
                } else if (isLight) {
                    // API 29-30 tonal Material 3 light fallback
                    StudioColorTokens(
                        canvas = Color(0xFFFBF8FD),
                        surface = Color(0xFFF4F1F8),
                        surfaceRaised = Color(0xFFEEEAF4),
                        surfaceHigh = Color(0xFFE6E1EE),
                        inset = Color(0xFFFFFFFF),
                        border = Color(0xFFC9C4D2),
                        textPrimary = Color(0xFF1B1B21),
                        textSecondary = Color(0xFF474651),
                        textMuted = Color(0xFF6B6975),
                        accent = Color(0xFF4355B9),
                        onAccent = Color(0xFFFFFFFF),
                        accentSoft = Color(0xFFDEE1FF),
                        info = Color(0xFF725188),
                        warning = Color(0xFF8F6500),
                        warningSoft = Color(0x22C89400),
                        mistake = Color(0xFFBD5A00),
                        danger = Color(0xFFBA1A1A),
                        dangerSoft = Color(0xFFFFDAD6),
                        brilliant = Color(0xFF0A8599),
                        book = Color(0xFF8C662F),
                    )
                } else {
                    // API 29-30 tonal Material 3 dark fallback
                    StudioColorTokens(
                        canvas = Color(0xFF121318),
                        surface = Color(0xFF1B1C22),
                        surfaceRaised = Color(0xFF21232B),
                        surfaceHigh = Color(0xFF2C2E38),
                        inset = Color(0xFF0D0E13),
                        border = Color(0xFF454652),
                        textPrimary = Color(0xFFE4E2EA),
                        textSecondary = Color(0xFFC5C5D2),
                        textMuted = Color(0xFF91909E),
                        accent = Color(0xFFB9C3FF),
                        onAccent = Color(0xFF0F2070),
                        accentSoft = Color(0xFF293B94),
                        info = Color(0xFFDDB7F5),
                        warning = Color(0xFFF0C448),
                        warningSoft = Color(0x33F0C448),
                        mistake = Color(0xFFFF9A42),
                        danger = Color(0xFFFFB4AB),
                        dangerSoft = Color(0xFF5C1E1B),
                        brilliant = Color(0xFF39D2E8),
                        book = Color(0xFFD9B277),
                    )
                }
                ThemeSpec(
                    id = ID_MATERIAL_YOU,
                    label = "Material You",
                    category = "Dynamic",
                    isLight = isLight,
                    defaultAccentId = "blue",
                    supportsCustomAccent = false,
                    colors = tokens,
                    surfaceStyle = SurfaceStyle.Flat,
                    backdrop = BackdropSpec.Solid(tokens.canvas),
                    shapes = ShapeProfile(sm = 10.dp, md = 14.dp, lg = 18.dp, xl = 22.dp),
                )
            }

            ID_HACKER -> ThemeSpec(
                id = ID_HACKER,
                label = "Hacker Terminal",
                category = "Mono",
                isLight = false,
                useMonoBody = true,
                defaultAccentId = "emerald",
                supportsCustomAccent = true,
                colors = StudioColorTokens(
                    canvas = Color(0xFF050806),
                    surface = Color(0xFF0A110C),
                    surfaceRaised = Color(0xFF0F1912),
                    surfaceHigh = Color(0xFF15251A),
                    inset = Color(0xFF030504),
                    border = accent.color.copy(alpha = 0.42f),
                    textPrimary = Color(0xFFDDFEE6),
                    textSecondary = Color(0xFF92CFA3),
                    textMuted = Color(0xFF639671),
                    accent = accent.color,
                    onAccent = accent.onColor,
                    accentSoft = accent.color.copy(alpha = 0.16f),
                    info = Color(0xFF5CE6E6),
                    warning = Color(0xFFE6D945),
                    warningSoft = Color(0x2BE6D945),
                    mistake = Color(0xFFFF9F38),
                    danger = Color(0xFFFF4D5A),
                    dangerSoft = Color(0x2EFF4D5A),
                    brilliant = Color(0xFF45FFF0),
                    book = Color(0xFFC8BE78),
                ),
                surfaceStyle = SurfaceStyle.Terminal(lineWidth = 1.dp),
                backdrop = BackdropSpec.Scanlines(
                    base = Color(0xFF050806),
                    lineColor = accent.color.copy(alpha = 0.045f),
                    spacingDp = 3f,
                ),
                shapes = ShapeProfile(sm = 2.dp, md = 2.dp, lg = 3.dp, xl = 4.dp),
            )

            ID_RETRO_98 -> ThemeSpec(
                id = ID_RETRO_98,
                label = "Retro 98",
                category = "Retro",
                isLight = true,
                defaultAccentId = "blue",
                supportsCustomAccent = false,
                colors = StudioColorTokens(
                    canvas = Color(0xFFC0C0C0),
                    surface = Color(0xFFC0C0C0),
                    surfaceRaised = Color(0xFFD4D0C8),
                    surfaceHigh = Color(0xFFE2E2E2),
                    inset = Color(0xFFFFFFFF),
                    border = Color(0xFF808080),
                    textPrimary = Color(0xFF000000),
                    textSecondary = Color(0xFF222222),
                    textMuted = Color(0xFF4A4A4A),
                    accent = Color(0xFF000080),
                    onAccent = Color(0xFFFFFFFF),
                    accentSoft = Color(0xFFD8D8F0),
                    info = Color(0xFF006666),
                    warning = Color(0xFF7A5600),
                    warningSoft = Color(0xFFEBE0B8),
                    mistake = Color(0xFF9C4600),
                    danger = Color(0xFF990000),
                    dangerSoft = Color(0xFFF0D4D4),
                    brilliant = Color(0xFF006B6B),
                    book = Color(0xFF5F4312),
                ),
                surfaceStyle = SurfaceStyle.Beveled3D(
                    highlight = Color(0xFFFFFFFF),
                    shadow = Color(0xFF404040),
                    innerHighlight = Color(0xFFDFDFDF),
                    innerShadow = Color(0xFF808080),
                    bevelWidth = 1.dp,
                ),
                backdrop = BackdropSpec.Solid(Color(0xFFC0C0C0)),
                shapes = ShapeProfile(sm = 0.dp, md = 0.dp, lg = 0.dp, xl = 0.dp),
            )

            else -> ThemeSpec(
                id = ID_OBSIDIAN,
                label = "Obsidian Studio",
                category = "Dark",
                isLight = false,
                defaultAccentId = "emerald",
                colors = StudioColorTokens(
                    canvas = Color(0xFF111317),
                    surface = Color(0xFF181C22),
                    surfaceRaised = Color(0xFF20252E),
                    surfaceHigh = Color(0xFF2A313C),
                    inset = Color(0xFF13161B),
                    border = Color(0xFF2B323D),
                    textPrimary = Color(0xFFF1F3F6),
                    textSecondary = Color(0xFFAAB3C0),
                    textMuted = Color(0xFF788292),
                    accent = accent.color,
                    onAccent = accent.onColor,
                    accentSoft = accentSoftDark,
                    info = Color(0xFF5FA2F8),
                    warning = Color(0xFFE5B83B),
                    warningSoft = Color(0x33E5B83B),
                    mistake = Color(0xFFEF8A24),
                    danger = Color(0xFFE5534B),
                    dangerSoft = Color(0x2EE5534B),
                    brilliant = Color(0xFF26B8CE),
                    book = Color(0xFFC9A66F),
                ),
                surfaceStyle = SurfaceStyle.Flat,
                backdrop = BackdropSpec.Solid(Color(0xFF111317)),
                shapes = ShapeProfile(sm = 8.dp, md = 10.dp, lg = 14.dp, xl = 18.dp),
            )
        }
    }

    fun listSpecs(
        accent: AccentOption = AccentOption.EMERALD,
        systemDark: Boolean = true,
        dynamicScheme: ColorScheme? = null,
    ): List<ThemeSpec> = allIds.map { build(it, accent, systemDark, dynamicScheme) }
}
