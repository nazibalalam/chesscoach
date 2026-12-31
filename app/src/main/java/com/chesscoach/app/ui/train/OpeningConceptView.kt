package com.chesscoach.app.ui.train

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.OpeningConceptDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

@Composable
internal fun OpeningConceptView(
    concepts: List<OpeningConceptDto>,
    totalAccuracyPct: Int,
    totalAttempts: Int,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors

    if (concepts.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OpeningModeHeader(title = "Concept Check", eco = "", onBack = actions::onOpenOpeningHub)
            StudioEmptyState(
                icon = Icons.Outlined.Lightbulb,
                title = "Loading concept checks…",
                description = "Preparing strategic & tactical reasoning questions from the C++17 core.",
            )
        }
        return
    }

    var idx by remember(concepts.size) { mutableIntStateOf(0) }
    val item = concepts[idx.coerceIn(0, concepts.lastIndex)]
    var chosenIdx by remember(item.id) { mutableIntStateOf(-1) }
    var flipped by remember(item.id) { mutableStateOf(item.side == 1) }

    val answered = chosenIdx >= 0
    val displayBoard = remember(item.id, answered) {
        parseFenBoard(if (answered) item.afterFen else item.setupFen)
    }

    val arrows = remember(item.id, answered) {
        buildList {
            if (!answered && item.highlightFrom in 0..63 && item.highlightTo in 0..63) {
                add(ArrowDto(item.highlightFrom, item.highlightTo, "", "book"))
            }
            if (answered && item.followupFrom in 0..63 && item.followupTo in 0..63) {
                add(ArrowDto(item.followupFrom, item.followupTo, "", "preview"))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OpeningModeHeader(
            title = "${idx + 1}/${concepts.size} · ${item.title}",
            eco = item.eco,
            badgeLabel = if (totalAttempts > 0) "$totalAccuracyPct%" else null,
            badgeHighlighted = totalAttempts > 0,
            onBack = actions::onOpenOpeningHub,
        )

        StudioBoardStage(
            modifier = Modifier.weight(1f),
            portraitBoardFraction = 0.44f,
            board = { boardSide ->
                ChessBoardCanvas(
                    board = displayBoard,
                    flipped = flipped,
                    interactive = false,
                    lastFrom = item.highlightFrom,
                    lastTo = item.highlightTo,
                    arrows = arrows,
                    modifier = Modifier.size(boardSide).testTag("opening_concept_board"),
                )
            },
            toolbar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.Space2xs),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioBadge(text = "Key move: ${item.highlightSan}", highlighted = true)
                    if (answered && item.followupSan.isNotBlank()) {
                        StudioBadge(text = "Idea → ${item.followupSan}", accentColor = c.info)
                    }
                    Spacer(Modifier.weight(1f))
                    StudioIconButton(
                        onClick = { flipped = !flipped },
                        contentDescription = "Flip board",
                        icon = Icons.Outlined.SwapVert,
                    )
                    StudioIconButton(
                        onClick = { idx = if (idx > 0) idx - 1 else concepts.lastIndex },
                        contentDescription = "Previous concept",
                        icon = Icons.AutoMirrored.Rounded.NavigateBefore,
                    )
                    StudioIconButton(
                        onClick = { idx = (idx + 1) % concepts.size },
                        contentDescription = "Next concept",
                        icon = Icons.AutoMirrored.Rounded.NavigateNext,
                        modifier = Modifier.testTag("concept_next_button"),
                    )
                }
            },
            panel = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                    verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                        Text(
                            text = item.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                        )
                    }

                    item.options.forEachIndexed { i, text ->
                        val isCorrect = i == item.correctIndex
                        val isSelected = chosenIdx == i
                        val tint = when {
                            !answered -> c.textPrimary
                            isCorrect -> c.accent
                            isSelected -> c.danger
                            else -> c.textMuted
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .studioSurface(
                                    role = if (answered && (isCorrect || isSelected)) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                    shape = RoundedCornerShape(spec.shapes.md),
                                    borderWidth = StudioMetrics.Hairline,
                                    overrideBorderColor = if (answered && (isCorrect || isSelected)) tint else c.border,
                                )
                                .clickable(enabled = !answered) {
                                    chosenIdx = i
                                    actions.onRecordOpeningConceptResult(isCorrect)
                                }
                                .padding(StudioMetrics.SpaceMd)
                                .testTag("opening_concept_opt_$i"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                        ) {
                            Text(
                                text = "${'A' + i}.",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = tint,
                            )
                            Text(
                                text = text,
                                style = MaterialTheme.typography.bodySmall,
                                color = tint,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (answered) {
                        val correct = chosenIdx == item.correctIndex
                        StudioCard(
                            role = if (correct) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                            padding = StudioMetrics.SpaceMd,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                                Text(
                                    text = if (correct) "Spot on!" else "Here's the real idea:",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (correct) c.accent else c.warning,
                                )
                                Text(
                                    text = item.explain,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                                StudioButton(
                                    label = "Next concept",
                                    onClick = { idx = (idx + 1) % concepts.size },
                                    variant = StudioButtonVariant.Primary,
                                    modifier = Modifier.fillMaxWidth().testTag("opening_concept_next_card"),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                }
            },
        )
    }
}
