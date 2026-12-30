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
fun SummaryPanel(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val snap = state.snapshot
    val summary = state.summary
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        if (summary?.hasAnyReview == true) {
            SummaryContent(state = state, actions = actions)
        } else {
            StudioEmptyState(
                icon = Icons.Outlined.Analytics,
                title = "No game summary yet",
                description = if (snap.totalPlies == 0) {
                    "Play a game or import a PGN, then run Review game to see accuracy scores and key moments."
                } else {
                    "Run Review game to unlock accuracy scores, key moments, and study recommendations."
                },
                actionLabel = if (snap.totalPlies > 0) "Review game" else null,
                onAction = if (snap.totalPlies > 0) actions::onRunFullReview else null,
            )
        }
    }
}


@Composable
internal fun SummaryContent(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val summary = state.summary ?: return

    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
        Text("Game summary", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        if (summary.resultText.isNotBlank()) {
            Text(
                summary.resultText,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = StudioMetrics.SpaceSm)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            StudioButton(
                label = "Guided review",
                variant = StudioButtonVariant.Primary,
                compact = true,
                onClick = actions::onStartGuidedReview,
            )
            if (state.gameMistakeCount > 0) {
                StudioButton(
                    label = "Practise (${state.gameMistakeCount})",
                    variant = StudioButtonVariant.Secondary,
                    compact = true,
                    onClick = actions::onPractiseMistakes,
                )
            }
        }
    }

    state.focusOutcomeText?.let { outcome ->
        val kept = state.focusBrokenMoves.isEmpty()
        StudioCard(
            role = if (kept) SurfaceRole.AccentSoft else SurfaceRole.Raised,
            padding = StudioMetrics.SpaceMd,
        ) {
            Text(
                outcome,
                style = MaterialTheme.typography.labelLarge,
                color = if (kept) c.accent else c.warning,
            )
            if (!kept) {
                Row(
                    modifier = Modifier
                        .padding(top = StudioMetrics.SpaceSm)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    state.focusBrokenMoves.forEach { m ->
                        StudioButton(
                            label = moveLabelForPly(m.ply, m.san),
                            compact = true,
                            onClick = { actions.onGoToPly(m.ply + 1) },
                        )
                    }
                }
            }
        }
    }

    val countLabels = remember {
        listOf(
            "Brilliant", "Great", "Best", "Excellent", "Good",
            "Book", "Inaccuracy", "Mistake", "Blunder",
            "Forced", "Miss", "Tricky",
        )
    }
    summary.sides.forEach { sd ->
        StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    sd.playerName,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = StudioMetrics.SpaceXs),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sd.avgCpLoss > 0) {
                        StudioBadge(text = "${sd.avgCpLoss} cp loss")
                    }
                    StudioBadge(text = "${sd.accuracy.toInt()}% acc", highlighted = true)
                }
            }
            val phases = buildList {
                if (sd.openingAcc >= 0.0) add("Opening ${sd.openingAcc.toInt()}%")
                if (sd.middlegameAcc >= 0.0) add("Middle ${sd.middlegameAcc.toInt()}%")
                if (sd.endgameAcc >= 0.0) add("End ${sd.endgameAcc.toInt()}%")
            }
            if (phases.isNotEmpty()) {
                Text(
                    phases.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                )
            }
            val nonZeroCounts = sd.counts.mapIndexedNotNull { idx, count ->
                val label = countLabels.getOrNull(idx) ?: return@mapIndexedNotNull null
                if (count > 0) Triple(label, count, idx) else null
            }
            if (nonZeroCounts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = StudioMetrics.SpaceXs)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    nonZeroCounts.forEach { (label, count, _) ->
                        StudioBadge(text = "$count $label", accentColor = moveClassColor(label))
                    }
                }
            }
        }
    }

    if (summary.turningPoints.isNotEmpty()) {
        StudioSectionHeader(title = "KEY MOMENTS")
        StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
            summary.turningPoints.take(5).forEachIndexed { i, tp ->
                StudioListRow(
                    title = "${tp.label} · ${tp.cls}",
                    subtitle = tp.summary,
                    badgeHighlighted = isFlaggedCls(tp.cls),
                    onClick = { actions.onGoToPly(tp.ply + 1) },
                )
                if (i < summary.turningPoints.take(5).lastIndex) {
                    com.chesscoach.app.ui.studio.StudioDivider()
                }
            }
        }
    }

    if (summary.recommendations.isNotEmpty()) {
        StudioSectionHeader(title = "RECOMMENDED NEXT")
        StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
            summary.recommendations.forEachIndexed { i, rec ->
                StudioListRow(
                    title = rec.title,
                    subtitle = rec.detail,
                    badgeHighlighted = true,
                    onClick = { actions.onHandleActionLink(rec.action, rec.arg) },
                )
                if (i < summary.recommendations.lastIndex) {
                    com.chesscoach.app.ui.studio.StudioDivider()
                }
            }
        }
    }
}
