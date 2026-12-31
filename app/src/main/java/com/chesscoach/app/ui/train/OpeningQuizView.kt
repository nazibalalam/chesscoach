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
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.OpeningQuizDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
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
internal fun OpeningQuizView(
    quizzes: List<OpeningQuizDto>,
    totalAccuracyPct: Int,
    totalAttempts: Int,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors

    if (quizzes.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OpeningModeHeader(title = "Move Quiz", eco = "", onBack = actions::onOpenOpeningHub)
            StudioEmptyState(
                icon = Icons.Outlined.Quiz,
                title = "Loading move quizzes…",
                description = "Preparing best-vs-blunder opening positions from the C++17 core.",
            )
        }
        return
    }

    var idx by remember(quizzes.size) { mutableIntStateOf(0) }
    val quiz = quizzes[idx.coerceIn(0, quizzes.lastIndex)]
    var legalMoves by remember(quiz.id) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var baseBoard by remember(quiz.id) { mutableStateOf(parseFenBoard(quiz.setupFen)) }
    var chosenUci by remember(quiz.id) { mutableStateOf<String?>(null) }
    var selectedSq by remember(quiz.id) { mutableIntStateOf(-1) }
    var flipped by remember(quiz.id) { mutableStateOf(quiz.side == 1) }

    LaunchedEffect(quiz.id) {
        val seq = actions.getLegalMovesForFenAndMoves(quiz.setupFen, emptyList())
        legalMoves = seq.moves
        baseBoard = parseFenBoard(quiz.setupFen)
        chosenUci = null
        selectedSq = -1
    }

    val answered = chosenUci != null
    val bestOption = remember(quiz) { quiz.options.firstOrNull { it.quality == "best" } }
    val chosenOption = remember(quiz, chosenUci) {
        val u4 = chosenUci?.take(4)?.lowercase() ?: return@remember null
        quiz.options.firstOrNull { it.uci.take(4).lowercase() == u4 }
    }

    fun pickAnswer(uci: String) {
        if (answered) return
        chosenUci = uci
        selectedSq = -1
        val isBest = quiz.options.any { it.uci.take(4).lowercase() == uci.take(4).lowercase() && it.quality == "best" }
        actions.onRecordOpeningQuizResult(isBest)
    }

    val displayBoard = remember(baseBoard, chosenUci) {
        if (chosenUci != null) applyUciToBoard(baseBoard, chosenUci!!) else baseBoard
    }

    val legalTargets = remember(selectedSq, legalMoves) {
        if (selectedSq !in 0..63) emptySet()
        else legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet()
    }

    val arrows = remember(answered, bestOption, chosenOption) {
        if (!answered) emptyList()
        else buildList {
            if (chosenOption != null && chosenOption.quality != "best") {
                add(ArrowDto(chosenOption.from, chosenOption.to, "", "mistake"))
            }
            if (bestOption != null) {
                add(ArrowDto(bestOption.from, bestOption.to, "", "book"))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OpeningModeHeader(
            title = "${idx + 1}/${quizzes.size} · ${quiz.title}",
            eco = quiz.eco,
            badgeLabel = if (totalAttempts > 0) "$totalAccuracyPct%" else null,
            badgeHighlighted = totalAttempts > 0,
            onBack = actions::onOpenOpeningHub,
        )

        StudioBoardStage(
            modifier = Modifier.weight(1f),
            portraitBoardFraction = 0.45f,
            board = { boardSide ->
                ChessBoardCanvas(
                    board = displayBoard,
                    flipped = flipped,
                    interactive = !answered,
                    lastFrom = quiz.lastFrom,
                    lastTo = quiz.lastTo,
                    selectedSq = selectedSq,
                    legalTargets = legalTargets,
                    arrows = arrows,
                    onSquareTap = { sq ->
                        if (answered) return@ChessBoardCanvas
                        if (selectedSq == sq) { selectedSq = -1; return@ChessBoardCanvas }
                        if (selectedSq in 0..63) {
                            val mv = legalMoves.firstOrNull { it.from == selectedSq && it.to == sq }
                            if (mv != null) { pickAnswer(mv.uci); return@ChessBoardCanvas }
                        }
                        selectedSq = if (isPieceColor(baseBoard.getOrElse(sq) { '.' }, quiz.side)) sq else -1
                    },
                    onDragMove = { from, to ->
                        if (answered) return@ChessBoardCanvas
                        val mv = legalMoves.firstOrNull { it.from == from && it.to == to }
                        if (mv != null) pickAnswer(mv.uci)
                    },
                    canStartDrag = { sq -> !answered && isPieceColor(baseBoard.getOrElse(sq) { '.' }, quiz.side) },
                    modifier = Modifier.size(boardSide).testTag("opening_quiz_board"),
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
                    StudioBadge(
                        text = if (quiz.side == 0) "White to move" else "Black to move",
                        highlighted = true,
                    )
                    Spacer(Modifier.weight(1f))
                    StudioIconButton(
                        onClick = { flipped = !flipped },
                        contentDescription = "Flip board",
                        icon = Icons.Outlined.SwapVert,
                    )
                    StudioIconButton(
                        onClick = { idx = if (idx > 0) idx - 1 else quizzes.lastIndex },
                        contentDescription = "Previous quiz",
                        icon = Icons.AutoMirrored.Rounded.NavigateBefore,
                    )
                    StudioIconButton(
                        onClick = { idx = (idx + 1) % quizzes.size },
                        contentDescription = "Next quiz",
                        icon = Icons.AutoMirrored.Rounded.NavigateNext,
                        modifier = Modifier.testTag("quiz_next_button"),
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
                            text = quiz.prompt,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                        )
                    }

                    quiz.options.forEach { opt ->
                        val isChosen = chosenUci?.take(4)?.lowercase() == opt.uci.take(4).lowercase()
                        val tint = severityColor(opt.quality, c)
                        val role = when {
                            !answered -> SurfaceRole.Raised
                            opt.quality == "best" || isChosen -> SurfaceRole.AccentSoft
                            else -> SurfaceRole.Inset
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .studioSurface(
                                    role = role,
                                    shape = RoundedCornerShape(spec.shapes.md),
                                    borderWidth = StudioMetrics.Hairline,
                                    overrideBorderColor = if (answered && (opt.quality == "best" || isChosen)) tint else c.border,
                                )
                                .clickable(enabled = !answered) { pickAnswer(opt.uci) }
                                .padding(StudioMetrics.SpaceMd)
                                .testTag("opening_quiz_opt_${opt.uci}"),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = opt.san,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = if (answered && (opt.quality == "best" || isChosen)) tint else c.textPrimary,
                                )
                                if (answered) {
                                    StudioBadge(
                                        text = if (isChosen && opt.quality != "best") "YOURS · ${severityBadgeLabel(opt.quality)}" else severityBadgeLabel(opt.quality),
                                        accentColor = tint,
                                    )
                                }
                            }
                            if (answered) {
                                Text(
                                    text = opt.explain,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }

                    if (answered) {
                        StudioButton(
                            label = "Next question",
                            onClick = { idx = (idx + 1) % quizzes.size },
                            variant = StudioButtonVariant.Primary,
                            modifier = Modifier.fillMaxWidth().testTag("opening_quiz_next_question"),
                        )
                    }
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                }
            },
        )
    }
}
