package com.chesscoach.app.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.state.PlayPanelTab
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics

@Composable
internal fun PlayReviewBottomBar(
    state: PlayReviewUiState,
    askSelectedCategory: Int,
    onSelectAskCategory: (Int) -> Unit,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val snap = state.snapshot

    if (state.panelTab == PlayPanelTab.ASK) {
        AskQuestionTray(
            selectedCategory = askSelectedCategory,
            onSelectCategory = onSelectAskCategory,
            loading = state.askLoading,
            onSend = actions::onAskCoach,
        )
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        StudioDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (state.panelTab) {
                PlayPanelTab.SUMMARY -> {
                    if (!snap.allReviewed && snap.totalPlies > 0) {
                        ActionBubblePill(
                            label = "Review game",
                            highlighted = true,
                            testTag = "bubble_review_game",
                            onClick = actions::onRunFullReview,
                        )
                    }
                    if (state.summary?.hasAnyReview == true) {
                        ActionBubblePill(
                            label = "Guided review",
                            highlighted = snap.allReviewed,
                            testTag = "bubble_guided_review",
                            onClick = actions::onStartGuidedReview,
                        )
                    }
                    if (state.gameMistakeCount > 0) {
                        ActionBubblePill(
                            label = "Practice mistakes (${state.gameMistakeCount})",
                            testTag = "bubble_practice_mistakes",
                            onClick = actions::onPractiseMistakes,
                        )
                    }
                }

                PlayPanelTab.COACH -> {
                    val review = snap.review
                    if (review != null) {
                        ActionBubblePill(
                            label = "Ask why",
                            highlighted = true,
                            testTag = "bubble_ask_why",
                            onClick = { actions.onAskAboutMove(review) },
                        )
                        if (!review.isBest && review.hasBestPv) {
                            ActionBubblePill(
                                label = "Better line",
                                testTag = "bubble_better_line",
                                onClick = { actions.onStartPreview("best", review.ply) },
                            )
                        }
                        if (review.lesson.isNotBlank()) {
                            ActionBubblePill(
                                label = "Related lesson",
                                testTag = "bubble_related_lesson",
                                onClick = { actions.onHandleActionLink("lesson", review.lesson) },
                            )
                        }
                    }
                    if (state.unfinishedPlay || snap.mode == "free") {
                        ActionBubblePill(
                            label = "Hint",
                            highlighted = review == null && state.unfinishedPlay,
                            testTag = "bubble_hint",
                            onClick = actions::onRequestHint,
                        )
                    }
                    ActionBubblePill(
                        label = "Top 3 moves",
                        highlighted = review == null && !state.unfinishedPlay && snap.allReviewed,
                        testTag = "bubble_top_moves",
                        onClick = actions::onAnalyzePosition,
                    )
                    ActionBubblePill(
                        label = "Threats",
                        testTag = "bubble_threats",
                        onClick = actions::onShowThreats,
                    )
                    if (!snap.allReviewed && snap.totalPlies > 0 && !state.unfinishedPlay) {
                        ActionBubblePill(
                            label = "Review game",
                            highlighted = review == null,
                            testTag = "bubble_review_game",
                            onClick = actions::onRunFullReview,
                        )
                    }
                    if (state.canOfferCustomMove) {
                        ActionBubblePill(
                            label = if (state.customMoveForEngine) "Cancel custom" else "Custom move",
                            highlighted = state.customMoveForEngine,
                            testTag = "custom_move_button",
                            onClick = actions::onToggleCustomMove,
                        )
                    }
                    if (state.currentMoveReviewed) {
                        ActionBubblePill(
                            label = "Play from here",
                            testTag = "bubble_play_from_here",
                            onClick = actions::onPlayFromHere,
                        )
                    }
                }

                PlayPanelTab.MOVES -> {
                    if (snap.inVariation) {
                        ActionBubblePill(
                            label = "Return to game",
                            highlighted = true,
                            testTag = "variation_return_button",
                            onClick = actions::onReturnToGame,
                        )
                        ActionBubblePill(
                            label = "Delete variation",
                            accentColor = c.danger,
                            testTag = "variation_delete_button",
                            onClick = actions::onDeleteVariation,
                        )
                    } else if (!snap.allReviewed && snap.totalPlies > 0) {
                        ActionBubblePill(
                            label = "Review game",
                            highlighted = true,
                            testTag = "bubble_review_game",
                            onClick = actions::onRunFullReview,
                        )
                    }
                }

                PlayPanelTab.ASK -> Unit
            }
        }
    }
}

@Composable
private fun ActionBubblePill(
    label: String,
    highlighted: Boolean = false,
    accentColor: Color? = null,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val tint = accentColor ?: c.accent
    val bgColor = when {
        highlighted -> tint
        accentColor != null -> tint.copy(alpha = 0.14f)
        else -> c.surfaceRaised
    }
    val fgColor = when {
        !enabled -> c.textMuted
        highlighted -> if (tint == c.accent) c.onAccent else Color.White
        accentColor != null -> tint
        else -> c.textPrimary
    }
    val borderColor = when {
        highlighted -> tint
        accentColor != null -> tint.copy(alpha = 0.45f)
        else -> c.border
    }
    val shape = RoundedCornerShape(spec.shapes.xl)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bgColor)
            .border(StudioMetrics.Hairline, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
