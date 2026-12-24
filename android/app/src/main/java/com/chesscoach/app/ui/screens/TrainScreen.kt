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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

@Composable
fun TrainScreen(vm: ChessCoachViewModel) {
    val section by vm.trainSection.collectAsState()
    val drills by vm.drills.collectAsState()

    val mistakeDue = remember(drills) { drills.dueMistakes().size }
    val hasThreats = remember(drills) { drills.activeThreats().isNotEmpty() }
    val hasOpenings = remember(drills) { drills.activeOpenings().isNotEmpty() }

    val availableTabs = buildList {
        add(TrainSection.PUZZLES to "Puzzles")
        add(TrainSection.QUIZ to "Quiz")
        add(TrainSection.MISTAKES to if (mistakeDue > 0) "My mistakes ($mistakeDue)" else "My mistakes")
        if (hasThreats) add(TrainSection.THREATS to "Spot the threat")
        if (hasOpenings) add(TrainSection.OPENINGS to "Opening repair")
    }

    LaunchedEffect(hasThreats, hasOpenings, section) {
        if ((section == TrainSection.THREATS && !hasThreats) ||
            (section == TrainSection.OPENINGS && !hasOpenings)
        ) {
            vm.selectTrainSection(TrainSection.PUZZLES)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.ScreenBackground)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoachColors.Surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            availableTabs.forEach { (item, label) ->
                val selected = section == item
                Box(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .background(if (selected) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                        .border(
                            width = 1.dp,
                            color = if (selected) CoachColors.Accent.copy(alpha = 0.7f) else CoachColors.Border,
                            shape = RoundedCornerShape(CoachDimens.RadiusSm)
                        )
                        .clickable { vm.selectTrainSection(item) }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) CoachColors.Accent else CoachColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }
        HorizontalDivider(color = CoachColors.Border)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (section) {
                TrainSection.PUZZLES -> PuzzlesSection(vm)
                TrainSection.QUIZ -> QuizContent(vm)
                TrainSection.MISTAKES -> MistakeDeckSection(vm)
                TrainSection.THREATS -> ThreatDrillSection(vm)
                TrainSection.OPENINGS -> OpeningRepairSection(vm)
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
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (puzzle == null) vm.startPuzzleTheme(selectedTheme, switchToTab = false)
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

    // Fetch exact legal moves from C++ bridge whenever puzzle position advances (Task 6)
    LaunchedEffect(puzzle?.id, playedUcis) {
        val pz = puzzle ?: return@LaunchedEffect
        val seq = vm.getLegalMovesForFenAndMoves(pz.fen, playedUcis)
        if (seq.ok) {
            board = seq.board
            legalMoves = seq.moves
            inCheckSq = seq.inCheckSq
        }
    }

    fun attemptMove(from: Int, to: Int) {
        val pz = puzzle ?: return
        if (solved || failed || inputLocked) return

        // Task 6: Illegal moves are blocked before touching feedback or puzzle rating!
        val legalMatch = legalMoves.firstOrNull { it.from == from && it.to == to } ?: return

        val expected = pz.sol.getOrNull(step) ?: return
        val candidateBase = sqToUci(from) + sqToUci(to)
        val ok = expected.startsWith(candidateBase) ||
            (step == 0 && pz.accepted.any { it.startsWith(candidateBase) })

        if (!ok) {
            // Task 6: Show wrong legal move for 600ms, slide back, show "Not quite", record failure ONLY on first wrong legal move!
            inputLocked = true
            val prevBoard = board
            board = applyUciToBoard(board, legalMatch.uci)
            flashSq = to
            selectedSq = -1
            feedback = "Not quite."
            if (!recordedFailure) {
                recordedFailure = true
                vm.recordPuzzleResult(pz, solved = false, hintsUsed = hints)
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
            if (!recordedFailure) {
                vm.recordPuzzleResult(pz, solved = true, hintsUsed = hints)
            }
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
                if (!recordedFailure) {
                    vm.recordPuzzleResult(pz, solved = true, hintsUsed = hints)
                }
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
                    Text("$totalCount verified puzzles", fontSize = 12.sp, color = CoachColors.TextMuted, maxLines = 1)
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
                                if (!recordedFailure) {
                                    recordedFailure = true
                                    vm.recordPuzzleResult(pz, solved = false, hintsUsed = 3)
                                }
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
