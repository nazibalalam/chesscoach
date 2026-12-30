package com.chesscoach.app.ui.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.chesscoach.app.state.TrainController
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Guided review modal stepping through up to 3 largest-drop flagged moves from a game. */
@Composable
fun GuidedReviewDialog(train: TrainController) {
    val items by train.guidedReviewItems.collectAsState()
    if (items.isEmpty()) return

    var index by remember(items) { mutableIntStateOf(0) }
    val item = items.getOrNull(index) ?: return
    val scope = rememberCoroutineScope()

    var board by remember(item) { mutableStateOf(parseFenBoard(item.beforeFen)) }
    var legalMoves by remember(item) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var inCheckSq by remember(item) { mutableIntStateOf(-1) }
    var selectedSq by remember(item) { mutableIntStateOf(-1) }
    var wrongCount by remember(item) { mutableIntStateOf(0) }
    var solved by remember(item) { mutableStateOf(false) }
    var revealed by remember(item) { mutableStateOf(false) }
    var feedback by remember(item) { mutableStateOf("You played ${item.moveLabel} (${item.cls}). Find a better move.") }
    var arrows by remember(item) { mutableStateOf<List<ArrowDto>>(emptyList()) }
    var flashSq by remember(item) { mutableIntStateOf(-1) }
    var inputLocked by remember(item) { mutableStateOf(false) }

    val userColor = remember(item) { sideToMoveFromFen(item.beforeFen) }

    LaunchedEffect(item) {
        val seq = train.getLegalMovesForFenAndMoves(item.beforeFen, emptyList())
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
        val ok = item.acceptedUcis.any { it.startsWith(base) } || item.bestUci.startsWith(base)
        if (ok) {
            board = applyUciToBoard(board, match.uci)
            solved = true
            feedback = "Nice! ${item.bestSan.ifBlank { match.uci }} was much stronger."
            val f = sqFromName(match.uci.substring(0, 2))
            val t = sqFromName(match.uci.substring(2, 4))
            arrows = listOf(ArrowDto(f, t, "#4FB864"))
        } else {
            wrongCount++
            inputLocked = true
            val prevBoard = board
            board = applyUciToBoard(board, match.uci)
            flashSq = to
            feedback = "Not quite."
            scope.launch {
                delay(600)
                board = prevBoard
                flashSq = -1
                if (wrongCount >= 2) {
                    revealed = true
                    val f = sqFromName(item.bestUci.take(2))
                    val t = sqFromName(item.bestUci.drop(2).take(2))
                    if (f in 0..63 && t in 0..63) {
                        arrows = listOf(ArrowDto(f, t, "#4FB864"))
                    }
                    feedback = "Best was ${item.bestSan.ifBlank { item.bestUci }}."
                }
                inputLocked = false
            }
        }
    }

    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = train::closeGuidedReview,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Guided review", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                StudioBadge(text = "${index + 1} / ${items.size}", highlighted = true)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioSurface(
                            role = SurfaceRole.Inset,
                            shape = RoundedCornerShape(spec.shapes.sm),
                            borderWidth = StudioMetrics.Hairline,
                        ),
                )
                Text(
                    feedback,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = when {
                        solved -> c.accent
                        revealed -> c.warning
                        else -> c.textPrimary
                    },
                )
                if (solved || revealed) {
                    item.explanation.forEach { line ->
                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
        },
        confirmButton = {
            if (solved || revealed) {
                TextButton(
                    onClick = {
                        if (index + 1 < items.size) index++
                        else train.closeGuidedReview()
                    },
                ) {
                    Text(
                        if (index + 1 < items.size) "Next" else "Done",
                        color = c.accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = train::closeGuidedReview) {
                Text("Close", color = c.textSecondary)
            }
        },
    )
}
