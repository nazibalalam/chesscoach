package com.chesscoach.app.ui.train

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

@Composable
fun PuzzlesPanel(
    state: TrainUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val puzzle = state.activePuzzle
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (puzzle == null) actions.onSelectPuzzleTheme(state.selectedPuzzleTheme)
    }

    var board by remember(puzzle?.id) { mutableStateOf(puzzle?.let { parseFenBoard(it.fen) } ?: ".".repeat(64)) }
    var playedUcis by remember(puzzle?.id) { mutableStateOf<List<String>>(emptyList()) }
    var legalMoves by remember(puzzle?.id) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var inCheckSq by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var step by remember(puzzle?.id) { mutableIntStateOf(0) }
    var hints by remember(puzzle?.id) { mutableIntStateOf(0) }
    var solved by remember(puzzle?.id) { mutableStateOf(false) }
    var failed by remember(puzzle?.id) { mutableStateOf(false) }
    var recordedFailure by remember(puzzle?.id) { mutableStateOf(false) }
    var feedback by remember(puzzle?.id) { mutableStateOf("") }
    var selectedSq by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var lastFrom by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var lastTo by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var hintSq by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var hintArrows by remember(puzzle?.id) { mutableStateOf<List<ArrowDto>>(emptyList()) }
    var flashSq by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var inputLocked by remember(puzzle?.id) { mutableStateOf(false) }

    val userColor = remember(puzzle?.id) { puzzle?.let { sideToMoveFromFen(it.fen) } ?: 0 }

    LaunchedEffect(puzzle?.id, playedUcis) {
        val pz = puzzle ?: return@LaunchedEffect
        val seq = actions.getLegalMovesForFenAndMoves(pz.fen, playedUcis)
        if (seq.ok) {
            board = seq.board
            legalMoves = seq.moves
            inCheckSq = seq.inCheckSq
        }
    }

    fun attemptMove(from: Int, to: Int) {
        val pz = puzzle ?: return
        if (solved || failed || inputLocked) return
        val legalMatch = legalMoves.firstOrNull { it.from == from && it.to == to } ?: return
        val expected = pz.sol.getOrNull(step) ?: return
        val candidateBase = sqToUci(from) + sqToUci(to)
        val ok = expected.startsWith(candidateBase) ||
            (step == 0 && pz.accepted.any { it.startsWith(candidateBase) })

        if (!ok) {
            inputLocked = true
            val prevBoard = board
            board = applyUciToBoard(board, legalMatch.uci)
            flashSq = to
            selectedSq = -1
            feedback = "Not quite — look for a stronger forcing move."
            if (!recordedFailure) {
                recordedFailure = true
                actions.onRecordPuzzleResult(pz, solved = false, hintsUsed = hints)
            }
            scope.launch {
                delay(600)
                board = prevBoard
                flashSq = -1
                inputLocked = false
            }
            return
        }

        val actualUci = if (expected.startsWith(candidateBase)) expected else pz.accepted.first { it.startsWith(candidateBase) }
        board = applyUciToBoard(board, actualUci)
        val nextUcis = playedUcis + actualUci
        lastFrom = from
        lastTo = to
        selectedSq = -1
        hintSq = -1
        hintArrows = emptyList()
        step++

        if (step >= pz.sol.size || pz.fromGame) {
            playedUcis = nextUcis
            solved = true
            feedback = "Solved!"
            if (!recordedFailure) actions.onRecordPuzzleResult(pz, solved = true, hintsUsed = hints)
        } else {
            val reply = pz.sol[step]
            board = applyUciToBoard(board, reply)
            playedUcis = nextUcis + reply
            lastFrom = sqFromName(reply.substring(0, 2))
            lastTo = sqFromName(reply.substring(2, 4))
            step++
            if (step >= pz.sol.size) {
                solved = true
                feedback = "Solved!"
                if (!recordedFailure) actions.onRecordPuzzleResult(pz, solved = true, hintsUsed = hints)
            } else {
                feedback = "Good move! Find the follow-up."
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Rating summary & compact theme chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.Space2xs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${state.puzzleTotalCount} verified puzzles",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                    StudioBadge(text = "Rating ${state.puzzleRating}", highlighted = true)
                    if (state.puzzleStreak > 0) {
                        StudioBadge(text = "Streak ${state.puzzleStreak}", accentColor = c.accent)
                    }
                }
            }
            if (state.puzzleThemes.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    state.puzzleThemes.forEach { t ->
                        val isSel = state.selectedPuzzleTheme == t.id
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(32.dp)
                                .studioSurface(
                                    role = if (isSel) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                    shape = RoundedCornerShape(spec.shapes.sm),
                                    borderWidth = StudioMetrics.Hairline,
                                    overrideBorderColor = if (isSel) c.accent.copy(alpha = 0.65f) else c.border,
                                )
                                .clickable { actions.onSelectPuzzleTheme(t.id) }
                                .padding(horizontal = StudioMetrics.SpaceSm)
                                .testTag("puzzle_theme_${t.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                t.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (isSel) c.accent else c.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        val pz = puzzle
        if (pz == null) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                StudioEmptyState(
                    icon = Icons.Outlined.Extension,
                    title = "No puzzle loaded",
                    description = "Choose a tactical theme above to start training.",
                    actionLabel = "Load puzzle",
                    onAction = { actions.onSelectPuzzleTheme(state.selectedPuzzleTheme) },
                )
            }
            return@Column
        }

        StudioBoardStage(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            portraitBoardFraction = 0.56f,
            board = { boardSide ->
                val boardShape = RoundedCornerShape(spec.shapes.sm)
                Box(
                    modifier = Modifier
                        .size(boardSide)
                        .studioSurface(role = SurfaceRole.Inset, shape = boardShape, borderWidth = StudioMetrics.Hairline),
                ) {
                    ChessBoardCanvas(
                        board = board,
                        flipped = userColor == 1,
                        interactive = !solved && !failed && !inputLocked,
                        lastFrom = lastFrom,
                        lastTo = lastTo,
                        selectedSq = selectedSq,
                        legalTargets = legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet(),
                        hintSq = hintSq,
                        inCheckSq = inCheckSq,
                        arrows = hintArrows,
                        wrongMoveFlashSq = flashSq,
                        canStartDrag = { sq -> isPieceColor(board.getOrNull(sq) ?: '.', userColor) },
                        isMoveAllowed = { f, t -> legalMoves.any { it.from == f && it.to == t } },
                        onSquareTap = { sq ->
                            if (selectedSq >= 0 && sq != selectedSq && legalMoves.any { it.from == selectedSq && it.to == sq }) {
                                attemptMove(selectedSq, sq)
                            } else if (isPieceColor(board.getOrNull(sq) ?: '.', userColor)) {
                                selectedSq = sq
                            }
                        },
                        onDragMove = { f, t -> attemptMove(f, t) },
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    pz.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = StudioMetrics.SpaceSm),
                                )
                                StudioBadge(text = "${pz.rating} · ${if (userColor == 0) "White" else "Black"}")
                            }
                            if (pz.note.isNotEmpty()) {
                                Text(
                                    pz.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                                )
                            }
                            if (feedback.isNotEmpty()) {
                                Text(
                                    feedback,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = if (solved) c.accent else c.warning,
                                    modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                                )
                            }
                            if ((solved || failed) && pz.explanation.isNotEmpty()) {
                                Column(
                                    modifier = Modifier.padding(top = StudioMetrics.SpaceSm),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    pz.explanation.forEach { line ->
                                        Text("• $line", style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!solved && !failed) {
                            StudioButton(
                                label = "Hint ($hints/3)",
                                icon = Icons.Outlined.Lightbulb,
                                compact = true,
                                enabled = hints < 3,
                                modifier = Modifier.testTag("puzzle_hint_button"),
                                onClick = {
                                    if (hints >= 3) return@StudioButton
                                    val expected = pz.sol.getOrNull(step) ?: return@StudioButton
                                    hints++
                                    val f = sqFromName(expected.substring(0, 2))
                                    val t = sqFromName(expected.substring(2, 4))
                                    when (hints) {
                                        1 -> feedback = "Hint 1: Theme is ${pz.themeLabels.joinToString(", ")}."
                                        2 -> {
                                            hintSq = f
                                            feedback = "Hint 2: Move the piece on ${expected.substring(0, 2)}."
                                        }
                                        else -> {
                                            hintSq = f
                                            hintArrows = listOf(ArrowDto(f, t, "#4FB864", kind = "hint"))
                                            feedback = "Hint 3: Play $expected."
                                        }
                                    }
                                },
                            )
                            StudioButton(
                                label = "Reveal",
                                compact = true,
                                modifier = Modifier.testTag("puzzle_reveal_button"),
                                onClick = {
                                    failed = true
                                    feedback = "Solution revealed."
                                    if (!recordedFailure) {
                                        recordedFailure = true
                                        actions.onRecordPuzzleResult(pz, solved = false, hintsUsed = 3)
                                    }
                                },
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        StudioButton(
                            label = "Next puzzle",
                            variant = StudioButtonVariant.Primary,
                            compact = true,
                            modifier = Modifier.testTag("puzzle_next_button"),
                            onClick = actions::onNextPuzzle,
                        )
                    }
                }
            },
        )
    }
}
