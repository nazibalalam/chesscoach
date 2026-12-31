package com.chesscoach.app.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.navigation.FeatureAction
import com.chesscoach.app.ui.navigation.FeatureEntry
import com.chesscoach.app.ui.navigation.FeatureRegistry
import com.chesscoach.app.ui.navigation.HomeBadgeCounts
import com.chesscoach.app.ui.navigation.QuickActionEntry
import com.chesscoach.app.data.EXAMPLE_GAMES
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSectionHeader
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

/** Immutable state snapshot consumed by [HomeScreen]. */
@Immutable
data class HomeUiState(
    val board: String,
    val flipped: Boolean,
    val lastFrom: Int,
    val lastTo: Int,
    val gameTitle: String,
    val openingName: String,
    val statusText: String,
    val totalPlies: Int,
    val engineElo: Int,
    val themeLabel: String,
    val badges: HomeBadgeCounts,
    val engineThinking: Boolean = false,
)

/** Clean Home Hub with Hero Continue card, declarative Feature Grid, and Quick Start row. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onResumeGame: () -> Unit,
    onNewGame: () -> Unit,
    onImportPgn: () -> Unit,
    onOpenExampleGames: () -> Unit,
    onOpenSettings: () -> Unit,
    onFeatureAction: (FeatureAction) -> Unit,
) {
    val spec = LocalThemeSpec.current

    StudioScaffold(
        topBar = {
            StudioTopBar(
                title = "Chess Coach",
                subtitle = "${state.themeLabel} · Elo ${state.engineElo}",
                transparent = spec.isGlass,
                showDivider = !spec.isGlass,
                actions = {
                    StudioIconButton(
                        onClick = onOpenSettings,
                        contentDescription = "Settings",
                        icon = Icons.Outlined.Settings,
                        modifier = Modifier.testTag("home_settings_button"),
                    )
                },
            )
        },
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = StudioMetrics.MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = StudioMetrics.SpaceLg, vertical = StudioMetrics.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceLg),
            ) {
                // 1. Active Game Hero Card (compact, live mini board, crisp CTAs)
                ActiveGameHeroCard(
                    state = state,
                    onResumeGame = onResumeGame,
                    onNewGame = onNewGame,
                    onImportPgn = onImportPgn,
                )

                // 2. Declarative Feature Hub Grid (2x2 on phones, 4-across on wide windows)
                Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                    StudioSectionHeader(title = "STUDIO")
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= 580.dp
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
                            ) {
                                FeatureRegistry.primaryTiles.forEach { entry ->
                                    FeatureTileCard(
                                        entry = entry,
                                        badges = state.badges,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onFeatureAction(entry.action) },
                                    )
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd)) {
                                FeatureRegistry.primaryTiles.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
                                    ) {
                                        pair.forEach { entry ->
                                            FeatureTileCard(
                                                entry = entry,
                                                badges = state.badges,
                                                modifier = Modifier.weight(1f),
                                                onClick = { onFeatureAction(entry.action) },
                                            )
                                        }
                                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Compact Quick Start Strip
                Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                    StudioSectionHeader(title = "QUICK START")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        FeatureRegistry.quickActions.forEach { action ->
                            QuickActionTile(
                                entry = action,
                                badges = state.badges,
                                modifier = Modifier.weight(1f),
                                onClick = { onFeatureAction(action.action) },
                            )
                        }
                    }
                }

                // 4. Opening Repertoire & Example Games Shelf
                Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                    StudioSectionHeader(title = "OPENINGS & CLASSICS")
                    StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                        StudioListRow(
                            title = "Opening trainer",
                            subtitle = "Branching lines, traps, quizzes & live checks",
                            leadingIcon = Icons.AutoMirrored.Outlined.MenuBook,
                            badge = if (state.badges.repertoireTotal > 0) {
                                "${state.badges.repertoireMastered}/${state.badges.repertoireTotal}"
                            } else null,
                            badgeHighlighted = state.badges.repertoireMastered > 0,
                            onClick = { onFeatureAction(FeatureAction.OpenRepertoire) },
                            modifier = Modifier.testTag("home_repertoire_button"),
                        )
                        com.chesscoach.app.ui.studio.StudioDivider()
                        StudioListRow(
                            title = "Example games",
                            subtitle = "Kasparov's Immortal, Game of the Century & more",
                            leadingIcon = Icons.Outlined.AutoAwesome,
                            badge = "${EXAMPLE_GAMES.size}",
                            badgeHighlighted = true,
                            onClick = onOpenExampleGames,
                            modifier = Modifier.testTag("home_example_games_button"),
                        )
                    }
                }

                Spacer(Modifier.height(StudioMetrics.SpaceSm))
            }
        }
    }
}

@Composable
private fun ActiveGameHeroCard(
    state: HomeUiState,
    onResumeGame: () -> Unit,
    onNewGame: () -> Unit,
    onImportPgn: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val boardShape = RoundedCornerShape(spec.shapes.md)

    StudioCard(
        role = SurfaceRole.Surface,
        padding = StudioMetrics.SpaceLg,
        onClick = onResumeGame,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_hero_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .clip(boardShape)
                    .studioSurface(
                        role = SurfaceRole.Inset,
                        shape = boardShape,
                        borderWidth = StudioMetrics.Hairline,
                    ),
            ) {
                ChessBoardCanvas(
                    board = state.board,
                    flipped = state.flipped,
                    interactive = false,
                    lastFrom = state.lastFrom,
                    lastTo = state.lastTo,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    StudioBadge(
                        text = if (state.totalPlies > 0) "${(state.totalPlies + 1) / 2} moves" else "Ready",
                        highlighted = state.engineThinking,
                    )
                }
                Text(
                    text = state.gameTitle.ifBlank { "Play & Review" },
                    style = MaterialTheme.typography.titleMedium,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.openingName.ifBlank { state.statusText },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.openingName.isNotBlank()) {
                    Text(
                        text = state.statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(StudioMetrics.SpaceMd))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            StudioButton(
                label = if (state.totalPlies > 0) "Resume" else "Play",
                icon = Icons.Outlined.PlayArrow,
                variant = StudioButtonVariant.Primary,
                compact = true,
                onClick = onResumeGame,
                modifier = Modifier
                    .weight(1.2f)
                    .testTag("home_resume_button"),
            )
            StudioButton(
                label = "New",
                icon = Icons.Outlined.Add,
                variant = StudioButtonVariant.Secondary,
                compact = true,
                onClick = onNewGame,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_new_game_button"),
            )
            StudioButton(
                label = "Import",
                icon = Icons.Outlined.UploadFile,
                variant = StudioButtonVariant.Secondary,
                compact = true,
                onClick = onImportPgn,
                modifier = Modifier
                    .weight(1f)
                    .testTag("home_import_button"),
            )
        }
    }
}

@Composable
private fun FeatureTileCard(
    entry: FeatureEntry,
    badges: HomeBadgeCounts,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val (badgeText, badgeHighlight) = entry.badgeProvider(badges)

    StudioCard(
        role = SurfaceRole.Surface,
        padding = StudioMetrics.SpaceMd,
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 104.dp)
            .testTag("home_tile_${entry.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .studioSurface(
                        role = if (badgeHighlight) SurfaceRole.AccentSoft else SurfaceRole.High,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = entry.icon,
                    contentDescription = null,
                    tint = if (badgeHighlight) c.accent else c.textPrimary,
                    modifier = Modifier.size(StudioMetrics.IconSm),
                )
            }
            if (badgeText != null) {
                StudioBadge(text = badgeText, highlighted = badgeHighlight)
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = c.textMuted,
                    modifier = Modifier.size(StudioMetrics.IconXs),
                )
            }
        }

        Spacer(Modifier.height(StudioMetrics.SpaceMd))

        Text(
            text = entry.title,
            style = MaterialTheme.typography.titleSmall,
            color = c.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = entry.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = c.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun QuickActionTile(
    entry: QuickActionEntry,
    badges: HomeBadgeCounts,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val badge = entry.badgeProvider(badges)
    val shape = RoundedCornerShape(spec.shapes.md)

    Column(
        modifier = modifier
            .heightIn(min = 64.dp)
            .studioSurface(role = SurfaceRole.Raised, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = StudioMetrics.SpaceXs, vertical = StudioMetrics.SpaceSm)
            .testTag("home_${entry.id}_button"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = entry.icon,
                contentDescription = entry.label,
                tint = if (badge != null) c.accent else c.textSecondary,
                modifier = Modifier.size(StudioMetrics.IconMd),
            )
        }
        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Text(
            text = if (badge != null) "${entry.label} ($badge)" else entry.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (badge != null) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (badge != null) c.accent else c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
