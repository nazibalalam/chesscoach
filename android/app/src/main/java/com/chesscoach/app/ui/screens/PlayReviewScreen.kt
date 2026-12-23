package com.chesscoach.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.GameTabState
import com.chesscoach.app.PlayPanelTab
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.PromotionPickerDialog
import com.chesscoach.app.ui.components.SegmentedControl
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.components.VerticalEvalBar
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.moveClassColor
import com.chesscoach.app.ui.theme.parseHexColor
import kotlin.math.min
import kotlin.math.round

@Composable
fun PlayReviewScreen(
    vm: ChessCoachViewModel,
    onOpenPgn: (newTab: Boolean) -> Unit,
    onPastePgn: (newTab: Boolean) -> Unit,
    onOpenFen: (newTab: Boolean) -> Unit,
    onSavePgn: (annotated: Boolean) -> Unit,
) {
    val gameTabs by vm.gameTabs.collectAsState()
    val activeTabId by vm.activeTabId.collectAsState()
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
    val askHistory by vm.askHistory.collectAsState()
    val askLoading by vm.askLoading.collectAsState()
    val panelTab by vm.playPanelTab.collectAsState()

    var newGameMenu by remember { mutableStateOf(false) }
    var showNewTabDialog by remember { mutableStateOf(false) }
    var forceShowBoardOnIme by remember { mutableStateOf(false) }

    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val collapseBoardForKeyboard = imeVisible && panelTab == PlayPanelTab.ASK && !forceShowBoardOnIme

    LaunchedEffect(imeVisible) {
        if (!imeVisible) forceShowBoardOnIme = false
    }

    val statusText = when {
        engineError != null -> "Stockfish unavailable · static coach active"
        !snap.coachReady && !snap.oppReady -> "Starting Stockfish…"
        revProg != null -> "Reviewing ${revProg!!.first}/${revProg!!.second}…"
        snap.gameOver -> when (snap.gameStatus) {
            "checkmate" -> "Checkmate · ${if (snap.stm == 0) "Black" else "White"} wins"
            "stalemate" -> "Draw · stalemate"
            else -> "Draw"
        }
        snap.mode == "play" -> when {
            thinking -> "Stockfish thinking…"
            snap.stm == snap.human -> "Your turn"
            else -> "Waiting for opponent…"
        }
        else -> "${if (snap.stm == 0) "White" else "Black"} to move"
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.Background)
    ) {
        // Reserve room for the 24dp vertical eval bar + 6dp gap beside the board
        val maxBoardSide = min(maxWidth.value - 54f, maxHeight.value * 0.48f).coerceAtLeast(180f).dp

        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Multi-game tab strip
            GameTabStrip(
                tabs = gameTabs,
                activeId = activeTabId,
                onSelect = vm::switchGameTab,
                onClose = vm::closeGameTab,
                onAdd = { showNewTabDialog = true },
            )

            // 2. Pinned Vertical Eval Bar + Chessboard (gracefully collapses when typing in Ask!)
            if (collapseBoardForKeyboard) {
                MiniPositionBar(
                    evalText = snap.evalText.ifBlank { "0.0" },
                    lastMoveLabel = snap.moves.getOrNull(snap.cursor - 1)?.let { "${it.fullmove}${if (it.stm == 0) ". " else "… "}${it.san}" } ?: "Start",
                    statusText = statusText,
                    onShowBoard = { forceShowBoardOnIme = true }
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerticalEvalBar(
                        winPctWhite = snap.evalWinPct,
                        evalText = snap.evalText,
                        flipped = snap.flipped,
                        modifier = Modifier.height(maxBoardSide)
                    )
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
                        modifier = Modifier
                            .size(maxBoardSide)
                            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                    )
                }
            }

            // 3. Compact status + transport bar (or variation preview bar)
            if (snap.previewing) {
                PreviewTransportBar(
                    moves = snap.previewMoves.map { it.index to it.label },
                    currentIdx = snap.previewIdx,
                    onStep = vm::stepPreview,
                    onDone = vm::endPreview,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoachColors.Surface)
                ) {
                    HorizontalDivider(color = CoachColors.Border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CoachDimens.SpaceMd, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            statusText,
                            fontSize = 12.sp,
                            color = if (engineError != null) CoachColors.Warning else CoachColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        val levelNames = listOf("Beginner", "Intermediate", "Advanced")
                        Text(
                            levelNames.getOrElse(snap.level) { "Beginner" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CoachColors.Accent,
                            maxLines = 1,
                            modifier = Modifier
                                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                                .clickable { vm.setLevel((snap.level + 1) % 3) }
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    revProg?.let { (cur, total) ->
                        LinearProgressIndicator(
                            progress = { if (total > 0) cur.toFloat() / total.toFloat() else 0f },
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            color = CoachColors.Accent,
                            trackColor = CoachColors.SurfaceElevated
                        )
                    }
                    // Single-row balanced transport buttons (zero wrapping on 360dp phones)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { vm.goTo(0) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.FirstPage, "First move", tint = CoachColors.TextSecondary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = vm::stepBack, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.ChevronLeft, "Previous move", tint = CoachColors.TextSecondary, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = vm::stepFwd, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.ChevronRight, "Next move", tint = CoachColors.TextSecondary, modifier = Modifier.size(22.dp))
                        }
                        IconButton(onClick = { vm.goTo(snap.totalPlies) }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.LastPage, "Last move", tint = CoachColors.TextSecondary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = vm::undo, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Undo", tint = CoachColors.TextSecondary, modifier = Modifier.size(19.dp))
                        }
                        IconButton(onClick = vm::flipBoard, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Default.SwapVert, "Flip board", tint = CoachColors.TextSecondary, modifier = Modifier.size(20.dp))
                        }
                        Box {
                            IconButton(onClick = { newGameMenu = true }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Default.MoreVert, "Game options", tint = CoachColors.Accent, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = newGameMenu,
                                onDismissRequest = { newGameMenu = false },
                                containerColor = CoachColors.SurfaceElevated
                            ) {
                                DropdownMenuItem(text = { Text("Play White vs Stockfish", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; vm.newGame(true, 0) })
                                DropdownMenuItem(text = { Text("Play Black vs Stockfish", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; vm.newGame(true, 1) })
                                DropdownMenuItem(text = { Text("Analysis board", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; vm.newGame(false, 0) })
                                HorizontalDivider(color = CoachColors.Border)
                                DropdownMenuItem(text = { Text("Paste PGN here", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; onPastePgn(false) })
                                DropdownMenuItem(text = { Text("Paste PGN in new tab", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; onPastePgn(true) })
                                DropdownMenuItem(text = { Text("Open PGN file", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; onOpenPgn(false) })
                                DropdownMenuItem(text = { Text("Load FEN here", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; onOpenFen(false) })
                                HorizontalDivider(color = CoachColors.Border)
                                DropdownMenuItem(text = { Text("Save PGN", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; onSavePgn(false) })
                                DropdownMenuItem(text = { Text("Export annotated PGN", color = CoachColors.TextPrimary) }, onClick = { newGameMenu = false; onSavePgn(true) })
                            }
                        }
                    }
                    HorizontalDivider(color = CoachColors.Border)
                }
            }

            // 4. Integrated Lower Panel Switcher: Coach | Moves | Ask | Summary
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Background)
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp)
            ) {
                SegmentedControl(
                    items = listOf(
                        PlayPanelTab.COACH to "Coach",
                        PlayPanelTab.MOVES to "Moves",
                        PlayPanelTab.ASK to "Ask",
                        PlayPanelTab.SUMMARY to "Summary",
                    ),
                    selected = panelTab,
                    onSelect = { selected ->
                        vm.selectPlayPanelTab(selected)
                        if (selected == PlayPanelTab.SUMMARY && summary == null) vm.showSummary()
                    }
                )
            }

            // 5. Scrollable Lower Panel Body (board stays fixed!)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (panelTab) {
                    PlayPanelTab.COACH -> CoachPanelBody(
                        snap = snap,
                        hint = hint,
                        posAnalysis = posAnalysis,
                        threatsHtml = threatsHtml,
                        engineError = engineError,
                        vm = vm,
                    )
                    PlayPanelTab.MOVES -> MovesPanelBody(
                        moves = snap.moves,
                        evalGraph = snap.evalGraph,
                        cursor = snap.cursor,
                        openingName = snap.openingName,
                        onPickPly = vm::goTo,
                    )
                    PlayPanelTab.ASK -> AskPanelBody(
                        history = askHistory,
                        loading = askLoading,
                        onAsk = vm::askCoach,
                        onAction = vm::handleActionLink,
                    )
                    PlayPanelTab.SUMMARY -> SummaryPanelBody(
                        s = summary,
                        vm = vm,
                    )
                }
            }
        }
    }

    if (showNewTabDialog) {
        NewGameTabDialog(
            canAddMore = gameTabs.size < 6,
            onDismiss = { showNewTabDialog = false },
            onPlayWhite = { showNewTabDialog = false; vm.createNewTab(true, 0) },
            onPlayBlack = { showNewTabDialog = false; vm.createNewTab(true, 1) },
            onAnalysis = { showNewTabDialog = false; vm.createNewTab(false, 0) },
            onOpenPgnNewTab = { showNewTabDialog = false; onPastePgn(true) },
            onOpenFenNewTab = { showNewTabDialog = false; onOpenFen(true) },
        )
    }

    promo?.let {
        PromotionPickerDialog(
            isWhite = snap.stm == 0,
            onSelect = vm::submitPromotion,
            onDismiss = vm::cancelPromotion,
        )
    }
}

@Composable
private fun GameTabStrip(
    tabs: List<GameTabState>,
    activeId: String,
    onSelect: (String) -> Unit,
    onClose: (String) -> Unit,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(CoachDimens.TabStripHeight)
            .background(CoachColors.Surface)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { t ->
                val isActive = t.id == activeId
                Column(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .background(if (isActive) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                        .border(
                            width = 1.dp,
                            color = if (isActive) CoachColors.Accent.copy(alpha = 0.55f) else CoachColors.Border,
                            shape = RoundedCornerShape(CoachDimens.RadiusSm)
                        )
                        .clickable { onSelect(t.id) },
                    verticalArrangement = Arrangement.Center
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = if (tabs.size > 1) 4.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            t.label,
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isActive) CoachColors.Accent else CoachColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 128.dp)
                        )
                        if (tabs.size > 1) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close ${t.label}",
                                tint = CoachColors.TextMuted,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onClose(t.id) }
                                    .padding(1.dp)
                            )
                        }
                    }
                    if (t.reviewProgress != null) {
                        val (c, tot) = t.reviewProgress
                        LinearProgressIndicator(
                            progress = { if (tot > 0) c.toFloat() / tot.toFloat() else 0f },
                            modifier = Modifier.fillMaxWidth().height(2.dp),
                            color = CoachColors.Accent,
                            trackColor = Color.Transparent
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                .background(CoachColors.SurfaceElevated)
                .border(1.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                .clickable(onClick = onAdd),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Add, contentDescription = "New game tab", tint = CoachColors.Accent, modifier = Modifier.size(18.dp))
        }
    }
    HorizontalDivider(color = CoachColors.Border)
}

@Composable
private fun MiniPositionBar(
    evalText: String,
    lastMoveLabel: String,
    statusText: String,
    onShowBoard: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoachColors.SurfaceElevated)
            .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (evalText.isNotEmpty()) {
            Text(evalText, style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = CoachColors.Accent, maxLines = 1)
        }
        Text(
            "$lastMoveLabel · $statusText",
            fontSize = 12.sp,
            color = CoachColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            "Show board",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = CoachColors.AccentBlue,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                .clickable(onClick = onShowBoard)
                .padding(horizontal = 6.dp, vertical = 4.dp)
        )
    }
    HorizontalDivider(color = CoachColors.Border)
}

@Composable
private fun PreviewTransportBar(
    moves: List<Pair<Int, String>>,
    currentIdx: Int,
    onStep: (Int) -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CoachColors.Surface)
    ) {
        HorizontalDivider(color = CoachColors.Border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Preview:", fontSize = 12.sp, color = CoachColors.TextMuted, maxLines = 1)
            moves.forEach { (idx, label) ->
                val active = idx == currentIdx
                Text(
                    label,
                    style = TabularMono.copy(fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal),
                    color = if (active) CoachColors.AccentBlue else CoachColors.TextPrimary,
                    maxLines = 1,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (active) CoachColors.SurfaceHigh else Color.Transparent)
                        .clickable { onStep(idx - currentIdx) }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactActionButton("Back", onClick = { onStep(-1) })
            CompactActionButton("Next", onClick = { onStep(+1) })
            Spacer(Modifier.weight(1f))
            CompactActionButton("Return to game", primary = true, onClick = onDone)
        }
        HorizontalDivider(color = CoachColors.Border)
    }
}

@Composable
private fun CoachPanelBody(
    snap: com.chesscoach.app.nativebridge.SessionSnapshot,
    hint: com.chesscoach.app.nativebridge.HintDto?,
    posAnalysis: com.chesscoach.app.nativebridge.PosAnalysisDto?,
    threatsHtml: String?,
    engineError: String?,
    vm: ChessCoachViewModel,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CoachDimens.SpaceMd, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Unified single-line action bar
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CompactActionButton("Review game", primary = true, onClick = vm::runFullReview)
            CompactActionButton("Hint", onClick = vm::requestHint)
            CompactActionButton("Analyze", onClick = vm::analyzePosition)
            CompactActionButton("Threats", onClick = vm::showThreats)
            CompactActionButton("Ask move", onClick = {
                val mv = snap.moves.getOrNull(snap.cursor - 1)
                val q = if (mv != null) "Why was ${mv.san} good or bad?" else "What should I play here?"
                vm.askAboutMove(q)
            })
        }

        engineError?.let { err ->
            Text(
                err,
                fontSize = 12.sp,
                color = CoachColors.Warning,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.WarningSoft, RoundedCornerShape(CoachDimens.RadiusMd))
                    .padding(10.dp)
            )
        }

        HorizontalDivider(color = CoachColors.Border)

        when {
            hint != null -> {
                Text(
                    if (hint.level == 1) "Hint" else "Best move: ${hint.san} · ${hint.evalText}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = CoachColors.Accent
                )
                if (hint.reason.isNotEmpty()) Text(hint.reason, fontSize = 14.sp, color = CoachColors.TextPrimary, lineHeight = 20.sp)
                if (hint.line.isNotEmpty()) Text("Line: ${hint.line}", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextSecondary)
            }
            posAnalysis != null -> {
                Text("Position analysis · ${posAnalysis.evalText}", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = CoachColors.TextPrimary)
                Text("${posAnalysis.words.replaceFirstChar { it.uppercase() }}. ${if (posAnalysis.sideToMove == 0) "White" else "Black"} to move.", fontSize = 13.sp, color = CoachColors.TextSecondary)
                if (posAnalysis.pressureWhite.isNotEmpty()) Text("White under pressure: ${posAnalysis.pressureWhite.joinToString(", ")}", fontSize = 12.sp, color = CoachColors.Warning)
                if (posAnalysis.pressureBlack.isNotEmpty()) Text("Black under pressure: ${posAnalysis.pressureBlack.joinToString(", ")}", fontSize = 12.sp, color = CoachColors.Warning)
                HorizontalDivider(color = CoachColors.Border)
                posAnalysis.lines.forEach { ln ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(ln.san, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent, fontSize = 14.sp)
                            Text(ln.evalText, style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted)
                        }
                        Text(ln.pvText, style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextSecondary)
                        if (ln.idea.isNotEmpty()) Text(ln.idea, fontSize = 12.sp, fontStyle = FontStyle.Italic, color = CoachColors.TextSecondary)
                    }
                }
            }
            threatsHtml != null -> {
                Text(simpleHtmlToAnnotated(threatsHtml), fontSize = 14.sp, color = CoachColors.TextPrimary, lineHeight = 20.sp)
                Text("Red arrows mark the opponent's immediate threats.", fontSize = 12.sp, color = CoachColors.TextMuted)
            }
            snap.review != null -> ReviewReadingView(snap.review!!, vm)
            else -> {
                if (snap.prevUserReview != null) {
                    Text("Last move feedback", fontSize = 12.sp, color = CoachColors.TextMuted)
                    ReviewReadingView(snap.prevUserReview!!, vm)
                    HorizontalDivider(color = CoachColors.Border)
                }
                if (snap.oppWarnings.isNotEmpty() || snap.oppOpportunity.isNotEmpty()) {
                    snap.oppWarnings.forEach { Text("Watch out: $it", fontSize = 13.sp, color = CoachColors.Warning) }
                    if (snap.oppOpportunity.isNotEmpty()) Text(snap.oppOpportunity, fontSize = 13.sp, color = CoachColors.Accent)
                } else if (snap.totalPlies == 0) {
                    Text(
                        if (snap.mode == "play") "Your move — tap or drag any piece." else "Analysis board ready",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = CoachColors.TextPrimary
                    )
                    Text(
                        "Use the + button at top right to open multiple games side by side, or switch to Ask anytime to question the current position.",
                        fontSize = 13.sp,
                        color = CoachColors.TextSecondary,
                        lineHeight = 19.sp
                    )
                } else {
                    Text(
                        "Move not analysed yet. Tap Review game to generate plain-English coaching for every move.",
                        fontSize = 13.sp,
                        color = CoachColors.TextSecondary,
                        lineHeight = 19.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Calm, unboxed single-elevation reading view for move reviews (no nested card soup). */
@Composable
private fun ReviewReadingView(r: ReviewDto, vm: ChessCoachViewModel) {
    val col = parseHexColor(r.color, CoachColors.TextPrimary)
    val bad = r.cls == "Inaccuracy" || r.cls == "Mistake" || r.cls == "Blunder"
    var showDetails by remember(r.ply) { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("${r.label}${r.symbol}", fontWeight = FontWeight.SemiBold, fontSize = 18.sp, color = CoachColors.TextPrimary)
        Text("· ${r.cls}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = col)
        if (r.confirmed) Text("· verified", fontSize = 11.sp, color = CoachColors.TextMuted)
    }

    if (r.summary.isNotEmpty()) {
        Text(r.summary, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextPrimary, lineHeight = 20.sp)
    }

    if (r.special.isNotEmpty()) {
        Text(
            r.special + (if (r.book && r.openingIdea.isNotEmpty()) " ${r.openingIdea}" else ""),
            fontSize = 13.sp,
            color = CoachColors.TextSecondary,
            lineHeight = 19.sp
        )
    }

    ReviewBulletGroup("What happened", r.what, CoachColors.Warning)
    ReviewBulletGroup(if (bad) "Why it matters" else "Why it works", r.why, if (bad) CoachColors.Mistake else CoachColors.Accent)
    if (!bad) ReviewBulletGroup("Threatens", r.idea, CoachColors.AccentBlue)
    ReviewBulletGroup(if (bad) "Better approach" else "Note", r.fix, CoachColors.Accent)

    if (r.threatsAfter.isNotEmpty()) {
        Text("Next threat: opponent ${r.threatsAfter.first()}.", fontSize = 13.sp, color = CoachColors.Warning)
    }

    // Inline contextual actions
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (r.hasBestPv && (!r.isBest || r.cls == "Brilliant" || r.cls == "Great")) {
            CompactActionButton("Better line", onClick = { vm.startPreview("best", r.ply) })
        }
        if (bad && r.hasAfterPv) {
            CompactActionButton("See punishment", onClick = { vm.startPreview("played", r.ply) })
        }
        if (bad) {
            CompactActionButton("Arrows", onClick = vm::toggleBestArrow)
        }
        CompactActionButton("Ask why", onClick = { vm.askAboutMove("Why was ${r.san} ${r.cls.lowercase()}?") })
    }

    // Collapsible deeper details so reading stays focused on phones
    val hasExtra = r.evalBeforePlain.isNotEmpty() || r.lesson.isNotEmpty() || r.think.isNotEmpty() || r.alts.isNotEmpty() || r.terms.isNotEmpty()
    if (hasExtra) {
        HorizontalDivider(color = CoachColors.Border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDetails = !showDetails }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (showDetails) "Hide details & alternatives" else "Details, alternatives & terms",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.TextSecondary
            )
            Icon(
                if (showDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = CoachColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        AnimatedVisibility(visible = showDetails) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                if (r.evalBeforePlain.isNotEmpty() || r.evalAfterPlain.isNotEmpty()) {
                    Text(
                        "Before: ${r.evalBeforePlain}\nAfter: ${r.evalAfterPlain}" +
                            (if (r.drop >= 1.0) " (${round(r.drop).toInt()}% drop)" else ""),
                        fontSize = 12.sp,
                        color = CoachColors.TextSecondary,
                        lineHeight = 18.sp
                    )
                }
                if (r.lesson.isNotEmpty() && (bad || r.cls == "Brilliant" || r.cls == "Great")) {
                    Text("Lesson: ${r.lesson}", fontSize = 13.sp, color = CoachColors.Accent, lineHeight = 19.sp)
                }
                if (r.think.isNotEmpty() && bad) {
                    Text("Ask yourself next time: ${r.think}", fontSize = 13.sp, color = CoachColors.AccentBlue, lineHeight = 19.sp)
                }
                if (r.alts.isNotEmpty()) {
                    Text("Alternatives (tap to preview)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextSecondary)
                    r.alts.forEach { al ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                                .clickable { vm.startPreview("alt", r.ply, al.index) }
                                .padding(vertical = 4.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(al.san, fontWeight = FontWeight.SemiBold, color = CoachColors.AccentBlue, fontSize = 13.sp, maxLines = 1)
                            Text(al.eval, style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextMuted, maxLines = 1)
                            if (al.idea.isNotEmpty()) {
                                Text(al.idea, fontSize = 12.sp, color = CoachColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                if (r.terms.isNotEmpty()) {
                    Text("Terms", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextSecondary)
                    r.terms.forEach { t ->
                        Text("${t.title} — ${t.text}", fontSize = 12.sp, color = CoachColors.TextMuted, lineHeight = 17.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewBulletGroup(title: String, items: List<String>, color: Color) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = color)
        items.forEach { line ->
            Text("• $line", fontSize = 13.sp, color = CoachColors.TextPrimary, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun MovesPanelBody(
    moves: List<MoveItemDto>,
    evalGraph: List<Double?>,
    cursor: Int,
    openingName: String,
    onPickPly: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CoachDimens.SpaceMd, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (openingName.isNotBlank()) {
            Text(openingName, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (evalGraph.size >= 2) {
            EvalGraph(evalGraph = evalGraph, moves = moves, cursor = cursor, onPickPly = onPickPly)
        }
        if (moves.any { it.reviewed }) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Brilliant", "Great", "Best", "Excellent", "Good", "Book", "Inaccuracy", "Mistake", "Blunder").forEach { cls ->
                    Text(
                        cls,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = moveClassColor(cls),
                        maxLines = 1
                    )
                }
            }
        }
        if (moves.isEmpty()) {
            Text("No moves played yet. Make a move or paste a PGN.", fontSize = 13.sp, color = CoachColors.TextMuted, modifier = Modifier.padding(top = 8.dp))
        } else {
            // Classic 2-column chess scoresheet
            val rows = moves.groupBy { it.fullmove }.toSortedMap()
            rows.forEach { (num, pair) ->
                val whiteMove = pair.firstOrNull { it.stm == 0 }
                val blackMove = pair.firstOrNull { it.stm == 1 }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "$num.",
                        style = TabularMono.copy(fontSize = 12.sp),
                        color = CoachColors.TextMuted,
                        modifier = Modifier.width(34.dp)
                    )
                    MoveCell(whiteMove, active = whiteMove != null && (whiteMove.ply + 1) == cursor, onClick = { whiteMove?.let { onPickPly(it.ply + 1) } }, modifier = Modifier.weight(1f))
                    MoveCell(blackMove, active = blackMove != null && (blackMove.ply + 1) == cursor, onClick = { blackMove?.let { onPickPly(it.ply + 1) } }, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MoveCell(move: MoveItemDto?, active: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    if (move == null) {
        Spacer(modifier)
        return
    }
    val clsCol = if (move.reviewed) moveClassColor(move.cls, move.color) else CoachColors.TextPrimary
    val bg = when {
        active -> CoachColors.Accent
        move.reviewed -> clsCol.copy(alpha = 0.14f)
        else -> CoachColors.Surface
    }
    val fg = if (active) CoachColors.OnAccent else clsCol
    val borderCol = when {
        active -> CoachColors.Accent
        move.reviewed -> clsCol.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
            .background(bg)
            .border(0.75.dp, borderCol, RoundedCornerShape(CoachDimens.RadiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            move.san + move.symbol,
            style = TabularMono.copy(fontSize = 13.sp, fontWeight = if (active || move.reviewed) FontWeight.SemiBold else FontWeight.Normal),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AskPanelBody(
    history: List<com.chesscoach.app.nativebridge.AskChatItem>,
    loading: Boolean,
    onAsk: (String) -> Unit,
    onAction: (String, String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val quickPrompts = listOf(
        "Best move here?",
        "Opponent threats?",
        "Why was last move bad?",
        "What's the plan?",
        "What is a fork?",
        "My weaknesses?",
    )

    LaunchedEffect(history.size, loading) {
        if (history.isNotEmpty()) {
            listState.animateScrollToItem(history.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = CoachDimens.SpaceMd, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickPrompts.forEach { prompt ->
                CompactActionButton(prompt, onClick = { onAsk(prompt) })
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (history.isEmpty()) {
                item {
                    Text(
                        "Ask directly about the board above — candidate moves (\"Is Nf3 good?\"), threats, openings, or your recurring mistakes.",
                        fontSize = 13.sp,
                        color = CoachColors.TextSecondary,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
            items(history) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                        .background(if (item.isUser) CoachColors.SurfaceElevated else CoachColors.Surface)
                        .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusMd))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        if (item.isUser) "You" else "Coach",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isUser) CoachColors.AccentBlue else CoachColors.Accent
                    )
                    if (item.isUser) {
                        Text(item.text, fontSize = 14.sp, color = CoachColors.TextPrimary, lineHeight = 20.sp)
                    } else {
                        Text(simpleHtmlToAnnotated(item.text), fontSize = 14.sp, color = CoachColors.TextPrimary, lineHeight = 20.sp)
                        if (item.action.isNotEmpty()) {
                            val label = when (item.action) {
                                "lesson" -> "Open matching lesson"
                                "puzzles" -> "Practice matching puzzles"
                                "quiz" -> "Start quiz"
                                else -> "Open"
                            }
                            Text(
                                label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoachColors.AccentBlue,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .clickable { onAction(item.action, item.arg) }
                                    .padding(vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            if (loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = CoachColors.Accent, strokeWidth = 2.dp)
                        Text("Thinking…", fontSize = 13.sp, color = CoachColors.TextSecondary)
                    }
                }
            }
        }

        HorizontalDivider(color = CoachColors.Border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoachColors.Surface)
                .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask about this position…", fontSize = 13.sp, color = CoachColors.TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(CoachDimens.RadiusMd),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CoachColors.Accent,
                    unfocusedBorderColor = CoachColors.Border,
                    focusedTextColor = CoachColors.TextPrimary,
                    unfocusedTextColor = CoachColors.TextPrimary,
                    focusedContainerColor = CoachColors.Background,
                    unfocusedContainerColor = CoachColors.Background,
                ),
                modifier = Modifier.weight(1f)
            )
            val canSend = input.isNotBlank() && !loading
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                    .background(if (canSend) CoachColors.Accent else CoachColors.SurfaceElevated)
                    .clickable(enabled = canSend) {
                        val q = input
                        input = ""
                        onAsk(q)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send question",
                    tint = if (canSend) CoachColors.OnAccent else CoachColors.TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SummaryPanelBody(s: GameSummaryDto?, vm: ChessCoachViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (s == null || !s.hasAnyReview) {
            Text("No analysed moves yet.", fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = CoachColors.TextPrimary)
            Text("Tap Review game to generate accuracy, turning points, and personalized study links.", fontSize = 13.sp, color = CoachColors.TextSecondary)
            CompactActionButton("Review game", primary = true, onClick = vm::runFullReview)
            return@Column
        }
        Text(s.resultText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = CoachColors.TextPrimary)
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
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${if (side.color == 0) "White" else "Black"} · ${side.playerName}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = CoachColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    String.format("%.1f%% · %d cpl", side.accuracy, side.avgCpLoss),
                    style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                    color = CoachColors.Accent,
                    maxLines = 1
                )
            }
            val c = side.counts
            if (c.size >= 9) {
                Text(
                    "${c[0]}!!  ${c[1]}!  ${c[2] + c[3]} best  ${c[5]} book  ${c[6]} inacc  ${c[7]} mist  ${c[8]} blund",
                    style = TabularMono.copy(fontSize = 11.sp),
                    color = CoachColors.TextSecondary
                )
            }
            if (side.critical.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    side.critical.forEach { cm ->
                        Text(
                            cm.label,
                            style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = parseHexColor(cm.color),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                                .background(CoachColors.SurfaceElevated)
                                .clickable { vm.goTo(cm.ply + 1); vm.selectPlayPanelTab(PlayPanelTab.COACH) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            side.advice.forEach { (txt, cnt) ->
                Text("• $txt (${cnt}x)", fontSize = 12.sp, color = CoachColors.TextSecondary)
            }
        }
        HorizontalDivider(color = CoachColors.Border)
        CompactActionButton("Retry mistakes as puzzles", primary = true, onClick = vm::retryMistakes)
        s.recommendations.forEach { rec ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.handleActionLink(rec.action, rec.arg) }
                    .padding(vertical = 4.dp)
            ) {
                Text(rec.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.AccentBlue)
                Text(rec.detail, fontSize = 12.sp, color = CoachColors.TextSecondary)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun NewGameTabDialog(
    canAddMore: Boolean,
    onDismiss: () -> Unit,
    onPlayWhite: () -> Unit,
    onPlayBlack: () -> Unit,
    onAnalysis: () -> Unit,
    onOpenPgnNewTab: () -> Unit,
    onOpenFenNewTab: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoachColors.SurfaceElevated,
        shape = RoundedCornerShape(CoachDimens.RadiusLg),
        title = { Text("Open new game tab", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!canAddMore) {
                    Text("You already have 6 game tabs open. Close one first.", fontSize = 13.sp, color = CoachColors.Warning)
                } else {
                    StackedChoiceRow("Play White vs Stockfish", "Start a new game as White", highlighted = true, onClick = onPlayWhite)
                    StackedChoiceRow("Play Black vs Stockfish", "Stockfish plays the first move", onClick = onPlayBlack)
                    StackedChoiceRow("Blank analysis board", "Explore lines freely", onClick = onAnalysis)
                    StackedChoiceRow("Open PGN in new tab", "Import and review alongside current games", onClick = onOpenPgnNewTab)
                    StackedChoiceRow("Load FEN in new tab", "Analyze a custom position", onClick = onOpenFenNewTab)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = CoachColors.TextSecondary) }
        }
    )
}
