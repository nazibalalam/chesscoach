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
fun ThreatDeckPanel(
    state: TrainUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val queue = state.threatQueue
    val item = queue.firstOrNull()
    val scope = rememberCoroutineScope()

    if (item == null) {
        DeckOverviewState(
            icon = Icons.Outlined.Visibility,
            title = "Spot the threat",
            description = if (state.threatDueCount > 0) {
                "${state.threatDueCount} due · ${state.threatActiveCount} active in your deck."
            } else {
                "${state.threatActiveCount} active in your deck."
            },
            dueCount = state.threatDueCount,
            activeCount = state.threatActiveCount,
            onReviewDue = { actions.onStartThreatDrills(true) },
            onPractiseAll = { actions.onStartThreatDrills(false) },
        )
        return
    }

    val oppColor = 1 - item.victimColor
    var board by remember(item.id) { mutableStateOf(parseFenBoard(item.fen)) }
    var threats by remember(item.id) { mutableStateOf<ThreatsAgainstDto?>(null) }
    var legalOppMoves by remember(item.id) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var selectedSq by remember(item.id) { mutableIntStateOf(-1) }
    var misses by remember(item.id) { mutableIntStateOf(0) }
    var solved by remember(item.id) { mutableStateOf(false) }
    var feedback by remember(item.id) { mutableStateOf("Show what your opponent is threatening by moving their piece.") }
    var arrows by remember(item.id) { mutableStateOf<List<ArrowDto>>(emptyList()) }
    var flashSq by remember(item.id) { mutableIntStateOf(-1) }

    val oppTurnFen = remember(item.fen, oppColor) {
        val parts = item.fen.split(' ').toMutableList()
        if (parts.size >= 2) {
            parts[1] = if (oppColor == 0) "w" else "b"
            if (parts.size >= 4) parts[3] = "-"
            parts.joinToString(" ")
        } else item.fen
    }

    LaunchedEffect(item.id) {
        threats = actions.getThreatsAgainst(item.fen, item.victimColor)
        val seq = actions.getLegalMovesForFenAndMoves(oppTurnFen, emptyList())
        if (seq.ok) {
            board = seq.board
            legalOppMoves = seq.moves
        }
    }

    fun tryThreat(from: Int, to: Int) {
        if (solved) return
        val td = threats ?: return
        selectedSq = -1
        val match = td.threats.firstOrNull { it.from == from && it.to == to }
        if (match != null) {
            solved = true
            arrows = listOf(ArrowDto(from, to, "#EA4B42"))
            feedback = "Spot on! ${match.text}."
            if (misses == 0) actions.onRecordThreatOutcome(item, solved = true)
        } else {
            misses++
            flashSq = to
            if (misses == 1) actions.onRecordThreatOutcome(item, solved = false)
            if (misses >= 2) {
                val first = td.threats.firstOrNull()
                if (first != null) {
                    arrows = listOf(ArrowDto(first.from, first.to, "#EA4B42"))
                    feedback = "The threat was ${first.text}."
                }
            } else {
                feedback = "Not quite — look for checks or undefended pieces."
            }
            scope.launch {
                delay(350)
                flashSq = -1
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
                text = if (state.threatUpdateSchedule) "Due threat review" else "Threat practice",
                highlighted = state.threatUpdateSchedule,
            )
            StudioBadge(text = "${queue.size} left")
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
                        flipped = item.victimColor == 1,
                        interactive = !solved,
                        selectedSq = selectedSq,
                        legalTargets = legalOppMoves.filter { it.from == selectedSq }.map { it.to }.toSet(),
                        arrows = arrows,
                        wrongMoveFlashSq = flashSq,
                        canStartDrag = { sq -> isPieceColor(board.getOrNull(sq) ?: '.', oppColor) },
                        isMoveAllowed = { f, t -> legalOppMoves.any { it.from == f && it.to == t } },
                        onSquareTap = { sq ->
                            if (selectedSq >= 0 && sq != selectedSq && legalOppMoves.any { it.from == selectedSq && it.to == sq }) {
                                tryThreat(selectedSq, sq)
                            } else if (isPieceColor(board.getOrNull(sq) ?: '.', oppColor)) {
                                selectedSq = sq
                            }
                        },
                        onDragMove = { f, t -> tryThreat(f, t) },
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
                    ) {
                        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                            Text("Spot the threat", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                            Text(
                                feedback,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (solved) c.accent else c.warning,
                                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                            )
                            Text(
                                "Drag or tap an opponent piece (${if (oppColor == 0) "White" else "Black"}) to show their biggest threat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted,
                                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                            )
                        }
                    }
                    StudioDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp)
                            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        StudioButton(
                            label = "Next",
                            variant = StudioButtonVariant.Primary,
                            compact = true,
                            modifier = Modifier.testTag("threat_next_button"),
                            onClick = actions::onAdvanceThreatDeck,
                        )
                    }
                }
            },
        )
    }
}

/** Opening repair — replay from start, opponent moves automatically, any listed book move passes. */
