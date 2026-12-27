package com.chesscoach.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.SurfaceStyle
import com.chesscoach.app.ui.theme.studioSurface

/**
 * Clean single-line segmented control driven purely by [studioSurface] & [LocalThemeSpec].
 */
@Composable
fun <T> SegmentedControl(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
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
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (isSelected) {
                            Modifier.studioSurface(
                                role = if (spec.surfaceStyle is SurfaceStyle.FrostedGlass) SurfaceRole.AccentSoft else SurfaceRole.High,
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
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) c.accent else c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** Stacked full-width action row for dialogs and menus (driven purely by [studioSurface]). */
@Composable
fun StackedChoiceRow(
    title: String,
    subtitle: String = "",
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val shape = RoundedCornerShape(spec.shapes.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .studioSurface(
                role = if (highlighted) SurfaceRole.AccentSoft else SurfaceRole.High,
                shape = shape,
                borderWidth = StudioMetrics.Hairline,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) c.accent else c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                fontSize = 12.sp,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Compact single-line action chip button used inside toolbars with >= 48 dp touch target. */
@Composable
fun CompactActionButton(
    label: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val shape = RoundedCornerShape(spec.shapes.md)
    val fg = when {
        !enabled -> c.textMuted
        primary -> c.onAccent
        else -> c.textPrimary
    }
    val role = when {
        !enabled -> SurfaceRole.Inset
        primary -> SurfaceRole.Accent
        else -> SurfaceRole.Raised
    }
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(StudioMetrics.CompactButtonHeight)
            .studioSurface(
                role = role,
                shape = shape,
                borderWidth = if (primary && enabled && spec.surfaceStyle == SurfaceStyle.Flat) {
                    0.dp
                } else {
                    StudioMetrics.Hairline
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
