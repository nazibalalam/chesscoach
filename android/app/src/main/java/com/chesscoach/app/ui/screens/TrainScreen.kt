package com.chesscoach.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.TrainSection
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.SegmentedControl
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import kotlin.math.min

@Composable
fun TrainScreen(vm: ChessCoachViewModel) {
    val section by vm.trainSection.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.Background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoachColors.Surface)
                .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp)
        ) {
            SegmentedControl(
                items = listOf(
                    TrainSection.PUZZLES to "Puzzles",
                    TrainSection.QUIZ to "Quiz",
                ),
                selected = section,
                onSelect = vm::selectTrainSection
            )
        }
        HorizontalDivider(color = CoachColors.Border)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (section) {
                TrainSection.PUZZLES -> PuzzlesSection(vm)
                TrainSection.QUIZ -> QuizContent(vm)
            }
        }
    }
}

@Composable
private fun PuzzlesSection(vm: ChessCoachViewModel) {
    val themes by vm.puzzleThemes.collectAsState()
    val totalCount by vm.puzzleTotalCount.collectAsState()
    val selectedTheme by vm.selectedPuzzleTheme.collectAsState()
    val puzzle by vm.activePuzzle.collectAsState()
    val progress by vm.progress.collectAsState()

    LaunchedEffect(Unit) {
        if (puzzle == null) vm.startPuzzleTheme(selectedTheme, switchToTab = false)
    }

    var board by remember(puzzle?.id) { mutableStateOf(puzzle?.let { parseFenBoard(it.fen) } ?: ".".repeat(64)) }
    var step by remember(puzzle?.id) { mutableIntStateOf(0) }
    var hints by remember(puzzle?.id) { mutableIntStateOf(0) }
    var solved by remember(puzzle?.id) { mutableStateOf(false) }
    var failed by remember(puzzle?.id) { mutableStateOf(false) }
    var feedback by remember(puzzle?.id) { mutableStateOf("") }
    var selectedSq by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var lastFrom by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var lastTo by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var hintSq by remember(puzzle?.id) { mutableIntStateOf(-1) }
    var hintArrows by remember(puzzle?.id) { mutableStateOf<List<ArrowDto>>(emptyList()) }

    val userColor = remember(puzzle?.id) { puzzle?.let { sideToMoveFromFen(it.fen) } ?: 0 }

    fun attemptMove(from: Int, to: Int) {
        val pz = puzzle ?: return
        if (solved || failed) return
        val expected = pz.sol.getOrNull(step) ?: return
        val candidateBase = sqToUci(from) + sqToUci(to)
        val ok = expected.startsWith(candidateBase) ||
            (step == 0 && pz.accepted.any { it.startsWith(candidateBase) })

        if (!ok) {
            feedback = "Not quite — look closely at checks, captures, and threats."
            vm.recordPuzzleResult(pz, solved = false, hintsUsed = hints)
            return
        }

        val actualUci = if (expected.startsWith(candidateBase)) expected else pz.accepted.first { it.startsWith(candidateBase) }
        board = applyUciToBoard(board, actualUci)
        lastFrom = from
        lastTo = to
        selectedSq = -1
        hintSq = -1
        hintArrows = emptyList()
        step++

        if (step >= pz.sol.size || pz.fromGame) {
            solved = true
            feedback = "Solved! Rating updated."
            vm.recordPuzzleResult(pz, solved = true, hintsUsed = hints)
        } else {
            val reply = pz.sol[step]
            board = applyUciToBoard(board, reply)
            lastFrom = sqFromName(reply.substring(0, 2))
            lastTo = sqFromName(reply.substring(2, 4))
            step++
            if (step >= pz.sol.size) {
                solved = true
                feedback = "Solved! Rating updated."
                vm.recordPuzzleResult(pz, solved = true, hintsUsed = hints)
            } else {
                feedback = "Good move! Find the follow-up."
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxBoardSide = min(maxWidth.value - 24f, maxHeight.value * 0.50f).coerceAtLeast(180f).dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Rating metadata + theme selector
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "$totalCount verified puzzles",
                        fontSize = 12.sp,
                        color = CoachColors.TextMuted,
                        maxLines = 1
                    )
                    Text(
                        "Rating ${progress.puzzleRating} · Streak ${progress.streak}",
                        style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = CoachColors.Accent,
                        maxLines = 1
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    themes.forEach { t ->
                        val isSel = selectedTheme == t.id
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                                .background(if (isSel) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (isSel) CoachColors.Accent.copy(alpha = 0.6f) else CoachColors.Border,
                                    shape = RoundedCornerShape(CoachDimens.RadiusSm)
                                )
                                .clickable { vm.startPuzzleTheme(t.id, switchToTab = false) }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                t.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSel) CoachColors.Accent else CoachColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Pinned adaptive board
            val pz = puzzle
            if (pz != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ChessBoardCanvas(
                        board = board,
                        flipped = userColor == 1,
                        interactive = !solved && !failed,
                        lastFrom = lastFrom,
                        lastTo = lastTo,
                        selectedSq = selectedSq,
                        hintSq = hintSq,
                        arrows = hintArrows,
                        onSquareTap = { sq ->
                            if (selectedSq >= 0 && sq != selectedSq) {
                                val pc = board.getOrNull(sq) ?: '.'
                                val sameSide = pc != '.' && ((pc.isUpperCase() && userColor == 0) || (pc.isLowerCase() && userColor == 1))
                                if (sameSide) selectedSq = sq
                                else {
                                    attemptMove(selectedSq, sq)
                                    selectedSq = -1
                                }
                            } else {
                                val pc = board.getOrNull(sq) ?: '.'
                                val mine = pc != '.' && ((pc.isUpperCase() && userColor == 0) || (pc.isLowerCase() && userColor == 1))
                                selectedSq = if (mine) sq else -1
                            }
                        },
                        onDragMove = { from, to -> attemptMove(from, to) },
                        modifier = Modifier
                            .width(maxBoardSide)
                            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                    )
                }

                HorizontalDivider(color = CoachColors.Border)

                // Scrollable prompt & explanation
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            pz.title,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            color = CoachColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "Puzzle ${pz.rating} · ${if (userColor == 0) "White" else "Black"}",
                            style = TabularMono.copy(fontSize = 11.sp),
                            color = CoachColors.TextMuted,
                            maxLines = 1
                        )
                    }
                    if (pz.note.isNotEmpty()) {
                        Text(pz.note, fontSize = 13.sp, color = CoachColors.TextSecondary, lineHeight = 19.sp)
                    }
                    if (feedback.isNotEmpty()) {
                        Text(
                            feedback,
                            fontSize = 13.sp,
                            color = if (solved) CoachColors.Accent else CoachColors.Warning,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 19.sp
                        )
                    }
                    if (solved || failed) {
                        pz.explanation.forEach { line ->
                            Text("• $line", fontSize = 13.sp, color = CoachColors.TextPrimary, lineHeight = 19.sp)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }

                // Pinned bottom controls
                HorizontalDivider(color = CoachColors.Border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoachColors.Surface)
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!solved && !failed) {
                        CompactActionButton(
                            label = "Hint (${hints}/3)",
                            onClick = {
                                val expected = pz.sol.getOrNull(step) ?: return@CompactActionButton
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
                                        hintArrows = listOf(ArrowDto(f, t, "#4FB864"))
                                        feedback = "Hint 3: Play $expected."
                                    }
                                }
                            }
                        )
                        CompactActionButton(
                            label = "Reveal",
                            onClick = {
                                failed = true
                                feedback = "Solution revealed."
                                vm.recordPuzzleResult(pz, solved = false, hintsUsed = 3)
                            }
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    CompactActionButton(
                        label = "Next puzzle",
                        primary = true,
                        onClick = { vm.loadNextPuzzle() }
                    )
                }
            }
        }
    }
}
