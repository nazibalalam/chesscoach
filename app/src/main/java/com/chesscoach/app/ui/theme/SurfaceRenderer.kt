package com.chesscoach.app.ui.theme

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.R

/** Bundled offline Google Fonts installed via font-util. */
val DisplayFontFamily: FontFamily = FontFamily(
    Font(R.font.space_grotesk, FontWeight.Normal),
    Font(R.font.space_grotesk, FontWeight.Medium),
    Font(R.font.space_grotesk, FontWeight.SemiBold),
    Font(R.font.space_grotesk, FontWeight.Bold),
)

val BodyFontFamily: FontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold),
)

val MonoFontFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
)

/** Resolves [ThemeSpec] with live Android 12+ Material You wallpaper colors when active. */
@Composable
fun rememberResolvedThemeSpec(rawId: String, accent: AccentOption): ThemeSpec {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val resolvedId = ThemeRegistry.resolveId(rawId)
    val dynamicScheme = remember(context, systemDark, resolvedId) {
        if (resolvedId == ThemeRegistry.ID_MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }
    return remember(resolvedId, accent, systemDark, dynamicScheme) {
        ThemeRegistry.build(
            rawId = resolvedId,
            accent = accent,
            systemDark = systemDark,
            dynamicScheme = dynamicScheme,
        )
    }
}

/** Builds invariant-sized Material 3 typography driven by [ThemeSpec]. */
fun buildStudioTypography(spec: ThemeSpec): Typography {
    val body = if (spec.useMonoBody) MonoFontFamily else BodyFontFamily
    val display = if (spec.useMonoBody) MonoFontFamily else DisplayFontFamily
    val headingSpacing = if (spec.useMonoBody) 0.sp else (-0.4).sp
    val subHeadingSpacing = if (spec.useMonoBody) 0.sp else (-0.2).sp
    val c = spec.colors
    return Typography(
        headlineMedium = TextStyle(
            fontFamily = display,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = headingSpacing,
            color = c.textPrimary,
        ),
        headlineSmall = TextStyle(
            fontFamily = display,
            fontSize = 19.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = subHeadingSpacing,
            color = c.textPrimary,
        ),
        titleMedium = TextStyle(
            fontFamily = display,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Normal,
            color = c.textPrimary,
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Normal,
            color = c.textSecondary,
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary,
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = c.textSecondary,
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = c.textMuted,
        ),
    )
}

/**
 * SINGLE FULL-BLEED BACKDROP RENDERER.
 *
 * Uses hardware-accelerated RenderEffect blur on the ambient color layer ONLY on
 * Android 12+ (API 31+) so Apple Music-style depth stays ultra-smooth while text
 * and controls remain razor sharp. Falls back to wide radial gradients on API 29–30.
 */
@Composable
fun StudioBackdrop(
    modifier: Modifier = Modifier,
    spec: ThemeSpec = LocalThemeSpec.current,
) {
    val backdrop = spec.backdrop
    when (backdrop) {
        is BackdropSpec.Solid -> {
            Canvas(modifier = modifier) {
                drawRect(color = backdrop.color)
            }
        }
        is BackdropSpec.Scanlines -> {
            Canvas(modifier = modifier) {
                drawRect(color = backdrop.base)
                val step = backdrop.spacingDp.dp.toPx().coerceAtLeast(2f)
                var y = 0f
                while (y < size.height) {
                    drawLine(
                        color = backdrop.lineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1f,
                    )
                    y += step
                }
            }
        }
        is BackdropSpec.AmbientBlur -> {
            val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val r = backdrop.blurRadiusDp
                modifier.graphicsLayer {
                    renderEffect = BlurEffect(
                        radiusX = r,
                        radiusY = r,
                        edgeTreatment = TileMode.Clamp,
                    )
                }
            } else {
                modifier
            }
            Canvas(modifier = blurModifier) {
                drawRect(color = backdrop.base)
                val w = size.width
                val h = size.height

                // Upper-left primary ambient orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            backdrop.primaryOrb,
                            backdrop.primaryOrb.copy(alpha = backdrop.primaryOrb.alpha * 0.25f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.16f, h * 0.14f),
                        radius = w * 0.85f,
                    ),
                    radius = w * 0.85f,
                    center = Offset(w * 0.16f, h * 0.14f),
                )
                // Mid-right cool secondary orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            backdrop.secondaryOrb,
                            backdrop.secondaryOrb.copy(alpha = backdrop.secondaryOrb.alpha * 0.25f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.88f, h * 0.42f),
                        radius = w * 0.82f,
                    ),
                    radius = w * 0.82f,
                    center = Offset(w * 0.88f, h * 0.42f),
                )
                // Lower tertiary depth orb
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            backdrop.tertiaryOrb,
                            backdrop.tertiaryOrb.copy(alpha = backdrop.tertiaryOrb.alpha * 0.22f),
                            Color.Transparent,
                        ),
                        center = Offset(w * 0.30f, h * 0.86f),
                        radius = w * 0.90f,
                    ),
                    radius = w * 0.90f,
                    center = Offset(w * 0.30f, h * 0.86f),
                )
                if (backdrop.sheenAlpha > 0f) {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = backdrop.sheenAlpha),
                                Color.Transparent,
                                Color.White.copy(alpha = backdrop.sheenAlpha * 0.5f),
                            ),
                            start = Offset(0f, 0f),
                            end = Offset(w, h),
                        )
                    )
                }
            }
        }
    }
}

/**
 * SINGLE SURFACE RENDERER.
 *
 * Every card, button, chip, bar, and sheet paints its surface through this
 * modifier so screens never contain `if (isGlass)` or `if (isRetro)` branches.
 */
@Composable
fun Modifier.studioSurface(
    role: SurfaceRole = SurfaceRole.Surface,
    shape: Shape = RoundedCornerShape(LocalThemeSpec.current.shapes.md),
    borderWidth: Dp = StudioMetrics.Hairline,
    overrideBaseColor: Color? = null,
    overrideBorderColor: Color? = null,
    inset: Boolean = false,
): Modifier {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val base = overrideBaseColor ?: when (role) {
        SurfaceRole.Canvas -> c.canvas
        SurfaceRole.Surface -> c.surface
        SurfaceRole.Raised -> c.surfaceRaised
        SurfaceRole.High -> c.surfaceHigh
        SurfaceRole.Accent -> c.accent
        SurfaceRole.AccentSoft -> c.accentSoft
        SurfaceRole.Inset -> c.inset
    }
    val strokeColor = overrideBorderColor ?: when (role) {
        SurfaceRole.Accent -> c.accent.copy(alpha = 0.7f)
        SurfaceRole.AccentSoft -> c.accent.copy(alpha = 0.45f)
        else -> c.border
    }

    return when (val style = spec.surfaceStyle) {
        SurfaceStyle.Flat -> {
            val baseMod = this.clip(shape).background(base)
            if (borderWidth > 0.dp && role != SurfaceRole.Accent) {
                baseMod.border(borderWidth, strokeColor, shape)
            } else {
                baseMod
            }
        }

        is SurfaceStyle.FrostedGlass -> {
            val sheen = Brush.verticalGradient(
                colors = if (role == SurfaceRole.Accent) {
                    listOf(Color.White.copy(alpha = 0.24f), Color.Transparent)
                } else {
                    listOf(style.sheenTop, Color.White.copy(alpha = 0.02f), Color.Transparent)
                }
            )
            val rim = if (overrideBorderColor != null) {
                Brush.verticalGradient(listOf(overrideBorderColor, overrideBorderColor.copy(alpha = 0.45f)))
            } else {
                Brush.verticalGradient(listOf(style.rimTop, style.rimBottom))
            }
            val clipped = this
                .clip(shape)
                .background(base)
                .background(sheen)
            if (borderWidth > 0.dp) {
                clipped.border(borderWidth, rim, shape)
            } else {
                clipped
            }
        }

        is SurfaceStyle.Beveled3D -> {
            val isInset = inset || role == SurfaceRole.Inset
            val outerTopLeft = if (isInset) style.shadow else style.highlight
            val outerBottomRight = if (isInset) style.highlight else style.shadow
            val innerTopLeft = if (isInset) style.innerShadow else style.innerHighlight
            val innerBottomRight = if (isInset) style.innerHighlight else style.innerShadow
            val pxWidth = style.bevelWidth
            this
                .clip(shape)
                .background(base)
                .drawWithContent {
                    drawContent()
                    val strokePx = pxWidth.toPx().coerceAtLeast(1f)
                    val w = size.width
                    val h = size.height
                    val half = strokePx / 2f
                    // Outer crisp bevel
                    drawLine(outerTopLeft, Offset(0f, half), Offset(w, half), strokePx)
                    drawLine(outerTopLeft, Offset(half, 0f), Offset(half, h), strokePx)
                    drawLine(outerBottomRight, Offset(0f, h - half), Offset(w, h - half), strokePx)
                    drawLine(outerBottomRight, Offset(w - half, 0f), Offset(w - half, h), strokePx)
                    // Inner classic Windows 98 secondary bevel
                    val inner = strokePx * 1.5f
                    if (w > inner * 3 && h > inner * 3) {
                        drawLine(innerTopLeft, Offset(strokePx, inner), Offset(w - strokePx, inner), strokePx)
                        drawLine(innerTopLeft, Offset(inner, strokePx), Offset(inner, h - strokePx), strokePx)
                        drawLine(innerBottomRight, Offset(strokePx, h - inner), Offset(w - strokePx, h - inner), strokePx)
                        drawLine(innerBottomRight, Offset(w - inner, strokePx), Offset(w - inner, h - strokePx), strokePx)
                    }
                }
        }

        is SurfaceStyle.Terminal -> {
            val clipped = this.clip(shape).background(base)
            if (borderWidth > 0.dp) {
                clipped.border(style.lineWidth, strokeColor, shape)
            } else {
                clipped
            }
        }
    }
}
