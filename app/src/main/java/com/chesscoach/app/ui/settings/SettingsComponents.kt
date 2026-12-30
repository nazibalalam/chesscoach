package com.chesscoach.app.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.play.formatDelayLabel
import com.chesscoach.app.ui.components.ArrowPreferences
import com.chesscoach.app.ui.components.BoardSoundPlayer
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.MiniBoardPreview
import com.chesscoach.app.ui.components.MiniPieceSetPreview
import com.chesscoach.app.ui.components.MotionPreferences
import com.chesscoach.app.ui.components.PieceSet
import com.chesscoach.app.ui.components.SoundPreferences
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BackdropSpec
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.SurfaceStyle
import com.chesscoach.app.ui.theme.ThemeRegistry
import com.chesscoach.app.ui.theme.ThemeSpec
import com.chesscoach.app.ui.theme.studioSurface


internal fun levelLabel(level: Int): String = when (level) {
    0 -> "Beginner"
    1 -> "Intermediate"
    else -> "Advanced"
}


@Composable
internal fun ThemePreviewTile(
    preview: ThemeSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSpec = LocalThemeSpec.current
    val c = activeSpec.colors
    val tileShape = RoundedCornerShape(activeSpec.shapes.md)
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .studioSurface(
                role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                shape = tileShape,
                borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                overrideBorderColor = if (selected) c.accent else c.border,
            )
            .clickable(onClick = onClick)
            .padding(StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
    ) {
        // Mini live UI canvas previewing backdrop, surface style, accent, and corner shape
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(preview.shapes.sm))
                .border(StudioMetrics.Hairline, preview.colors.border, RoundedCornerShape(preview.shapes.sm)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (val bg = preview.backdrop) {
                    is BackdropSpec.Solid -> drawRect(color = bg.color)
                    is BackdropSpec.Scanlines -> {
                        drawRect(color = bg.base)
                        val step = bg.spacingDp.dp.toPx().coerceAtLeast(2f)
                        var y = 0f
                        while (y < size.height) {
                            drawLine(bg.lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += step
                        }
                    }
                    is BackdropSpec.AmbientBlur -> {
                        drawRect(color = bg.base)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(bg.primaryOrb, Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.2f),
                                radius = size.width * 0.65f,
                            ),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(bg.secondaryOrb, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.85f),
                                radius = size.width * 0.6f,
                            ),
                        )
                    }
                }
                val pad = 6.dp.toPx()
                val cw = size.width - pad * 2
                val ch = size.height - pad * 2
                val radiusPx = preview.shapes.sm.toPx().coerceAtMost(6.dp.toPx())
                drawRoundRect(
                    color = preview.colors.surface,
                    topLeft = Offset(pad, pad),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
                when (val st = preview.surfaceStyle) {
                    is SurfaceStyle.FrostedGlass -> {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(st.sheenTop, Color.Transparent),
                                startY = pad,
                                endY = size.height * 0.6f,
                            ),
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                    is SurfaceStyle.Beveled3D -> {
                        val b = 1.25.dp.toPx()
                        drawLine(st.highlight, Offset(pad, pad + b / 2f), Offset(pad + cw, pad + b / 2f), b)
                        drawLine(st.highlight, Offset(pad + b / 2f, pad), Offset(pad + b / 2f, pad + ch), b)
                        drawLine(st.shadow, Offset(pad, pad + ch - b / 2f), Offset(pad + cw, pad + ch - b / 2f), b)
                        drawLine(st.shadow, Offset(pad + cw - b / 2f, pad), Offset(pad + cw - b / 2f, pad + ch), b)
                    }
                    is SurfaceStyle.Terminal -> {
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = st.lineWidth.toPx()),
                        )
                    }
                    SurfaceStyle.Flat -> {
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
                // Mini accent pill inside preview card
                drawRoundRect(
                    color = preview.colors.accent,
                    topLeft = Offset(size.width - pad - 24.dp.toPx(), size.height * 0.5f - 5.dp.toPx()),
                    size = Size(18.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(radiusPx * 0.6f, radiusPx * 0.6f),
                )
                // Mini text lines
                drawRoundRect(
                    color = preview.colors.textPrimary.copy(alpha = 0.85f),
                    topLeft = Offset(pad + 6.dp.toPx(), size.height * 0.5f - 5.dp.toPx()),
                    size = Size(size.width * 0.36f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawRoundRect(
                    color = preview.colors.textMuted.copy(alpha = 0.7f),
                    topLeft = Offset(pad + 6.dp.toPx(), size.height * 0.5f + 2.dp.toPx()),
                    size = Size(size.width * 0.24f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                preview.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) c.accent else c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StudioBadge(text = preview.category, highlighted = selected)
        }
    }
}

@Composable
internal fun CollapsibleSettingsCard(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val ambientEnabled = LocalMotionPreferences.current.ambientAnimationsEnabled
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (ambientEnabled) tween(durationMillis = 180) else tween(durationMillis = 0),
        label = "settings_chevron_rotation",
    )

    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StudioMetrics.MinTouchTarget)
                .clickable(onClick = onToggle)
                .testTag(testTag),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .studioSurface(
                        role = SurfaceRole.AccentSoft,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(StudioMetrics.IconSm))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = c.textSecondary,
                modifier = Modifier
                    .size(StudioMetrics.IconSm)
                    .rotate(chevronRotation),
            )
        }

        if (ambientEnabled) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 160)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                    StudioDivider()
                    Spacer(Modifier.height(StudioMetrics.Space2xs))
                    content()
                }
            }
        } else if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                Spacer(Modifier.height(StudioMetrics.SpaceSm))
                StudioDivider()
                Spacer(Modifier.height(StudioMetrics.Space2xs))
                content()
            }
        }
    }
}

@Composable
internal fun SettingsGroupCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            modifier = Modifier.padding(bottom = StudioMetrics.SpaceSm),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .studioSurface(
                        role = SurfaceRole.AccentSoft,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(StudioMetrics.IconSm))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            content()
        }
    }
}

@Composable
internal fun SettingsSubHeader(title: String) {
    val c = LocalThemeSpec.current.colors
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = c.accent,
        modifier = Modifier.padding(bottom = StudioMetrics.Space2xs),
    )
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val c = LocalThemeSpec.current.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = StudioMetrics.MinTouchTarget)
        .alpha(if (enabled) 1f else 0.48f)
        .clickable(enabled = enabled) { onChange(!checked) }
        .padding(vertical = StudioMetrics.Space2xs)
        .let { if (testTag != null) it.testTag(testTag) else it }

    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = StudioMetrics.SpaceMd)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.textPrimary)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textMuted,
                uncheckedTrackColor = c.surfaceHigh,
                uncheckedBorderColor = c.border,
            ),
        )
    }
}

