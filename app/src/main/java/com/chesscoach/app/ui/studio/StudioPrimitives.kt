package com.chesscoach.app.ui.studio

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.SurfaceStyle
import com.chesscoach.app.ui.theme.studioSurface

/**
 * Standard card container — identical padding and radius rules across every theme.
 * Visual style (flat hairline, frosted glass sheen, beveled 3D, terminal) comes
 * strictly from [Modifier.studioSurface].
 */
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    role: SurfaceRole = SurfaceRole.Surface,
    padding: Dp = StudioMetrics.SpaceLg,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(LocalThemeSpec.current.shapes.lg)
    Column(
        modifier = modifier
            .studioSurface(role = role, shape = shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Uppercase/crisp section heading used to structure lists and hubs cleanly. */
@Composable
fun StudioSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalThemeSpec.current.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = StudioMetrics.Space2xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = c.textMuted,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(end = StudioMetrics.SpaceSm),
        )
        trailing?.invoke()
    }
}

enum class StudioButtonVariant { Primary, Secondary, Subtle, Danger }

/**
 * Invariant button primitive.
 * Always reserves >= 48 dp touch target while keeping crisp compact visuals
 * (44 dp standard, 36 dp compact) regardless of active theme.
 */
@Composable
fun StudioButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: StudioButtonVariant = StudioButtonVariant.Secondary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val shape = RoundedCornerShape(spec.shapes.md)
    val visualHeight = if (compact) StudioMetrics.CompactButtonHeight else StudioMetrics.ButtonHeight

    val (role, fg, borderColor) = when {
        !enabled -> Triple(SurfaceRole.Inset, c.textMuted, c.border.copy(alpha = 0.5f))
        variant == StudioButtonVariant.Primary -> Triple(SurfaceRole.Accent, c.onAccent, null)
        variant == StudioButtonVariant.Danger -> Triple(SurfaceRole.Raised, c.danger, c.danger.copy(alpha = 0.45f))
        variant == StudioButtonVariant.Subtle -> Triple(SurfaceRole.High, c.textPrimary, c.border.copy(alpha = 0.6f))
        else -> Triple(SurfaceRole.Raised, c.textPrimary, null)
    }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(visualHeight)
            .studioSurface(
                role = role,
                shape = shape,
                borderWidth = if (variant == StudioButtonVariant.Primary && spec.surfaceStyle == SurfaceStyle.Flat) {
                    0.dp
                } else {
                    StudioMetrics.Hairline
                },
                overrideBorderColor = borderColor,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = StudioMetrics.SpaceMd),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(StudioMetrics.IconSm),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Compact status / count pill using tabular numerals. */
@Composable
fun StudioBadge(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    accentColor: Color? = null,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val tint = accentColor ?: c.accent
    val fg = if (highlighted || accentColor != null) tint else c.textSecondary
    val bgRole = if (highlighted || accentColor != null) SurfaceRole.AccentSoft else SurfaceRole.High

    Box(
        modifier = modifier
            .studioSurface(
                role = bgRole,
                shape = RoundedCornerShape(spec.shapes.sm),
                borderWidth = StudioMetrics.Hairline,
                overrideBaseColor = accentColor?.copy(alpha = 0.16f),
                overrideBorderColor = if (highlighted || accentColor != null) tint.copy(alpha = 0.42f) else c.border,
            )
            .padding(horizontal = StudioMetrics.SpaceSm, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            ),
            color = fg,
            maxLines = 1,
        )
    }
}

/** Standardized clickable row used across lists, hubs, and menus. */
@Composable
fun StudioListRow(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    badge: String? = null,
    badgeHighlighted: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = StudioMetrics.ListRowMinHeight)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = StudioMetrics.SpaceLg, vertical = StudioMetrics.SpaceMd),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
    ) {
        if (leadingIcon != null) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .studioSurface(
                        role = if (badgeHighlighted) SurfaceRole.AccentSoft else SurfaceRole.High,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (badgeHighlighted) c.accent else c.textSecondary,
                    modifier = Modifier.size(StudioMetrics.IconSm),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badge != null) {
            StudioBadge(text = badge, highlighted = badgeHighlighted)
        }
        trailing?.invoke()
    }
}

/** Single invariant segmented control backed strictly by [studioSurface]. */
@Composable
fun <T> StudioSegmentedControl(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    recommended: T? = null,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val outerShape = RoundedCornerShape(spec.shapes.md)
    val innerShape = RoundedCornerShape((spec.shapes.md - 2.dp).coerceAtLeast(0.dp))

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .height(StudioMetrics.SegmentedHeight)
            .studioSurface(role = SurfaceRole.Inset, shape = outerShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEach { (id, label) ->
            val isSelected = id == selected
            val isRecommended = recommended != null && id == recommended
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (isSelected) {
                            Modifier.studioSurface(
                                role = if (spec.isGlass) SurfaceRole.AccentSoft else SurfaceRole.High,
                                shape = innerShape,
                                borderWidth = StudioMetrics.Hairline,
                            )
                        } else {
                            Modifier.clip(innerShape)
                        }
                    )
                    .clickable { onSelect(id) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (isSelected) c.accent else c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = StudioMetrics.SpaceXs),
                )
                if (isRecommended) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Recommended for this device",
                        tint = c.warning,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 2.dp, end = 2.dp)
                            .size(10.dp),
                    )
                }
            }
        }
    }
}

/** Clean, helpful empty state shared across lists and drills. */
@Composable
fun StudioEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(StudioMetrics.SpaceXl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .studioSurface(
                    role = SurfaceRole.Raised,
                    shape = RoundedCornerShape(spec.shapes.md),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(StudioMetrics.IconLg),
            )
        }
        Spacer(Modifier.height(StudioMetrics.Space2xs))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = c.textPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(StudioMetrics.SpaceXs))
            StudioButton(
                label = actionLabel,
                onClick = onAction,
                variant = StudioButtonVariant.Primary,
            )
        }
    }
}
