package com.chesscoach.app.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioBackdrop
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

/**
 * Standardized full-screen shell for every destination.
 *
 * Paints the active [StudioBackdrop] once, anchors an invariant 56 dp
 * [StudioTopBar], applies edge-to-edge safe-area insets cleanly, and never
 * renders a persistent bottom bar.
 */
@Composable
fun StudioScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    applyNavBarsPadding: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val horizontalInsets = WindowInsets.navigationBars
        .union(WindowInsets.displayCutout)
        .only(WindowInsetsSides.Horizontal)
    val bottomInsets = WindowInsets.navigationBars
        .union(WindowInsets.ime)
        .only(WindowInsetsSides.Bottom)

    Box(modifier = modifier.fillMaxSize()) {
        StudioBackdrop(modifier = Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(horizontalInsets),
        ) {
            topBar?.invoke()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (applyNavBarsPadding && bottomBar == null) {
                            Modifier.windowInsetsPadding(bottomInsets)
                        } else {
                            Modifier
                        }
                    )
                    .clipToBounds(),
                content = content,
            )
            bottomBar?.let { bar ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioSurface(
                            role = SurfaceRole.Surface,
                            shape = RectangleShape,
                            borderWidth = 0.dp,
                        )
                        .windowInsetsPadding(bottomInsets),
                ) {
                    bar()
                }
            }
        }
    }
}

/**
 * Invariant 56 dp top bar shared by Home and all full-screen destinations.
 * Every icon action reserves at least 48 x 48 dp touch target.
 */
@Composable
fun StudioTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backTestTag: String = "studio_back_button",
    showDivider: Boolean = true,
    transparent: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val barModifier = if (transparent) {
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .clipToBounds()
    } else {
        Modifier
            .fillMaxWidth()
            .studioSurface(
                role = SurfaceRole.Surface,
                shape = RectangleShape,
                borderWidth = 0.dp,
            )
            .statusBarsPadding()
            .clipToBounds()
    }

    Column(modifier = barModifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StudioMetrics.TopBarHeight)
                .padding(
                    start = if (onBack != null) StudioMetrics.SpaceXs else StudioMetrics.SpaceLg,
                    end = StudioMetrics.SpaceXs,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag(backTestTag),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = c.textPrimary,
                        modifier = Modifier.size(StudioMetrics.IconMd),
                    )
                }
                Spacer(Modifier.width(StudioMetrics.Space2xs))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = StudioMetrics.Hairline,
                color = c.border.copy(alpha = if (spec.isGlass) 0.55f else 1f),
            )
        }
    }
}

/** Standard hairline divider respecting active theme border polarity. */
@Composable
fun StudioDivider(modifier: Modifier = Modifier) {
    val spec = LocalThemeSpec.current
    HorizontalDivider(
        modifier = modifier,
        thickness = StudioMetrics.Hairline,
        color = spec.colors.border.copy(alpha = if (spec.isGlass) 0.5f else 1f),
    )
}

/** Standard icon button ensuring 48 dp touch target while keeping inner icon crisp. */
@Composable
fun StudioIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentDescription: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    highlighted: Boolean = false,
) {
    val c = LocalThemeSpec.current.colors
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.then(
            if (highlighted) {
                Modifier.studioSurface(
                    role = SurfaceRole.AccentSoft,
                    shape = RoundedCornerShape(LocalThemeSpec.current.shapes.sm),
                    borderWidth = StudioMetrics.Hairline,
                )
            } else {
                Modifier
            }
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = when {
                !enabled -> c.textMuted.copy(alpha = 0.45f)
                highlighted -> c.accent
                else -> c.textSecondary
            },
            modifier = Modifier.size(StudioMetrics.IconMd),
        )
    }
}
