package com.chesscoach.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.components.MiniBoardPreview
import com.chesscoach.app.ui.components.MiniPieceSetPreview
import com.chesscoach.app.ui.components.PieceSet
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.ThemeSpec
import com.chesscoach.app.ui.theme.studioSurface

@Composable
internal fun AppearanceSettingsCard(
    activeThemeId: String,
    currentAccent: AccentOption,
    currentBoard: BoardPalette,
    currentPieceSet: PieceSet,
    allThemeSpecs: List<ThemeSpec>,
    expanded: Boolean,
    onToggle: () -> Unit,
    onSelectTheme: (String, String) -> Unit,
    onSelectAccent: (String) -> Unit,
    onSelectBoard: (String) -> Unit,
    onUpdateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors

    CollapsibleSettingsCard(
        title = "Appearance & Pieces",
        summary = "${spec.label} · ${currentPieceSet.label} · ${currentBoard.label}",
        icon = Icons.Outlined.Palette,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "settings_appearance_header",
    ) {
        Text("Piece set", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
            PieceSet.allowed.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    pair.forEach { ps ->
                        val selected = ps == currentPieceSet
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 68.dp)
                                .studioSurface(
                                    role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                    shape = RoundedCornerShape(spec.shapes.md),
                                    borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                    overrideBorderColor = if (selected) c.accent else c.border,
                                )
                                .clickable { onUpdateSettings { s -> s.copy(pieceSet = ps.id) } }
                                .padding(StudioMetrics.SpaceSm)
                                .testTag("piece_set_tile_${ps.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                        ) {
                            MiniPieceSetPreview(pieceSet = ps, palette = currentBoard, modifier = Modifier.size(48.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    ps.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) c.accent else c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    ps.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        StudioDivider()
        Spacer(Modifier.height(StudioMetrics.SpaceXs))

        Text("Theme skin", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
            allThemeSpecs.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    pair.forEach { previewSpec ->
                        ThemePreviewTile(
                            preview = previewSpec,
                            selected = previewSpec.id == activeThemeId,
                            onClick = { onSelectTheme(previewSpec.id, previewSpec.defaultAccentId) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_tile_${previewSpec.id}"),
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        if (spec.supportsCustomAccent) {
            Spacer(Modifier.height(StudioMetrics.SpaceXs))
            Text("Accent color", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                AccentOption.allowed.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        rowItems.forEach { acc ->
                            val selected = acc == currentAccent
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .studioSurface(
                                        role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                        shape = RoundedCornerShape(spec.shapes.md),
                                        borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                        overrideBorderColor = if (selected) acc.color else c.border,
                                    )
                                    .clickable { onSelectAccent(acc.id) }
                                    .padding(vertical = StudioMetrics.SpaceSm, horizontal = StudioMetrics.SpaceXs)
                                    .testTag("accent_tile_${acc.id}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(acc.color)
                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    acc.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = if (selected) c.textPrimary else c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }

        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Text("Board skin", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
            BoardPalette.allowed.chunked(3).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    rowItems.forEach { board ->
                        val selected = board == currentBoard
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 72.dp)
                                .studioSurface(
                                    role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                    shape = RoundedCornerShape(spec.shapes.md),
                                    borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                    overrideBorderColor = if (selected) c.accent else c.border,
                                )
                                .clickable { onSelectBoard(board.id) }
                                .padding(StudioMetrics.SpaceSm)
                                .testTag("board_tile_${board.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            MiniBoardPreview(palette = board, modifier = Modifier.size(38.dp))
                            Spacer(Modifier.height(StudioMetrics.SpaceXs))
                            Text(
                                board.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (selected) c.accent else c.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}
