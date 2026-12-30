package com.chesscoach.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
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

@Composable
fun SummaryPanel(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val snap = state.snapshot
    val summary = state.summary
    val reviewProgress = state.reviewProgress
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        if (reviewProgress != null) {
            LiveRunningSummaryHeader(
                current = reviewProgress.first,
                total = reviewProgress.second,
                hasFirstMove = summary?.hasAnyReview == true,
            )
        }
        when {
            summary?.hasAnyReview == true -> SummaryContent(state = state, actions = actions)
            reviewProgress != null -> {
                StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
                    Text(
                        text = "Inspecting the opening moves…",
                        style = MaterialTheme.typography.titleSmall,
                        color = LocalThemeSpec.current.colors.textPrimary,
                    )
                    Text(
                        text = "Live accuracy, move ratings, and turning points will pop in here as each move finishes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalThemeSpec.current.colors.textSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            else -> {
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
}

@Composable
private fun LiveRunningSummaryHeader(
    current: Int,
    total: Int,
    hasFirstMove: Boolean,
) {
    val c = LocalThemeSpec.current.colors
    val ambient = LocalMotionPreferences.current.ambientAnimationsEnabled
    val pulseAlpha = if (ambient) {
        val inf = rememberInfiniteTransition(label = "cookingDot")
        val a by inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "cookingDotAlpha",
        )
        a
    } else {
        1f
    }

    StudioCard(
        role = SurfaceRole.AccentSoft,
        padding = StudioMetrics.SpaceMd,
        modifier = Modifier.testTag("live_running_summary_card"),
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
                    text = if (hasFirstMove) "Live review in progress" else "Starting review…",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "$current / $total",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                color = c.accent,
            )
        }
        LinearProgressIndicator(
            progress = { if (total > 0) current.toFloat() / total.toFloat() else 0f },
            color = c.accent,
            trackColor = c.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = StudioMetrics.SpaceXs)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
        Text(
            text = "Finished moves are already unlocked — tap any key moment or step the board right now.",
            style = MaterialTheme.typography.labelSmall,
            color = c.textSecondary,
            modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
        )
    }
}

@Composable
internal fun SummaryContent(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val summary = state.summary ?: return
    val isLive = state.reviewProgress != null

    if (!isLive) {
        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
            Text(
                text = if (state.snapshot.inVariation) "Variation summary" else "Game summary",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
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
                    StudioBadge(
                        text = if (isLive) "${sd.accuracy.toInt()}% so far" else "${sd.accuracy.toInt()}% acc",
                        highlighted = true,
                    )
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

    AnimatedVisibility(visible = summary.turningPoints.isNotEmpty(), enter = fadeIn()) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            StudioSectionHeader(title = if (isLive) "KEY MOMENTS SO FAR" else "KEY MOMENTS")
            StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                val moments = summary.turningPoints.take(5)
                moments.forEachIndexed { i, tp ->
                    StudioListRow(
                        title = "${tp.label} · ${tp.cls}",
                        subtitle = tp.summary,
                        badgeHighlighted = isFlaggedCls(tp.cls),
                        onClick = { actions.onGoToPly(tp.ply + 1) },
                    )
                    if (i < moments.lastIndex) {
                        StudioDivider()
                    }
                }
            }
        }
    }

    if (!isLive && summary.recommendations.isNotEmpty()) {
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
                    StudioDivider()
                }
            }
        }
    }
}
