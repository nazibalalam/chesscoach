package com.chesscoach.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.AppTab
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.HorizontalEvalBar
import com.chesscoach.app.ui.components.PromotionPickerDialog
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.parseHexColor

@Composable
fun PlayReviewScreen(
    vm: ChessCoachViewModel,
    onOpenPgn: () -> Unit,
    onOpenFen: () -> Unit,
    onSavePgn: (annotated: Boolean) -> Unit,
) {
    val snap by vm.snapshot.collectAsState()
    val selSq by vm.selectedSq.collectAsState()
    val legalFromSel by vm.legalFromSelected.collectAsState()
    val promo by vm.pendingPromo.collectAsState()
    val engineError by vm.engineError.collectAsState()
    val thinking by vm.engineThinking.collectAsState()
    val revProg by vm.reviewProgress.collectAsState()
    val hint by vm.hint.collectAsState()
    val posAnalysis by vm.posAnalysis.collectAsState()
    val threatsHtml by vm.threatsHtml.collectAsState()
    val summary by vm.summary.collectAsState()

    var newGameMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Slim eval bar
        HorizontalEvalBar(winPctWhite = snap.evalWinPct, evalText = snap.evalText)

        // Chessboard anchor (portrait full width)
        ChessBoardCanvas(
            board = snap.board,
            flipped = snap.flipped,
            interactive = !snap.previewing,
            lastFrom = snap.lastFrom,
            lastTo = snap.lastTo,
            selectedSq = selSq,
            legalTargets = legalFromSel.map { it.to }.toSet(),
            hintSq = snap.hintSq,
            arrows = snap.arrows,
            badgeSq = snap.badgeSq,
            badgeText = snap.badgeText,
            badgeColor = snap.badgeColor,
            onSquareTap = vm::onSquareTap,
            onDragMove = vm::onDragMove,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
        )

        // Status line
        val statusText = when {
            engineError != null -> "Stockfish unavailable · static coaching ready"
            !snap.coachReady && !snap.oppReady -> "Starting Stockfish…"
            revProg != null -> "Reviewing game… ${revProg!!.first}/${revProg!!.second}"
            snap.gameOver -> when (snap.gameStatus) {
                "checkmate" -> "Checkmate · ${if (snap.stm == 0) "Black" else "White"} wins"
                "stalemate" -> "Draw · stalemate"
                else -> "Draw"
            }
            snap.mode == "play" -> if (thinking) "Stockfish is thinking…" else if (snap.stm == snap.human) "Your move" else "Waiting for Stockfish…"
            else -> "${if (snap.stm == 0) "White" else "Black"} to move · Analysis board"
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                statusText,
                fontSize = 13.sp,
                color = if (engineError != null) CoachColors.Warning else CoachColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val levelNames = listOf("Beginner", "Intermediate", "Advanced")
            Text(
                levelNames.getOrElse(snap.level) { "Beginner" },
                fontSize = 12.sp,
                color = CoachColors.Accent,
                modifier = Modifier
                    .clickable { vm.setLevel((snap.level + 1) % 3) }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        revProg?.let { (cur, total) ->
            LinearProgressIndicator(
                progress = { if (total > 0) cur.toFloat() / total.toFloat() else 0f },
                modifier = Modifier.fillMaxWidth(),
                color = CoachColors.Accent,
                trackColor = CoachColors.SurfaceElevated
            )
        }

        engineError?.let { err ->
            Surface(color = Color(0xFF3A2D1E), shape = RoundedCornerShape(8.dp)) {
                Text(
                    err,
                    fontSize = 12.sp,
                    color = Color(0xFFF2D28B),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        // Line preview bar
        if (snap.previewing) {
            Surface(color = CoachColors.SurfaceElevated, shape = RoundedCornerShape(8.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Preview:", fontSize = 12.sp, color = CoachColors.TextMuted)
                        snap.previewMoves.forEach { pm ->
                            Text(
                                pm.label,
                                fontSize = 12.sp,
                                fontWeight = if (pm.index == snap.previewIdx) FontWeight.Bold else FontWeight.Normal,
                                color = if (pm.index == snap.previewIdx) CoachColors.AccentBlue else CoachColors.TextPrimary,
                                modifier = Modifier.clickable { vm.stepPreview(pm.index - snap.previewIdx) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { vm.stepPreview(-1) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("Back", fontSize = 12.sp) }
                        OutlinedButton(onClick = { vm.stepPreview(+1) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text("Next", fontSize = 12.sp) }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = vm::endPreview) { Text("Return to game", color = CoachColors.Accent, fontSize = 12.sp) }
                    }
                }
            }
        }

        // Move navigation row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row {
                IconButton(onClick = { vm.goTo(0) }) { Icon(Icons.Default.FirstPage, "First move", tint = CoachColors.TextSecondary) }
                IconButton(onClick = vm::stepBack) { Icon(Icons.Default.ChevronLeft, "Previous move", tint = CoachColors.TextSecondary) }
                IconButton(onClick = vm::stepFwd) { Icon(Icons.Default.ChevronRight, "Next move", tint = CoachColors.TextSecondary) }
                IconButton(onClick = { vm.goTo(snap.totalPlies) }) { Icon(Icons.Default.LastPage, "Last move", tint = CoachColors.TextSecondary) }
            }
            Row {
                IconButton(onClick = vm::undo) { Icon(Icons.Default.Undo, "Undo", tint = CoachColors.TextSecondary) }
                IconButton(onClick = vm::flipBoard) { Icon(Icons.Default.SwapVert, "Flip board", tint = CoachColors.TextSecondary) }
                Box {
                    TextButton(onClick = { newGameMenu = true }) { Text("New", color = CoachColors.Accent) }
                    DropdownMenu(expanded = newGameMenu, onDismissRequest = { newGameMenu = false }, containerColor = CoachColors.SurfaceElevated) {
                        DropdownMenuItem(text = { Text("Play White vs Stockfish") }, onClick = { newGameMenu = false; vm.newGame(true, 0) })
                        DropdownMenuItem(text = { Text("Play Black vs Stockfish") }, onClick = { newGameMenu = false; vm.newGame(true, 1) })
                        DropdownMenuItem(text = { Text("Analysis board") }, onClick = { newGameMenu = false; vm.newGame(false, 0) })
                        HorizontalDivider(color = CoachColors.Border)
                        DropdownMenuItem(text = { Text("Open PGN…") }, onClick = { newGameMenu = false; onOpenPgn() })
                        DropdownMenuItem(text = { Text("Load FEN…") }, onClick = { newGameMenu = false; onOpenFen() })
                        DropdownMenuItem(text = { Text("Save PGN…") }, onClick = { newGameMenu = false; onSavePgn(false) })
                        DropdownMenuItem(text = { Text("Export annotated PGN…") }, onClick = { newGameMenu = false; onSavePgn(true) })
                    }
                }
            }
        }

        // Scrollable action buttons
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = vm::runFullReview,
                colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) { Text("Review game", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            OutlinedButton(onClick = vm::requestHint, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Hint", fontSize = 12.sp) }
            OutlinedButton(onClick = vm::analyzePosition, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Analyze", fontSize = 12.sp) }
            OutlinedButton(onClick = vm::showThreats, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Threats", fontSize = 12.sp) }
            OutlinedButton(onClick = vm::showSummary, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Summary", fontSize = 12.sp) }
            OutlinedButton(onClick = vm::retryMistakes, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) { Text("Retry mistakes", fontSize = 12.sp) }
        }

        // Move strip
        if (snap.moves.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Surface, RoundedCornerShape(8.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                snap.moves.forEach { m ->
                    val active = (m.ply + 1) == snap.cursor
                    val label = (if (m.stm == 0) "${m.fullmove}. " else "") + m.san + m.symbol
                    val textColor = when {
                        active -> Color.White
                        m.reviewed && (m.cls == "Brilliant" || m.cls == "Great" || m.cls == "Inaccuracy" || m.cls == "Mistake" || m.cls == "Blunder") -> parseHexColor(m.color)
                        else -> CoachColors.TextSecondary
                    }
                    Text(
                        label,
                        style = TabularMono.copy(fontSize = 13.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
                        color = textColor,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) Color(0xFF2D5A8A) else Color.Transparent)
                            .clickable { vm.goTo(m.ply + 1) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // Evaluation graph
        if (snap.evalGraph.size >= 2) {
            EvalGraph(
                evalGraph = snap.evalGraph,
                moves = snap.moves,
                cursor = snap.cursor,
                onPickPly = vm::goTo
            )
        }

        // Coaching card
        Surface(color = CoachColors.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    hint != null -> {
                        val h = hint!!
                        Text(if (h.level == 1) "Hint" else "Best move: ${h.san} (${h.evalText})", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = CoachColors.Accent)
                        if (h.reason.isNotEmpty()) Text(h.reason, fontSize = 14.sp, color = CoachColors.TextPrimary)
                        if (h.line.isNotEmpty()) Text("Line: ${h.line}", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextSecondary)
                    }
                    posAnalysis != null -> {
                        val pa = posAnalysis!!
                        Text("Position analysis · ${pa.evalText}", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = CoachColors.TextPrimary)
                        Text("${pa.words.replaceFirstChar { it.uppercase() }}. ${if (pa.sideToMove == 0) "White" else "Black"} to move.", fontSize = 14.sp, color = CoachColors.TextSecondary)
                        if (pa.pressureWhite.isNotEmpty()) Text("White under pressure: ${pa.pressureWhite.joinToString(", ")}", fontSize = 12.sp, color = CoachColors.Warning)
                        if (pa.pressureBlack.isNotEmpty()) Text("Black under pressure: ${pa.pressureBlack.joinToString(", ")}", fontSize = 12.sp, color = CoachColors.Warning)
                        HorizontalDivider(color = CoachColors.Border)
                        pa.lines.forEach { ln ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(ln.san, fontWeight = FontWeight.Bold, color = CoachColors.Accent)
                                    Text(ln.evalText, style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted)
                                }
                                Text(ln.pvText, style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextSecondary)
                                if (ln.idea.isNotEmpty()) Text(ln.idea, fontSize = 12.sp, fontStyle = FontStyle.Italic, color = CoachColors.TextSecondary)
                            }
                        }
                    }
                    threatsHtml != null -> {
                        Text(simpleHtmlToAnnotated(threatsHtml!!), fontSize = 14.sp, color = CoachColors.TextPrimary)
                        Text("Red arrows on the board show the opponent's threats.", fontSize = 12.sp, color = CoachColors.TextMuted)
                    }
                    summary != null -> SummaryCard(summary!!, vm)
                    snap.review != null -> ReviewCard(snap.review!!, vm)
                    else -> {
                        if (snap.prevUserReview != null) {
                            Text("Feedback on your last move", fontSize = 12.sp, color = CoachColors.TextMuted)
                            ReviewCard(snap.prevUserReview!!, vm)
                            HorizontalDivider(color = CoachColors.Border)
                        }
                        if (snap.oppWarnings.isNotEmpty() || snap.oppOpportunity.isNotEmpty()) {
                            snap.oppWarnings.forEach { Text("Watch out: $it", fontSize = 13.sp, color = CoachColors.Warning) }
                            if (snap.oppOpportunity.isNotEmpty()) Text(snap.oppOpportunity, fontSize = 13.sp, color = CoachColors.Accent)
                        } else if (snap.totalPlies == 0) {
                            Text(
                                if (snap.mode == "play") "Game on — make your move." else "Analysis board",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = CoachColors.TextPrimary
                            )
                            Text(
                                "Tap a piece then a destination square, or drag directly on the board. Tap New to play Stockfish or load a PGN.",
                                fontSize = 14.sp,
                                color = CoachColors.TextSecondary
                            )
                        } else {
                            Text("Move not analysed yet. Tap Review game to evaluate every move with plain-English explanations.", fontSize = 14.sp, color = CoachColors.TextSecondary)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }

    promo?.let {
        PromotionPickerDialog(
            isWhite = snap.stm == 0,
            onSelect = vm::submitPromotion,
            onDismiss = vm::cancelPromotion
        )
    }
}

@Composable
private fun ReviewCard(r: ReviewDto, vm: ChessCoachViewModel) {
    val col = parseHexColor(r.color, CoachColors.TextPrimary)
    val bad = r.cls == "Inaccuracy" || r.cls == "Mistake" || r.cls == "Blunder"
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${r.label}${r.symbol}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = CoachColors.TextPrimary)
        Text(r.cls, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = col)
        if (r.confirmed) Text("· verified deeper", fontSize = 11.sp, color = CoachColors.TextMuted)
    }
    if (r.summary.isNotEmpty()) Text(r.summary, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = CoachColors.TextPrimary)
    if (r.special.isNotEmpty()) {
        Surface(color = if (r.cls == "Book") Color(0xFF3A3226) else Color(0xFF1A2F3A), shape = RoundedCornerShape(8.dp)) {
            Text(
                r.special + (if (r.book && r.openingIdea.isNotEmpty()) "\n${r.openingIdea}" else ""),
                fontSize = 13.sp,
                color = CoachColors.TextPrimary,
                modifier = Modifier.padding(10.dp)
            )
        }
    }
    if (r.evalBeforePlain.isNotEmpty() || r.evalAfterPlain.isNotEmpty()) {
        Surface(color = CoachColors.SurfaceElevated, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Before: ${r.evalBeforePlain}", fontSize = 12.sp, color = CoachColors.TextSecondary)
                Text(
                    "After: ${r.evalAfterPlain}" + (if (r.drop >= 1.0) " (${kotlin.math.round(r.drop).toInt()}% lower win chance)" else ""),
                    fontSize = 12.sp,
                    color = CoachColors.TextPrimary
                )
            }
        }
    }
    SectionList("What happened", r.what, CoachColors.Warning)
    SectionList(if (bad) "Why it matters" else "Why it works", r.why, if (bad) CoachColors.Mistake else CoachColors.Accent)
    if (!bad) SectionList("What it threatens", r.idea, CoachColors.AccentBlue)
    SectionList(if (bad) "What to do instead" else "Note", r.fix, CoachColors.Accent)
    if (r.threatsAfter.isNotEmpty()) {
        Text("Watch out next: after this move the opponent ${r.threatsAfter.first()}.", fontSize = 13.sp, color = CoachColors.Warning)
    }
    if (r.lesson.isNotEmpty() && (bad || r.cls == "Brilliant" || r.cls == "Great")) {
        Surface(color = CoachColors.AccentSoft, shape = RoundedCornerShape(8.dp)) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text("Lesson", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
                Text(r.lesson, fontSize = 13.sp, color = CoachColors.TextPrimary)
            }
        }
    }
    if (r.think.isNotEmpty() && bad) {
        Surface(color = Color(0xFF332B40), shape = RoundedCornerShape(8.dp)) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text("Ask yourself next time", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC5AEF5))
                Text(r.think, fontSize = 13.sp, color = CoachColors.TextPrimary)
            }
        }
    }
    if (r.alts.isNotEmpty()) {
        Text("Alternatives (tap to preview)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextSecondary)
        r.alts.forEach { al ->
            Row(
                modifier = Modifier.fillMaxWidth().clickable { vm.startPreview("alt", r.ply, al.index) }.padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(al.san, fontWeight = FontWeight.SemiBold, color = CoachColors.AccentBlue, fontSize = 13.sp)
                Text("(${al.eval})", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted)
                if (al.idea.isNotEmpty()) Text(al.idea, fontSize = 12.sp, color = CoachColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        if (r.hasBestPv && (!r.isBest || r.cls == "Brilliant" || r.cls == "Great")) {
            TextButton(onClick = { vm.startPreview("best", r.ply) }) { Text("Preview better line", color = CoachColors.AccentBlue, fontSize = 12.sp) }
        }
        if (bad && r.hasAfterPv) {
            TextButton(onClick = { vm.startPreview("played", r.ply) }) { Text("See punishment", color = CoachColors.Danger, fontSize = 12.sp) }
        }
        if (bad) {
            TextButton(onClick = vm::toggleBestArrow) { Text("Toggle arrows", color = CoachColors.TextMuted, fontSize = 12.sp) }
        }
        TextButton(onClick = { vm.selectTab(AppTab.ASK) }) { Text("Ask coach", color = CoachColors.TextMuted, fontSize = 12.sp) }
    }
    if (r.terms.isNotEmpty()) {
        HorizontalDivider(color = CoachColors.Border)
        Text("Terms used", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextSecondary)
        r.terms.forEach { t ->
            Text("${t.title} — ${t.text}", fontSize = 12.sp, color = CoachColors.TextMuted)
        }
    }
}

@Composable
private fun SectionList(title: String, items: List<String>, color: Color) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = color)
        items.forEach { line -> Text("\u2022 $line", fontSize = 13.sp, color = CoachColors.TextPrimary) }
    }
}

@Composable
private fun SummaryCard(s: GameSummaryDto, vm: ChessCoachViewModel) {
    if (!s.hasAnyReview) {
        Text("No analysed moves yet — tap Review game.", fontSize = 14.sp, color = CoachColors.TextSecondary)
        return
    }
    Text("Game Story & Summary", fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = CoachColors.TextPrimary)
    Text(s.resultText, fontSize = 14.sp, color = CoachColors.TextSecondary)
    if (s.decisivePly >= 0) {
        Text(
            "Decisive moment: ${s.decisiveLabel} (${s.decisiveWinner} took control)",
            fontSize = 13.sp,
            color = CoachColors.AccentBlue,
            modifier = Modifier.clickable { vm.goTo(s.decisivePly + 1) }
        )
    }
    s.sides.forEach { side ->
        HorizontalDivider(color = CoachColors.Border)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${if (side.color == 0) "White" else "Black"} (${side.playerName})", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                String.format("%.1f%% acc · %d cpl", side.accuracy, side.avgCpLoss),
                style = TabularMono.copy(fontSize = 13.sp),
                color = CoachColors.Accent
            )
        }
        val c = side.counts
        if (c.size >= 9) {
            Text(
                "${c[0]}!! · ${c[1]}! · ${c[2] + c[3]} best/exc · ${c[5]} book · ${c[6]} inacc · ${c[7]} mist · ${c[8]} blund",
                style = TabularMono.copy(fontSize = 12.sp),
                color = CoachColors.TextSecondary
            )
        }
        if (side.critical.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                Text("Key moments:", fontSize = 12.sp, color = CoachColors.TextMuted)
                side.critical.forEach { cm ->
                    Text(
                        cm.label,
                        fontSize = 12.sp,
                        color = parseHexColor(cm.color),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { vm.goTo(cm.ply + 1) }
                    )
                }
            }
        }
        side.advice.forEach { (txt, cnt) ->
            Text("\u2022 $txt (${cnt}x)", fontSize = 12.sp, color = CoachColors.TextSecondary)
        }
    }
    HorizontalDivider(color = CoachColors.Border)
    TextButton(onClick = vm::retryMistakes) { Text("Retry your mistakes as puzzles", color = CoachColors.Accent) }
    s.recommendations.forEach { rec ->
        Column(modifier = Modifier.fillMaxWidth().clickable { vm.handleActionLink(rec.action, rec.arg) }.padding(vertical = 3.dp)) {
            Text(rec.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.AccentBlue)
            Text(rec.detail, fontSize = 12.sp, color = CoachColors.TextSecondary)
        }
    }
}
