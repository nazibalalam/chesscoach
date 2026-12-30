package com.chesscoach.app.ui.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/** Crisp reusable deck overview when no active drill card is running. */

@Composable
fun MistakeDeckPanel(
    state: TrainUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val session = state.mistakeSession
    val currentItem = session?.current
    val scope = rememberCoroutineScope()

    if (currentItem == null) {
        DeckOverviewState(
            icon = Icons.Outlined.AutoAwesome,
            title = "My mistakes",
            description = when {
                state.mistakeDueCount > 0 ->
                    "${state.mistakeDueCount} review${if (state.mistakeDueCount == 1) "" else "s"} due today · ${state.mistakeActiveCount} active in your deck."
                state.mistakeActiveCount > 0 ->
                    "All caught up for today · ${state.mistakeActiveCount} active in your deck."
                else ->
                    "Run Review game on any game to save your mistakes here for spaced review."
            },
            footnote = "Schedule: 1 day → 3 days → 7 days → retired. Deck practice never changes your puzzle rating or streak.",
            dueCount = state.mistakeDueCount,
            activeCount = state.mistakeActiveCount,
            onReviewDue = actions::onStartDueMistakes,
            onPractiseAll = actions::onPractiseAllMistakes,
        )
        return
    }

    var board by remember(currentItem.id) { mutableStateOf(parseFenBoard(currentItem.fen)) }
    var legalMoves by remember(currentItem.id) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var inCheckSq by remember(currentItem.id) { mutableIntStateOf(-1) }
    var selectedSq by remember(currentItem.id) { mutableIntStateOf(-1) }
    var solved by remember(currentItem.id) { mutableStateOf(false) }
    var revealed by remember(currentItem.id) { mutableStateOf(false) }
    var hadWrongLegal by remember(currentItem.id) { mutableStateOf(false) }
    var feedback by remember(currentItem.id) { mutableStateOf(currentItem.note.ifBlank { "Find a better move." }) }
    var arrows by remember(currentItem.id) { mutableStateOf<List<ArrowDto>>(emptyList()) }
    var flashSq by remember(currentItem.id) { mutableIntStateOf(-1) }
    var inputLocked by remember(currentItem.id) { mutableStateOf(false) }

    val userColor = remember(currentItem.id) { sideToMoveFromFen(currentItem.fen) }

    LaunchedEffect(currentItem.id) {
        val seq = actions.getLegalMovesForFenAndMoves(currentItem.fen, emptyList())
        if (seq.ok) {
            board = seq.board
            legalMoves = seq.moves
            inCheckSq = seq.inCheckSq
        }
    }

    fun tryMove(from: Int, to: Int) {
        if (solved || revealed || inputLocked) return
        val match = legalMoves.firstOrNull { it.from == from && it.to == to } ?: return
        selectedSq = -1
        val base = sqToUci(from) + sqToUci(to)
        val expected = currentItem.sol.firstOrNull() ?: ""
        val ok = expected.startsWith(base) || currentItem.accepted.any { it.startsWith(base) }
        if (ok) {
            board = applyUciToBoard(board, match.uci)
            solved = true
            feedback = if (session.updateSchedule && !hadWrongLegal) {
                "Correct! Moved to the next review interval."
            } else "Correct!"
            if (!hadWrongLegal) actions.onRecordMistakeOutcome(currentItem, solved = true)
        } else {
            inputLocked = true
            val prevBoard = board
            board = applyUciToBoard(board, match.uci)
            flashSq = to
            feedback = "Not quite."
            if (!hadWrongLegal) {
                hadWrongLegal = true
                actions.onRecordMistakeOutcome(currentItem, solved = false)
            }
            scope.launch {
                delay(600)
                board = prevBoard
                flashSq = -1
                inputLocked = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioBadge(
                text = if (session.updateSchedule) "Due review" else "Practice",
                highlighted = session.updateSchedule,
            )
            StudioBadge(text = "${session.index + 1} / ${session.queue.size}")
        }

        StudioBoardStage(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            portraitBoardFraction = 0.56f,
            board = { boardSide ->
                Box(
                    modifier = Modifier
                        .size(boardSide)
                        .studioSurface(
                            role = SurfaceRole.Inset,
                            shape = RoundedCornerShape(spec.shapes.sm),
                            borderWidth = StudioMetrics.Hairline,
                        ),
                ) {
                    ChessBoardCanvas(
                        board = board,
                        flipped = userColor == 1,
                        interactive = !solved && !revealed && !inputLocked,
                        selectedSq = selectedSq,
                        legalTargets = legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet(),
                        inCheckSq = inCheckSq,
                        arrows = arrows,
                        wrongMoveFlashSq = flashSq,
                        canStartDrag = { sq -> isPieceColor(board.getOrNull(sq) ?: '.', userColor) },
                        isMoveAllowed = { f, t -> legalMoves.any { it.from == f && it.to == t } },
                        onSquareTap = { sq ->
                            if (selectedSq >= 0 && sq != selectedSq && legalMoves.any { it.from == selectedSq && it.to == sq }) {
                                tryMove(selectedSq, sq)
                            } else if (isPieceColor(board.getOrNull(sq) ?: '.', userColor)) {
                                selectedSq = sq
                            }
                        },
                        onDragMove = { f, t -> tryMove(f, t) },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            },
            panel = {
                Column(modifier = Modifier.fillMaxSize()) {
                    StudioDivider()
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
                        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                            Text(currentItem.title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                feedback,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (solved) c.accent else c.warning,
                                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                            )
                            if ((solved || revealed) && currentItem.explanation.isNotBlank()) {
                                Column(
                                    modifier = Modifier.padding(top = StudioMetrics.SpaceSm),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    currentItem.explanation.lines().forEach { line ->
                                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                                    }
                                }
                            }
                        }
                    }
                    StudioDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp)
                            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                    ) {
                        if (!solved && !revealed) {
                            StudioButton(
                                label = "Reveal",
                                compact = true,
                                modifier = Modifier.testTag("mistake_reveal_button"),
                                onClick = {
                                    revealed = true
                                    val expected = currentItem.sol.firstOrNull() ?: ""
                                    if (expected.length >= 4) {
                                        arrows = listOf(ArrowDto(sqFromName(expected.take(2)), sqFromName(expected.drop(2).take(2)), "#4FB864"))
                                    }
                                    if (!hadWrongLegal) {
                                        hadWrongLegal = true
                                        actions.onRecordMistakeOutcome(currentItem, solved = false)
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        StudioButton(
                            label = "Next",
                            variant = StudioButtonVariant.Primary,
                            compact = true,
                            modifier = Modifier.testTag("mistake_next_button"),
                            onClick = actions::onAdvanceMistakeDeck,
                        )
                    }
                }
            },
        )
    }
}

/** Spot the threat — user moves an opponent piece to show what the opponent threatens. */
