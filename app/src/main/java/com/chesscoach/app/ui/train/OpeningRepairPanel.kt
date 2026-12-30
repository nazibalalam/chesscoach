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
fun OpeningRepairPanel(
    state: TrainUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val queue = state.openingQueue
    val item = queue.firstOrNull()
    val scope = rememberCoroutineScope()

    if (item == null) {
        DeckOverviewState(
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            title = "Opening repair",
            description = if (state.openingDueCount > 0) {
                "${state.openingDueCount} due · ${state.openingActiveCount} active in your deck."
            } else {
                "${state.openingActiveCount} active in your deck."
            },
            dueCount = state.openingDueCount,
            activeCount = state.openingActiveCount,
            onReviewDue = { actions.onStartOpeningDrills(true) },
            onPractiseAll = { actions.onStartOpeningDrills(false) },
        )
        return
    }

    var ply by remember(item.id) { mutableIntStateOf(0) }
    var board by remember(item.id) { mutableStateOf(parseFenBoard(item.startFen.ifBlank { START_FEN })) }
    var legalMoves by remember(item.id) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var inCheckSq by remember(item.id) { mutableIntStateOf(-1) }
    var selectedSq by remember(item.id) { mutableIntStateOf(-1) }
    var lastFrom by remember(item.id) { mutableIntStateOf(-1) }
    var lastTo by remember(item.id) { mutableIntStateOf(-1) }
    var solved by remember(item.id) { mutableStateOf(false) }
    var hadMiss by remember(item.id) { mutableStateOf(false) }
    var flashSq by remember(item.id) { mutableIntStateOf(-1) }
    var feedback by remember(item.id) { mutableStateOf("Replay your opening and find a better book move.") }

    val playedSoFar = remember(item.id, ply) { item.replayUciMoves.take(ply) }

    LaunchedEffect(item.id, ply) {
        val seq = actions.getLegalMovesForFenAndMoves(item.startFen, playedSoFar)
        if (seq.ok) {
            board = seq.board
            legalMoves = seq.moves
            inCheckSq = seq.inCheckSq
            if (playedSoFar.isNotEmpty()) {
                val lu = playedSoFar.last()
                lastFrom = sqFromName(lu.take(2))
                lastTo = sqFromName(lu.drop(2).take(2))
            }
            if (!solved && ply < item.departurePly && seq.stm != item.userColor) {
                delay(420)
                ply++
            }
        }
    }

    fun tryMove(from: Int, to: Int) {
        if (solved) return
        val match = legalMoves.firstOrNull { it.from == from && it.to == to } ?: return
        selectedSq = -1
        if (ply < item.departurePly) {
            val expected = item.replayUciMoves.getOrNull(ply) ?: return
            if (match.uci.startsWith(expected.take(4))) {
                ply++
                feedback = if (ply == item.departurePly) {
                    "Now choose a book move instead of ${item.playedSan.ifBlank { "your game move" }}."
                } else "Keep going."
            } else {
                flashSq = to
                feedback = "Follow the game moves first (expected ${expected.take(4)})."
                scope.launch { delay(350); flashSq = -1 }
            }
        } else {
            val ok = item.theoryMoves.any { bookMv ->
                val clean = bookMv.trim().lowercase().removeSuffix("+").removeSuffix("#")
                clean == match.uci.lowercase() ||
                    clean == match.uci.take(4).lowercase() ||
                    clean.endsWith(sqToUci(to).lowercase())
            }
            if (ok) {
                board = applyUciToBoard(board, match.uci)
                lastFrom = from
                lastTo = to
                solved = true
                feedback = "Good book move! Book moves: ${item.theoryMoves.joinToString(", ")}."
                if (!hadMiss) actions.onRecordOpeningOutcome(item, solved = true)
            } else {
                flashSq = to
                feedback = "Not a book move. Book moves here: ${item.theoryMoves.joinToString(", ")}."
                if (!hadMiss) {
                    hadMiss = true
                    actions.onRecordOpeningOutcome(item, solved = false)
                }
                scope.launch { delay(400); flashSq = -1 }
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
                text = if (state.openingUpdateSchedule) "Due opening repair" else "Opening repair",
                highlighted = state.openingUpdateSchedule,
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
                        flipped = item.userColor == 1,
                        interactive = !solved,
                        lastFrom = lastFrom,
                        lastTo = lastTo,
                        selectedSq = selectedSq,
                        legalTargets = legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet(),
                        inCheckSq = inCheckSq,
                        wrongMoveFlashSq = flashSq,
                        canStartDrag = { sq -> isPieceColor(board.getOrNull(sq) ?: '.', item.userColor) },
                        isMoveAllowed = { f, t -> legalMoves.any { it.from == f && it.to == t } },
                        onSquareTap = { sq ->
                            if (selectedSq >= 0 && sq != selectedSq && legalMoves.any { it.from == selectedSq && it.to == sq }) {
                                tryMove(selectedSq, sq)
                            } else if (isPieceColor(board.getOrNull(sq) ?: '.', item.userColor)) {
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
                    ) {
                        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                            Text(
                                if (ply < item.departurePly) "Replay move ${ply + 1} of ${item.departurePly}" else "Find a book move",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary,
                            )
                            Text(
                                feedback,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (solved) c.accent else c.warning,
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
                            modifier = Modifier.testTag("opening_next_button"),
                            onClick = actions::onAdvanceOpeningDeck,
                        )
                    }
                }
            },
        )
    }
}
