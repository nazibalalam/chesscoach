package com.chesscoach.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.coachGlassSurface

/**
 * Clean single-line segmented control shared across Play, Train, Quiz, and Settings.
 * Eliminates inconsistent Button/OutlinedButton/FilterChip mixes.
 */
@Composable
fun <T> SegmentedControl(
    items: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val outerShape = RoundedCornerShape(CoachDimens.RadiusMd)
    val innerShape = RoundedCornerShape(CoachDimens.RadiusMd - 3.dp)
    val isGlass = CoachColors.isGlass
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(CoachDimens.SegmentedHeight)
            .coachGlassSurface(shape = outerShape, baseColor = CoachColors.SurfaceElevated, borderWidth = 1.dp)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items.forEach { (id, label) ->
            val isSelected = id == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (isSelected) {
                            Modifier.coachGlassSurface(
                                shape = innerShape,
                                baseColor = if (isGlass) CoachColors.AccentSoft else CoachColors.Surface,
                                borderWidth = 1.dp
                            )
                        } else {
                            Modifier
                                .clip(innerShape)
                                .background(Color.Transparent)
                        }
                    )
                    .clickable { onSelect(id) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isSelected) CoachColors.Accent else CoachColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

/** Stacked full-width action row for dialogs and menus (prevents cramped horizontal text overlap). */
@Composable
fun StackedChoiceRow(
    title: String,
    subtitle: String = "",
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(CoachDimens.RadiusMd)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .coachGlassSurface(
                shape = shape,
                baseColor = if (highlighted) CoachColors.AccentSoft else CoachColors.SurfaceHigh,
                borderWidth = if (CoachColors.isGlass) 0.75.dp else 0.dp
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (highlighted) CoachColors.Accent else CoachColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                fontSize = 12.sp,
                color = CoachColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Compact single-line action chip button used inside toolbars without Material min-width sprawl. */
@Composable
fun CompactActionButton(
    label: String,
    primary: Boolean = false,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(CoachDimens.RadiusMd)
    val isGlass = CoachColors.isGlass
    val fg = when {
        !enabled -> CoachColors.TextMuted
        primary -> CoachColors.OnAccent
        else -> CoachColors.TextPrimary
    }
    val boxModifier = when {
        primary && enabled && isGlass -> modifier
            .height(36.dp)
            .clip(shape)
            .background(CoachColors.Accent)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
        primary && enabled -> modifier
            .height(36.dp)
            .clip(shape)
            .background(CoachColors.Accent)
        else -> modifier
            .height(36.dp)
            .coachGlassSurface(shape = shape, baseColor = CoachColors.SurfaceElevated, borderWidth = 1.dp)
    }
    Box(
        modifier = boxModifier
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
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
