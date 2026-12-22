package com.chesscoach.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.TabularMono

@Composable
fun TrainScreen(vm: ChessCoachViewModel) {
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
            failed = false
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Tactics Trainer", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            Text(
                "Rating ${progress.puzzleRating} · Streak ${progress.streak}",
                style = TabularMono.copy(fontSize = 12.sp),
                color = CoachColors.Accent
            )
        }
        Text("$totalCount verified puzzles · adaptive rating", fontSize = 12.sp, color = CoachColors.TextMuted)

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            themes.forEach { t ->
                FilterChip(
                    selected = selectedTheme == t.id,
                    onClick = { vm.startPuzzleTheme(t.id, switchToTab = false) },
                    label = { Text(t.label, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CoachColors.AccentSoft,
                        selectedLabelColor = CoachColors.Accent
                    )
                )
            }
        }

        val pz = puzzle
        if (pz != null) {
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
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
            )

            Surface(color = CoachColors.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(pz.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = CoachColors.TextPrimary)
                        Text("Puzzle ${pz.rating}", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted)
                    }
                    if (pz.note.isNotEmpty()) Text(pz.note, fontSize = 13.sp, color = CoachColors.TextSecondary)
                    if (feedback.isNotEmpty()) {
                        Text(
                            feedback,
                            fontSize = 13.sp,
                            color = if (solved) CoachColors.Accent else CoachColors.Warning,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (solved || failed) {
                        pz.explanation.forEach { line ->
                            Text("\u2022 $line", fontSize = 13.sp, color = CoachColors.TextPrimary)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!solved && !failed) {
                            OutlinedButton(
                                onClick = {
                                    hints++
                                    val expected = pz.sol.getOrNull(step) ?: return@OutlinedButton
                                    val f = sqFromName(expected.substring(0, 2))
                                    val t = sqFromName(expected.substring(2, 4))
                                    when (hints) {
                                        1 -> feedback = "Hint 1: Theme is ${pz.themeLabels.joinToString(", ")}."
                                        2 -> { hintSq = f; feedback = "Hint 2: Move the piece on ${expected.substring(0, 2)}." }
                                        else -> {
                                            hintSq = f
                                            hintArrows = listOf(ArrowDto(f, t, "#2f9e44"))
                                            feedback = "Hint 3: Play $expected."
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) { Text("Hint (${hints}/3)", fontSize = 12.sp) }
                            TextButton(onClick = {
                                failed = true
                                feedback = "Solution revealed."
                                vm.recordPuzzleResult(pz, solved = false, hintsUsed = 3)
                            }) { Text("Reveal", color = CoachColors.TextMuted, fontSize = 12.sp) }
                        }
                        Spacer(Modifier.weight(1f))
                        Button(
                            onClick = { vm.loadNextPuzzle() },
                            colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
                        ) { Text("Next puzzle", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
