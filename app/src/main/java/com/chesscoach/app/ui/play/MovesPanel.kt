package com.chesscoach.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.PvStepDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.SideLineRowDto
import com.chesscoach.app.nativebridge.TermDto
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.normalizeSentenceSpacing
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioSectionHeader
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.moveClassColor
import com.chesscoach.app.ui.theme.parseHexColor
import com.chesscoach.app.ui.theme.studioSurface
import kotlin.math.abs
import kotlin.math.roundToInt


@Composable
fun MovesPanel(
    snap: SessionSnapshot,
    onGoToPly: (Int) -> Unit,
    onGoToNode: (Int) -> Unit = {},
    onReturnToGame: () -> Unit = {},
    onDeleteVariation: () -> Unit = {},
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val displayMoves = if (snap.mainMoves.isNotEmpty()) snap.mainMoves else snap.moves
    val sideLinesByPly = remember(snap.sideLines) { snap.sideLines.groupBy { it.afterPly } }

    if (displayMoves.isEmpty() && snap.sideLines.isEmpty()) {
        StudioEmptyState(
            icon = Icons.AutoMirrored.Outlined.ListAlt,
            title = "No moves yet",
            description = "Moves and the evaluation graph will appear here as you play or import a game.",
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        if (snap.inVariation) {
            StudioCard(role = SurfaceRole.AccentSoft, padding = StudioMetrics.SpaceSm) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SubdirectoryArrowRight,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (snap.branchPointPly >= 0) {
                            "Exploring variation (from move ${snap.branchPointPly / 2 + 1})"
                        } else {
                            "Exploring variation"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (snap.evalGraph.size >= 2) {
            StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceSm) {
                EvalGraph(
                    evalGraph = snap.evalGraph,
                    moves = snap.moves,
                    cursor = snap.cursor,
                    onPickPly = onGoToPly,
                )
            }
        }

        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceXs) {
            sideLinesByPly[0]?.forEach { sl ->
                SideLineRowItem(row = sl, onGoToNode = onGoToNode)
            }
            displayMoves.chunked(2).forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${idx + 1}.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.textMuted,
                        modifier = Modifier
                            .width(30.dp)
                            .padding(start = StudioMetrics.SpaceXs),
                    )
                    row.forEach { m: MoveItemDto ->
                        val isCur = if (snap.hasSideLines && m.nodeId >= 0) {
                            snap.activeNodeId == m.nodeId
                        } else {
                            snap.cursor == m.ply + 1
                        }
                        val isHighlightedCls = isFlaggedCls(m.cls) || m.cls == "Brilliant" || m.cls == "Great" || m.cls == "Tricky"
                        val col = if (m.reviewed && isHighlightedCls) moveClassColor(m.cls, m.color) else c.textPrimary
                        val shape = RoundedCornerShape(spec.shapes.sm)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .heightIn(min = 38.dp)
                                .clip(shape)
                                .then(
                                    if (isCur) {
                                        Modifier.studioSurface(role = SurfaceRole.AccentSoft, shape = shape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable {
                                    if (snap.hasSideLines && m.nodeId >= 0) onGoToNode(m.nodeId)
                                    else onGoToPly(m.ply + 1)
                                }
                                .padding(horizontal = StudioMetrics.SpaceSm, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                m.san,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (isCur) c.accent else col,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (m.symbol.isNotBlank()) {
                                Text(
                                    m.symbol,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = col,
                                )
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                row.forEach { m ->
                    sideLinesByPly[m.ply + 1]?.forEach { sl ->
                        SideLineRowItem(row = sl, onGoToNode = onGoToNode)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SideLineRowItem(
    row: SideLineRowDto,
    onGoToNode: (Int) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val indentDp = ((row.depth.coerceAtMost(3) * 14) + 12).dp
    val shape = RoundedCornerShape(spec.shapes.sm)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = indentDp, end = StudioMetrics.SpaceXs, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.SubdirectoryArrowRight,
            contentDescription = "Variation",
            tint = c.textMuted,
            modifier = Modifier
                .padding(top = 14.dp)
                .size(14.dp),
        )
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            row.moves.forEach { mv ->
                val isHighlightedCls = isFlaggedCls(mv.cls) || mv.cls == "Brilliant" || mv.cls == "Great" || mv.cls == "Tricky"
                val textCol = when {
                    mv.isActive -> c.accent
                    mv.reviewed && isHighlightedCls -> moveClassColor(mv.cls, mv.color)
                    else -> c.textSecondary
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(shape)
                        .background(if (mv.isActive) c.accentSoft else c.inset)
                        .border(
                            StudioMetrics.Hairline,
                            if (mv.isActive) c.accent.copy(alpha = 0.55f) else c.border.copy(alpha = 0.6f),
                            shape,
                        )
                        .clickable { onGoToNode(mv.nodeId) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("variation_move_${mv.nodeId}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        mv.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = if (mv.isActive) FontWeight.Bold else FontWeight.Normal,
                        ),
                        color = textCol,
                    )
                    if (mv.symbol.isNotBlank()) {
                        Text(
                            mv.symbol,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = textCol,
                        )
                    }
                }
            }
        }
    }
}

