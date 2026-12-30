package com.chesscoach.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.state.PlayPanelTab
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

@Composable
internal fun PlayReviewTopBar(
    state: PlayReviewUiState,
    subtitle: String,
    actions: PlayReviewActions,
    onOpenModeSheet: () -> Unit,
    onRequestResign: () -> Unit,
    onRequestDeleteActive: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val snap = state.snapshot
    var showMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp)
            .statusBarsPadding()
            .clipToBounds(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StudioMetrics.TopBarHeight)
                .padding(horizontal = StudioMetrics.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = actions::onBack,
                modifier = Modifier.testTag("play_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Home",
                    tint = c.textPrimary,
                    modifier = Modifier.size(StudioMetrics.IconMd),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(spec.shapes.sm))
                    .clickable { actions.onOpenGamesSheet(true) }
                    .padding(horizontal = StudioMetrics.SpaceXs, vertical = 4.dp)
                    .testTag("play_games_title_button"),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = snap.gameTitle.ifBlank { "Analysis" },
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        state.opponentError != null -> c.danger
                        state.customMoveForEngine -> c.accent
                        else -> c.textMuted
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenModeSheet)
                    .testTag("mode_switch_chip"),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(spec.shapes.xl))
                        .background(if (snap.hasEngineSide) c.accentSoft else c.inset)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = modeBadgeLabel(snap),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (snap.hasEngineSide) c.accent else c.textSecondary,
                        maxLines = 1,
                    )
                }
            }
            StudioIconButton(
                onClick = { actions.onOpenNewGameSheet(true) },
                contentDescription = "New game",
                icon = Icons.Default.Add,
                highlighted = true,
                modifier = Modifier.testTag("play_new_game_button"),
            )
            Box {
                StudioIconButton(
                    onClick = { showMenu = true },
                    contentDescription = "Game menu",
                    icon = Icons.Default.MoreVert,
                    modifier = Modifier.testTag("play_menu_button"),
                )
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false },
                    containerColor = c.surfaceRaised,
                ) {
                    DropdownMenuItem(
                        text = { Text("Change mode / players", color = c.textPrimary) },
                        onClick = { showMenu = false; onOpenModeSheet() },
                        modifier = Modifier.testTag("menu_change_mode"),
                    )
                    DropdownMenuItem(
                        text = { Text("Example games", color = c.textPrimary) },
                        onClick = { showMenu = false; actions.onOpenExampleGames() },
                        modifier = Modifier.testTag("menu_example_games"),
                    )
                    StudioDivider()
                    DropdownMenuItem(
                        text = { Text("Save PGN", color = c.textPrimary) },
                        onClick = { showMenu = false; actions.onSavePgn(false) },
                    )
                    DropdownMenuItem(
                        text = { Text("Export annotated PGN", color = c.textPrimary) },
                        onClick = { showMenu = false; actions.onSavePgn(true) },
                    )
                    DropdownMenuItem(
                        text = { Text("Share PGN", color = c.textPrimary) },
                        onClick = { showMenu = false; actions.onSharePgn() },
                    )
                    DropdownMenuItem(
                        text = { Text("Copy FEN", color = c.textPrimary) },
                        onClick = { showMenu = false; actions.onCopyFen() },
                        modifier = Modifier.testTag("menu_copy_fen"),
                    )
                    DropdownMenuItem(
                        text = { Text("Copy PGN", color = c.textPrimary) },
                        onClick = { showMenu = false; actions.onCopyPgn() },
                        modifier = Modifier.testTag("menu_copy_pgn"),
                    )
                    if (state.unfinishedPlay) {
                        StudioDivider()
                        DropdownMenuItem(
                            text = { Text("Resign", color = c.danger) },
                            onClick = { showMenu = false; onRequestResign() },
                        )
                    }
                    StudioDivider()
                    DropdownMenuItem(
                        text = { Text("Delete game", color = c.danger) },
                        onClick = { showMenu = false; onRequestDeleteActive() },
                    )
                }
            }
            StudioIconButton(
                onClick = actions::onOpenSettings,
                contentDescription = "Settings",
                icon = Icons.Outlined.Settings,
                modifier = Modifier.testTag("play_settings_button"),
            )
        }
        StudioDivider()
    }
}

@Composable
internal fun PlayStatusBanners(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val ambient = LocalMotionPreferences.current.ambientAnimationsEnabled

    // Floating re-review bubble when saved review settings differ from current settings.
    AnimatedVisibility(
        visible = state.reviewSettingsMismatch != null && state.reviewProgress == null,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        val reason = state.reviewSettingsMismatch ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(
                        role = SurfaceRole.Raised,
                        shape = RoundedCornerShape(spec.shapes.xl),
                        borderWidth = StudioMetrics.Hairline,
                        overrideBaseColor = c.warningSoft,
                        overrideBorderColor = c.warning.copy(alpha = 0.45f),
                    )
                    .padding(start = StudioMetrics.SpaceSm, end = StudioMetrics.Space2xs, top = 4.dp, bottom = 4.dp)
                    .testTag("rereview_bubble"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = c.warning,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Re-review recommended",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                StudioButton(
                    label = "Re-review",
                    variant = StudioButtonVariant.Primary,
                    compact = true,
                    onClick = actions::onReReviewGame,
                    modifier = Modifier.testTag("rereview_bubble_button"),
                )
                IconButton(
                    onClick = actions::onDismissReviewMismatch,
                    modifier = Modifier.testTag("rereview_bubble_dismiss"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss re-review reminder",
                        tint = c.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }

    // Compact live progress strip during streaming review; tapping jumps to the live summary.
    state.reviewProgress?.let { (cur, total) ->
        val pulseAlpha = if (ambient) {
            val inf = rememberInfiniteTransition(label = "reviewLiveDot")
            val a by inf.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
                label = "reviewLiveDotAlpha",
            )
            a
        } else {
            1f
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .studioSurface(role = SurfaceRole.Raised, shape = RectangleShape, borderWidth = 0.dp)
                .clickable { actions.onSelectPanelTab(PlayPanelTab.SUMMARY) }
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs)
                .testTag("live_review_banner"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(c.accent),
                    )
                    Text(
                        text = if (state.panelTab == PlayPanelTab.SUMMARY) {
                            "Analyzing live · inspect finished moves now"
                        } else {
                            "Analyzing live · tap for running summary"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    "$cur / $total",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                    color = c.accent,
                )
            }
            LinearProgressIndicator(
                progress = { if (total > 0) cur.toFloat() / total.toFloat() else 0f },
                color = c.accent,
                trackColor = c.inset,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
            )
        }
        StudioDivider()
    }

    state.engineError?.let { err ->
        StudioCard(
            role = SurfaceRole.Raised,
            padding = StudioMetrics.SpaceSm,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.danger,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = StudioMetrics.SpaceSm),
                )
                StudioButton(label = "Retry", compact = true, onClick = actions::onRetryEngines)
            }
        }
    }

    if (state.engineThinking && state.reviewProgress == null && ambient) {
        LinearProgressIndicator(
            color = c.accent,
            trackColor = c.inset,
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
        )
    }

    if (state.opponentError != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.Space2xs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = state.opponentError,
                style = MaterialTheme.typography.labelSmall,
                color = c.danger,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StudioButton(
                label = "Retry",
                variant = StudioButtonVariant.Primary,
                compact = true,
                onClick = actions::onRetryOpponentMove,
            )
        }
    }
}
