package com.chesscoach.app.ui.play

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole

@Composable
internal fun CoachOverlayHeader(
    title: String,
    titleColor: Color,
    badgeText: String? = null,
    badgeHighlighted: Boolean = false,
    onClose: () -> Unit,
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!badgeText.isNullOrBlank()) {
                StudioBadge(text = badgeText, highlighted = badgeHighlighted)
            }
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("coach_overlay_close_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = LocalThemeSpec.current.colors.textSecondary,
                modifier = Modifier.size(StudioMetrics.IconMd),
            )
        }
    }
}

@Composable
fun CoachPanel(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val snap = state.snapshot
    val review = snap.review

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        when {
            state.hint != null -> {
                val hint = state.hint
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    CoachOverlayHeader(
                        title = "Hint: ${hint.san.ifBlank { "Suggested idea" }}",
                        titleColor = c.accent,
                        badgeText = hint.evalText.ifBlank { "Coach" },
                        badgeHighlighted = true,
                        onClose = actions::onDismissCoachOverlay,
                    )
                    if (hint.reason.isNotBlank()) {
                        Text(
                            hint.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                            modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                        )
                    }
                    if (hint.line.isNotBlank()) {
                        Text(
                            hint.line,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = c.textSecondary,
                            modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                        )
                    }
                }
            }

            state.posAnalysis != null -> {
                val pa = state.posAnalysis
                CoachOverlayHeader(
                    title = "Top 3 moves",
                    titleColor = c.textPrimary,
                    badgeText = pa.evalText,
                    badgeHighlighted = true,
                    onClose = actions::onDismissCoachOverlay,
                )
                if (pa.words.isNotBlank()) {
                    Text(pa.words, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                if (pa.pressureWhite.isNotEmpty() || pa.pressureBlack.isNotEmpty()) {
                    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceSm) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (pa.pressureWhite.isNotEmpty()) {
                                Text(
                                    "White targets: ${pa.pressureWhite.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                            }
                            if (pa.pressureBlack.isNotEmpty()) {
                                Text(
                                    "Black targets: ${pa.pressureBlack.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }
                }
                pa.lines.take(3).forEachIndexed { idx, ln ->
                    val canPreview = pa.fen.isNotBlank() && ln.pvUcis.isNotEmpty()
                    StudioCard(
                        role = SurfaceRole.Raised,
                        padding = StudioMetrics.SpaceMd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canPreview) {
                                    Modifier.clickable {
                                        actions.onStartPreviewLine(pa.fen, ln.pvUcis, 1)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("top_move_card_$idx"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = StudioMetrics.SpaceXs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            ) {
                                if (canPreview) {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = "Preview moves",
                                        tint = c.accent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    "${idx + 1}. ${ln.san}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StudioBadge(text = ln.evalText)
                        }
                        if (ln.idea.isNotBlank()) {
                            Text(
                                ln.idea,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textPrimary,
                                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                            )
                        }
                        if (ln.pvText.isNotBlank()) {
                            Text(
                                ln.pvText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = c.textMuted,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            state.threatsHtml != null -> {
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    CoachOverlayHeader(
                        title = "Threats",
                        titleColor = c.warning,
                        onClose = actions::onDismissCoachOverlay,
                    )
                    Text(
                        simpleHtmlToAnnotated(state.threatsHtml),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary,
                        modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                    )
                }
            }

            snap.previewing -> {
                StudioEmptyState(
                    icon = Icons.Outlined.PlayArrow,
                    title = "Previewing moves",
                    description = "Step ${snap.previewIdx} of ${snap.previewMoves.size}. Use Back, Next, or Done below the board to return to the game.",
                    actionLabel = "Done",
                    onAction = actions::onEndPreview,
                )
            }

            review != null -> {
                MoveReviewContent(
                    review = review,
                    actions = actions,
                )
            }

            snap.oppWarnings.isNotEmpty() || snap.oppOpportunity.isNotBlank() -> {
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    snap.oppWarnings.forEach { w ->
                        Text(
                            w,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.warning,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (snap.oppOpportunity.isNotBlank()) {
                        Text(
                            snap.oppOpportunity,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.accent,
                            modifier = Modifier.padding(top = if (snap.oppWarnings.isNotEmpty()) StudioMetrics.SpaceXs else 0.dp),
                        )
                    }
                }
            }

            else -> {
                val rp = state.reviewProgress
                StudioEmptyState(
                    icon = Icons.Outlined.AutoAwesome,
                    title = when {
                        rp != null -> "Queued for review…"
                        snap.totalPlies == 0 -> "Ready to play"
                        else -> "Position unreviewed"
                    },
                    description = when {
                        rp != null -> "Move ${rp.first} of ${rp.second} done. Earlier moves are already ready to inspect while this one finishes."
                        snap.totalPlies == 0 -> "Make a move on the board or start a new game to get real-time coaching."
                        else -> "Run Review game or step through moves to inspect evaluations and explanations."
                    },
                    actionLabel = if (rp == null && snap.totalPlies > 0 && !snap.allReviewed) "Review game" else null,
                    onAction = if (rp == null && snap.totalPlies > 0 && !snap.allReviewed) actions::onRunFullReview else null,
                )
            }
        }
    }
}
