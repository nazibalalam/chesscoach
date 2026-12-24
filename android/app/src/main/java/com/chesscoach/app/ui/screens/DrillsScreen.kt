package com.chesscoach.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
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

/** Task 13: Guided review of up to 3 largest-drop flagged moves from a game. */
@Composable
fun GuidedReviewDialog(vm: ChessCoachViewModel) {
    val items by vm.guidedReviewItems.collectAsState()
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
        val seq = vm.getLegalMovesForFenAndMoves(item.beforeFen, emptyList())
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

    AlertDialog(
        onDismissRequest = vm::closeGuidedReview,
        containerColor = CoachColors.SurfaceElevated,
        shape = RoundedCornerShape(CoachDimens.RadiusLg),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Guided review", fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text("${index + 1} / ${items.size}", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.Accent)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChessBoardCanvas(
                    board = board,
                    flipped = userColor == 1,
                    interactive = !solved && !revealed && !inputLocked,
                    selectedSq = selectedSq,
                    legalTargets = legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet(),
                    inCheckSq = inCheckSq,
                    arrows = arrows,
                    wrongMoveFlashSq = flashSq,
                    canStartDrag = { sq ->
                        val pc = board.getOrNull(sq) ?: '.'
                        isPieceColor(pc, userColor)
                    },
                    isMoveAllowed = { f, t -> legalMoves.any { it.from == f && it.to == t } },
                    onSquareTap = { sq ->
                        if (selectedSq >= 0 && sq != selectedSq && legalMoves.any { it.from == selectedSq && it.to == sq }) {
                            tryMove(selectedSq, sq)
                        } else {
                            val pc = board.getOrNull(sq) ?: '.'
                            if (isPieceColor(pc, userColor)) selectedSq = sq
                            else if (selectedSq < 0) selectedSq = -1
                        }
                    },
                    onDragMove = { f, t -> tryMove(f, t) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                )
                Text(
                    feedback,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (solved) CoachColors.Accent else if (revealed) CoachColors.Warning else CoachColors.TextPrimary,
                    lineHeight = 19.sp
                )
                if (solved || revealed) {
                    item.explanation.forEach { line ->
                        Text("• $line", fontSize = 12.sp, color = CoachColors.TextSecondary, lineHeight = 18.sp)
                    }
                }
            }
        },
        confirmButton = {
            if (solved || revealed) {
                TextButton(onClick = {
                    if (index + 1 < items.size) index++
                    else vm.closeGuidedReview()
                }) {
                    Text(
                        if (index + 1 < items.size) "Next" else "Done",
                        color = CoachColors.Accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = vm::closeGuidedReview) {
                Text("Close", color = CoachColors.TextSecondary)
            }
        }
    )
}

/** Task 12: Mistake deck practice (spaced repetition 1d/3d/7d/retired; never changes rating or streak). */
@Composable
fun MistakeDeckSection(vm: ChessCoachViewModel) {
    val drills by vm.drills.collectAsState()
    val session by vm.mistakeDeckSession.collectAsState()
    val dueCount = remember(drills) { drills.dueMistakes().size }
    val activeCount = remember(drills) { drills.activeMistakes().size }
    val scope = rememberCoroutineScope()

    val currentItem = session?.current
    if (currentItem == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(CoachDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("My mistakes", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            Text(
                if (dueCount > 0) "$dueCount review${if (dueCount == 1) "" else "s"} due today · $activeCount active in your deck."
                else if (activeCount > 0) "Nothing due right now · $activeCount active in your deck."
                else "Run Review game on any game to save your mistakes here for spaced review.",
                fontSize = 13.sp,
                color = CoachColors.TextSecondary,
                lineHeight = 19.sp
            )
            Text(
                "Review schedule: 1 day → 3 days → 7 days → retired. Deck practice never changes your puzzle rating or streak.",
                fontSize = 12.sp,
                color = CoachColors.TextMuted,
                lineHeight = 18.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dueCount > 0) {
                    CompactActionButton("Review due ($dueCount)", primary = true, onClick = vm::startDueMistakeDrills)
                }
                if (activeCount > 0) {
                    CompactActionButton("Practise now", primary = dueCount == 0, onClick = vm::practiseAllActiveMistakes)
                }
            }
        }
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
        val seq = vm.getLegalMovesForFenAndMoves(currentItem.fen, emptyList())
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
            feedback = if (session?.updateSchedule == true && !hadWrongLegal) "Correct! Moved to the next review interval."
            else "Correct!"
            if (!hadWrongLegal) vm.recordMistakeDeckOutcome(currentItem, solved = true)
        } else {
            inputLocked = true
            val prevBoard = board
            board = applyUciToBoard(board, match.uci)
            flashSq = to
            feedback = "Not quite."
            if (!hadWrongLegal) {
                hadWrongLegal = true
                vm.recordMistakeDeckOutcome(currentItem, solved = false)
            }
            scope.launch {
                delay(600)
                board = prevBoard
                flashSq = -1
                inputLocked = false
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxBoardSide = min(maxWidth.value - 24f, maxHeight.value * 0.50f).coerceAtLeast(180f).dp
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (session?.updateSchedule == true) "Due review" else "Practice (no schedule change)",
                    fontSize = 12.sp,
                    color = CoachColors.Accent,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "${(session?.index ?: 0) + 1} / ${session?.queue?.size ?: 0}",
                    style = TabularMono.copy(fontSize = 12.sp),
                    color = CoachColors.TextMuted
                )
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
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
                        .width(maxBoardSide)
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                )
            }
            HorizontalDivider(color = CoachColors.Border, modifier = Modifier.padding(top = 8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(currentItem.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(feedback, fontSize = 13.sp, color = if (solved) CoachColors.Accent else CoachColors.Warning, fontWeight = FontWeight.Medium)
                if ((solved || revealed) && currentItem.explanation.isNotBlank()) {
                    currentItem.explanation.lines().forEach { line ->
                        Text("• $line", fontSize = 13.sp, color = CoachColors.TextSecondary, lineHeight = 19.sp)
                    }
                }
            }
            HorizontalDivider(color = CoachColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Surface)
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!solved && !revealed) {
                    CompactActionButton("Reveal", onClick = {
                        revealed = true
                        val expected = currentItem.sol.firstOrNull() ?: ""
                        if (expected.length >= 4) {
                            arrows = listOf(ArrowDto(sqFromName(expected.take(2)), sqFromName(expected.drop(2).take(2)), "#4FB864"))
                        }
                        if (!hadWrongLegal) {
                            hadWrongLegal = true
                            vm.recordMistakeDeckOutcome(currentItem, solved = false)
                        }
                    })
                }
                Spacer(Modifier.weight(1f))
                CompactActionButton("Next", primary = true, onClick = vm::advanceMistakeDeck)
            }
        }
    }
}

/** Task 16: Spot the threat — user drags an opponent piece to show what the opponent threatens. */
@Composable
fun ThreatDrillSection(vm: ChessCoachViewModel) {
    val drills by vm.drills.collectAsState()
    val queue by vm.threatDeckQueue.collectAsState()
    val updateSchedule by vm.threatUpdateSchedule.collectAsState()
    val dueCount = remember(drills) { drills.dueThreats().size }
    val activeCount = remember(drills) { drills.activeThreats().size }
    val scope = rememberCoroutineScope()

    val item = queue.firstOrNull()
    if (item == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(CoachDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Spot the threat", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            Text(
                if (dueCount > 0) "$dueCount due · $activeCount active."
                else "$activeCount active in your deck.",
                fontSize = 13.sp,
                color = CoachColors.TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dueCount > 0) CompactActionButton("Review due ($dueCount)", primary = true) { vm.startThreatDrills(true) }
                if (activeCount > 0) CompactActionButton("Practise now", primary = dueCount == 0) { vm.startThreatDrills(false) }
            }
        }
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

    // Construct FEN with opponent to move so legality matches opponent's threat move
    val oppTurnFen = remember(item.fen, oppColor) {
        val parts = item.fen.split(' ').toMutableList()
        if (parts.size >= 2) {
            parts[1] = if (oppColor == 0) "w" else "b"
            if (parts.size >= 4) parts[3] = "-"
            parts.joinToString(" ")
        } else item.fen
    }

    LaunchedEffect(item.id) {
        threats = vm.getThreatsAgainst(item.fen, item.victimColor)
        val seq = vm.getLegalMovesForFenAndMoves(oppTurnFen, emptyList())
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
            if (misses == 0) vm.recordThreatDeckOutcome(item, solved = true)
        } else {
            misses++
            flashSq = to
            if (misses == 1) {
                vm.recordThreatDeckOutcome(item, solved = false)
            }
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxBoardSide = min(maxWidth.value - 24f, maxHeight.value * 0.50f).coerceAtLeast(180f).dp
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (updateSchedule) "Due threat review" else "Threat practice",
                    fontSize = 12.sp,
                    color = CoachColors.Accent,
                    fontWeight = FontWeight.Medium
                )
                Text("${queue.size} left", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted)
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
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
                    modifier = Modifier
                        .width(maxBoardSide)
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                )
            }
            HorizontalDivider(color = CoachColors.Border, modifier = Modifier.padding(top = 8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Spot the threat", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(
                    feedback,
                    fontSize = 13.sp,
                    color = if (solved) CoachColors.Accent else CoachColors.Warning,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 19.sp
                )
                Text(
                    "Drag or tap an opponent piece (${if (oppColor == 0) "White" else "Black"}) to show their biggest threat.",
                    fontSize = 12.sp,
                    color = CoachColors.TextMuted
                )
            }
            HorizontalDivider(color = CoachColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Surface)
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                CompactActionButton("Next", primary = true, onClick = vm::advanceThreatDeck)
            }
        }
    }
}

/** Task 18: Opening repair — replay from start, opponent moves automatically, any listed book move passes. */
@Composable
fun OpeningRepairSection(vm: ChessCoachViewModel) {
    val drills by vm.drills.collectAsState()
    val queue by vm.openingDeckQueue.collectAsState()
    val updateSchedule by vm.openingUpdateSchedule.collectAsState()
    val dueCount = remember(drills) { drills.dueOpenings().size }
    val activeCount = remember(drills) { drills.activeOpenings().size }
    val scope = rememberCoroutineScope()

    val item = queue.firstOrNull()
    if (item == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(CoachDimens.SpaceLg),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Opening repair", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            Text(
                if (dueCount > 0) "$dueCount due · $activeCount active."
                else "$activeCount active in your deck.",
                fontSize = 13.sp,
                color = CoachColors.TextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dueCount > 0) CompactActionButton("Review due ($dueCount)", primary = true) { vm.startOpeningDrills(true) }
                if (activeCount > 0) CompactActionButton("Practise now", primary = dueCount == 0) { vm.startOpeningDrills(false) }
            }
        }
        return
    }

    var ply by remember(item.id) { mutableIntStateOf(0) }
    var board by remember(item.id) { mutableStateOf(parseFenBoard(item.startFen.ifBlank { "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" })) }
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
        val seq = vm.getLegalMovesForFenAndMoves(item.startFen, playedSoFar)
        if (seq.ok) {
            board = seq.board
            legalMoves = seq.moves
            inCheckSq = seq.inCheckSq
            if (playedSoFar.isNotEmpty()) {
                val lu = playedSoFar.last()
                lastFrom = sqFromName(lu.take(2))
                lastTo = sqFromName(lu.drop(2).take(2))
            }
            // Auto-play opponent's move during replay before departure ply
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
                feedback = if (ply == item.departurePly) "Now choose a book move instead of ${item.playedSan.ifBlank { "your game move" }}."
                else "Keep going."
            } else {
                flashSq = to
                feedback = "Follow the game moves first (expected ${expected.take(4)})."
                scope.launch { delay(350); flashSq = -1 }
            }
        } else {
            // At departure ply: match any listed book move (UCI or SAN-normalized)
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
                if (!hadMiss) vm.recordOpeningDeckOutcome(item, solved = true)
            } else {
                flashSq = to
                feedback = "Not a book move. Book moves here: ${item.theoryMoves.joinToString(", ")}."
                if (!hadMiss) {
                    hadMiss = true
                    vm.recordOpeningDeckOutcome(item, solved = false)
                }
                scope.launch { delay(400); flashSq = -1 }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxBoardSide = min(maxWidth.value - 24f, maxHeight.value * 0.50f).coerceAtLeast(180f).dp
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    if (updateSchedule) "Due opening repair" else "Opening repair",
                    fontSize = 12.sp,
                    color = CoachColors.Accent,
                    fontWeight = FontWeight.Medium
                )
                Text("${queue.size} left", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted)
            }
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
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
                    modifier = Modifier
                        .width(maxBoardSide)
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                )
            }
            HorizontalDivider(color = CoachColors.Border, modifier = Modifier.padding(top = 8.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (ply < item.departurePly) "Replay move ${ply + 1} of ${item.departurePly}" else "Find a book move",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoachColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    feedback,
                    fontSize = 13.sp,
                    color = if (solved) CoachColors.Accent else CoachColors.Warning,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 19.sp
                )
            }
            HorizontalDivider(color = CoachColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Surface)
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.End
            ) {
                CompactActionButton("Next", primary = true, onClick = vm::advanceOpeningDeck)
            }
        }
    }
}
