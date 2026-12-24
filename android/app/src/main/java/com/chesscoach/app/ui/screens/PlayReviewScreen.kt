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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.PlayPanelTab
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.PromotionPickerDialog
import com.chesscoach.app.ui.components.SegmentedControl
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.components.VerticalEvalBar
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.moveClassColor
import java.text.DateFormat
import java.util.Date
import kotlin.math.min

private fun statusLabel(
    snap: SessionSnapshot,
    engineThinking: Boolean,
    opponentError: String?,
): String {
    if (opponentError != null) return opponentError
    if (snap.gameOver) {
        return when (snap.gameStatus) {
            "resigned" -> "You resigned · ${snap.result}"
            "checkmate" -> "Checkmate · ${snap.result}"
            "stalemate" -> "Stalemate · 1/2-1/2"
            "repetition" -> "Draw by repetition · 1/2-1/2"
            "fifty_move" -> "Draw (50 moves) · 1/2-1/2"
            "insufficient" -> "Draw (insufficient material) · 1/2-1/2"
            else -> if (snap.result.isNotBlank() && snap.result != "*") "Game over · ${snap.result}" else "Game over"
        }
    }
    if (engineThinking) return "Stockfish thinking…"
    val turn = if (snap.stm == 0) "White to move" else "Black to move"
    return when {
        snap.mode == "play" && snap.cursor != snap.totalPlies -> "Viewing move ${snap.cursor}/${snap.totalPlies}"
        snap.inCheck -> "$turn · Check"
        snap.mode == "play" && snap.stm == snap.human -> "Your turn · $turn"
        snap.mode == "play" -> "Stockfish's turn"
        else -> turn
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayReviewScreen(
    vm: ChessCoachViewModel,
    onOpenPgn: () -> Unit,
    onPastePgn: () -> Unit,
    onOpenFen: () -> Unit,
    onSavePgn: (annotated: Boolean) -> Unit,
    onSharePgn: () -> Unit,
) {
    val snap by vm.snapshot.collectAsState()
    val selectedSq by vm.selectedSq.collectAsState()
    val legalFromSelected by vm.legalFromSelected.collectAsState()
    val pendingPromo by vm.pendingPromo.collectAsState()
    val pendingConfirm by vm.pendingConfirmMove.collectAsState()
    val pendingSafety by vm.pendingSafetyWarning.collectAsState()
    val engineError by vm.engineError.collectAsState()
    val opponentError by vm.opponentError.collectAsState()
    val engineThinking by vm.engineThinking.collectAsState()
    val reviewProgress by vm.reviewProgress.collectAsState()
    val hint by vm.hint.collectAsState()
    val posAnalysis by vm.posAnalysis.collectAsState()
    val threatsHtml by vm.threatsHtml.collectAsState()
    val summary by vm.summary.collectAsState()
    val askHistory by vm.askHistory.collectAsState()
    val askLoading by vm.askLoading.collectAsState()
    val panelTab by vm.playPanelTab.collectAsState()
    val activeFocus by vm.activeFocus.collectAsState()
    val focusOutcome by vm.focusOutcome.collectAsState()
    val drills by vm.drills.collectAsState()
    val savedGames by vm.savedGames.collectAsState()
    val showNewSheet by vm.showNewGameSheet.collectAsState()
    val showGamesSheet by vm.showGamesSheet.collectAsState()
    val safetyNetEnabled by vm.safetyNetEnabled.collectAsState()

    var showMenu by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedGameRecord?>(null) }

    val unfinishedPlay = snap.mode == "play" && !snap.gameOver
    val currentMoveReviewed = snap.cursor > 0 && snap.moves.getOrNull(snap.cursor - 1)?.reviewed == true
    val gameMistakeCount = remember(drills, snap.gameId) {
        drills.mistakes.count { it.gameId == snap.gameId }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.ScreenBackground)
    ) {
        // Play top bar: clickable game title (Games list), New, Menu, Settings gear
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(CoachColors.Surface)
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CoachDimens.TopBarHeight)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .clickable { vm.openGamesSheet(true) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Text(
                        snap.gameTitle.ifBlank { "Analysis" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildList {
                        if (snap.isVariation) add("Variation")
                        if (snap.openingName.isNotBlank()) add(snap.openingName)
                        if (isEmpty()) add("${savedGames.size} saved")
                    }.joinToString(" · ")
                    Text(
                        subtitle,
                        fontSize = 11.sp,
                        color = CoachColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { vm.openNewGameSheet(true) }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "New game", tint = CoachColors.Accent, modifier = Modifier.size(22.dp))
                }
                Box {
                    IconButton(onClick = { showMenu = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = CoachColors.TextSecondary, modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = CoachColors.SurfaceElevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Save PGN", color = CoachColors.TextPrimary) },
                            onClick = { showMenu = false; onSavePgn(false) }
                        )
                        DropdownMenuItem(
                            text = { Text("Export annotated PGN", color = CoachColors.TextPrimary) },
                            onClick = { showMenu = false; onSavePgn(true) }
                        )
                        DropdownMenuItem(
                            text = { Text("Share PGN", color = CoachColors.TextPrimary) },
                            onClick = { showMenu = false; onSharePgn() }
                        )
                        if (unfinishedPlay) {
                            HorizontalDivider(color = CoachColors.Border)
                            DropdownMenuItem(
                                text = { Text("Resign", color = CoachColors.Danger) },
                                onClick = { showMenu = false; showResignConfirm = true }
                            )
                        }
                        HorizontalDivider(color = CoachColors.Border)
                        DropdownMenuItem(
                            text = { Text("Delete game", color = CoachColors.Danger) },
                            onClick = {
                                showMenu = false
                                savedGames.firstOrNull { it.id == snap.gameId }?.let { deleteTarget = it }
                            }
                        )
                    }
                }
                IconButton(onClick = { vm.openSettingsSheet(true) }, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings", tint = CoachColors.TextSecondary, modifier = Modifier.size(20.dp))
                }
            }
            HorizontalDivider(color = CoachColors.Border)
        }

        // Review progress bar
        reviewProgress?.let { (cur, total) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.SurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Reviewing game…", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextPrimary)
                    Text("$cur / $total", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.Accent)
                }
                LinearProgressIndicator(
                    progress = { if (total > 0) cur.toFloat() / total.toFloat() else 0f },
                    color = CoachColors.Accent,
                    trackColor = CoachColors.SurfaceHigh,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                )
            }
        }

        if (engineError != null) {
            Surface(
                color = CoachColors.DangerSoft,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(CoachDimens.RadiusSm)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        engineError ?: "",
                        fontSize = 11.sp,
                        color = CoachColors.Danger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    CompactActionButton("Retry", onClick = vm::startEngines)
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val boardSide = min(maxWidth.value - 48f, maxHeight.value * 0.49f).coerceAtLeast(180f).dp

            Column(modifier = Modifier.fillMaxSize()) {
                // Status line + Focus chip (Task 15) + Assisted badge (Task 19) + Retry (Task 5)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        statusLabel(snap, engineThinking, opponentError),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (opponentError != null) CoachColors.Danger else CoachColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (opponentError != null) {
                        CompactActionButton("Retry", primary = true, onClick = vm::retryOpponentMove)
                    } else if (snap.assisted) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CoachColors.WarningSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("Assisted", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Warning)
                        }
                    } else if (snap.mode == "play" && !snap.gameOver && activeFocus != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(CoachColors.AccentSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                activeFocus?.shortPrompt ?: "",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CoachColors.Accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Board + Vertical Eval bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VerticalEvalBar(
                        winPctWhite = snap.evalWinPct,
                        evalText = snap.evalText,
                        flipped = snap.flipped,
                        modifier = Modifier.height(boardSide)
                    )
                    Spacer(Modifier.width(6.dp))
                    ChessBoardCanvas(
                        board = snap.board,
                        flipped = snap.flipped,
                        interactive = !snap.previewing,
                        lastFrom = snap.lastFrom,
                        lastTo = snap.lastTo,
                        selectedSq = selectedSq,
                        legalTargets = legalFromSelected.map { it.to }.toSet(),
                        hintSq = snap.hintSq,
                        inCheckSq = snap.inCheckSq,
                        arrows = if (snap.showArrows) snap.arrows else emptyList(),
                        badgeSq = snap.badgeSq,
                        badgeText = snap.badgeText,
                        badgeColor = snap.badgeColor,
                        pendingMove = pendingConfirm?.let { it.from to it.to },
                        pendingPromoChar = pendingConfirm?.promoChar,
                        canStartDrag = vm::canStartDragOnBoard,
                        isMoveAllowed = vm::isMoveLegalOnBoard,
                        onSquareTap = vm::onSquareTap,
                        onDragMove = vm::onDragMove,
                        modifier = Modifier
                            .width(boardSide)
                            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                    )
                }

                // Task 20: Confirm move bar (Play mode)
                pendingConfirm?.let {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoachColors.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Confirm move?", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextPrimary, modifier = Modifier.weight(1f))
                        CompactActionButton("Cancel", onClick = vm::cancelPendingMove)
                        CompactActionButton("Confirm", primary = true, onClick = vm::confirmPendingMove)
                    }
                }

                // Task 19: Safety net warning bar (never names the piece!)
                pendingSafety?.let {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoachColors.WarningSoft)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Check what they can take",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CoachColors.Warning,
                            modifier = Modifier.weight(1f)
                        )
                        CompactActionButton("Take back", primary = true, onClick = vm::takeBackSafetyMove)
                        CompactActionButton("Play it", onClick = vm::playThroughSafetyWarning)
                    }
                }

                // Line preview bar
                if (snap.previewing) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoachColors.SurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "Line ${snap.previewIdx}/${snap.previewMoves.size}",
                            style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = CoachColors.Accent,
                            modifier = Modifier.weight(1f)
                        )
                        CompactActionButton("Back", onClick = { vm.stepPreview(-1) })
                        CompactActionButton("Next", onClick = { vm.stepPreview(1) })
                        CompactActionButton("Done", primary = true, onClick = vm::endPreview)
                    }
                }

                // Compact nav controls: First, Back, Forward, Last, Undo, Flip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavIconBtn(Icons.Default.FirstPage, "Start", enabled = snap.cursor > 0) { vm.goTo(0) }
                    NavIconBtn(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back", enabled = snap.cursor > 0) { vm.stepBack() }
                    NavIconBtn(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Forward", enabled = snap.cursor < snap.totalPlies) { vm.stepFwd() }
                    NavIconBtn(Icons.Default.LastPage, "End", enabled = snap.cursor < snap.totalPlies) { vm.goTo(snap.totalPlies) }
                    NavIconBtn(Icons.AutoMirrored.Filled.Undo, "Undo", enabled = snap.totalPlies > 0 && !engineThinking) { vm.undo() }
                    NavIconBtn(Icons.Default.Cached, "Flip", enabled = true) { vm.flipBoard() }
                }

                // Task 7: 3 Panel tabs — Coach, Moves, Ask (no Summary tab)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoachColors.Surface)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    SegmentedControl(
                        items = listOf(
                            PlayPanelTab.COACH to "Coach",
                            PlayPanelTab.MOVES to "Moves",
                            PlayPanelTab.ASK to "Ask",
                        ),
                        selected = panelTab,
                        onSelect = vm::selectPlayPanelTab
                    )
                }
                HorizontalDivider(color = CoachColors.Border)

                // Scrollable panel content
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (panelTab) {
                        PlayPanelTab.COACH -> CoachPanelContent(
                            snap = snap,
                            review = snap.review,
                            summary = summary,
                            hint = hint,
                            posAnalysis = posAnalysis,
                            threatsHtml = threatsHtml,
                            focusOutcomeText = focusOutcome?.let { fo ->
                                if (fo.brokenMoves.isEmpty()) "Focus (${fo.focus.title}): Kept"
                                else "Focus (${fo.focus.title}): Broken ${fo.brokenMoves.size} time${if (fo.brokenMoves.size == 1) "" else "s"}"
                            },
                            focusBrokenMoves = focusOutcome?.brokenMoves ?: emptyList(),
                            gameMistakeCount = gameMistakeCount,
                            onGoToPly = { vm.goTo(it) },
                            onShowSummary = vm::showSummaryInCoach,
                            onStartGuidedReview = vm::startGuidedReview,
                            onPractiseMistakes = vm::practiseGameMistakes,
                            onAskWhy = { rv -> vm.askAboutMove("Why was ${rv.san} a ${rv.cls}?") },
                            onPreviewBest = { ply -> vm.startPreview("best", ply) },
                            onPreviewPlayed = { ply -> vm.startPreview("played", ply) },
                            onToggleArrows = vm::toggleBestArrow,
                            onHandleAction = vm::handleActionLink,
                        )
                        PlayPanelTab.MOVES -> MovesPanelContent(snap = snap, onGoToPly = { vm.goTo(it) })
                        PlayPanelTab.ASK -> AskPanelContent(
                            history = askHistory,
                            loading = askLoading,
                            onSend = vm::askCoach,
                            onHandleAction = vm::handleActionLink,
                        )
                    }
                }

                // Task 7 & 17: Fixed action bar above bottom nav
                HorizontalDivider(color = CoachColors.Border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CoachColors.Surface)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (unfinishedPlay) {
                        CompactActionButton("Hint", primary = true, onClick = vm::requestHint)
                        CompactActionButton("Threats", onClick = vm::showThreats)
                    } else if (snap.mode == "free") {
                        if (!snap.allReviewed && snap.totalPlies > 0) {
                            CompactActionButton("Review game", primary = true, onClick = vm::runFullReview)
                        }
                        CompactActionButton("Hint", primary = snap.allReviewed, onClick = vm::requestHint)
                        CompactActionButton("Best moves", onClick = vm::analyzePosition)
                        CompactActionButton("Threats", onClick = vm::showThreats)
                    } else {
                        // Finished Play game
                        if (!snap.allReviewed && snap.totalPlies > 0) {
                            CompactActionButton("Review game", primary = true, onClick = vm::runFullReview)
                        }
                        CompactActionButton("Best moves", onClick = vm::analyzePosition)
                        CompactActionButton("Threats", onClick = vm::showThreats)
                    }
                    if (currentMoveReviewed) {
                        CompactActionButton("Play from here", onClick = vm::playFromHere)
                    }
                }
            }
        }
    }

    pendingPromo?.let {
        PromotionPickerDialog(
            isWhite = snap.stm == 0,
            onSelect = vm::submitPromotion,
            onDismiss = vm::cancelPromotion
        )
    }

    // New sheet (Task 19: includes Safety net switch, default off)
    if (showNewSheet) {
        ModalBottomSheet(
            onDismissRequest = { vm.openNewGameSheet(false) },
            containerColor = CoachColors.Surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CoachDimens.SpaceLg, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("New game", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                        .background(CoachColors.SurfaceElevated)
                        .clickable { vm.setSafetyNetEnabled(!safetyNetEnabled) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Safety net (Play mode)", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextPrimary)
                        Text("Warn before major blunders (marks game Assisted)", fontSize = 11.sp, color = CoachColors.TextMuted)
                    }
                    Switch(
                        checked = safetyNetEnabled,
                        onCheckedChange = vm::setSafetyNetEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = CoachColors.OnAccent,
                            checkedTrackColor = CoachColors.Accent,
                            uncheckedThumbColor = CoachColors.TextMuted,
                            uncheckedTrackColor = CoachColors.SurfaceHigh
                        )
                    )
                }
                StackedChoiceRow("Play as White", "Play Stockfish as White", highlighted = true) { vm.newGame(true, 0, safetyNetEnabled) }
                StackedChoiceRow("Play as Black", "Play Stockfish as Black") { vm.newGame(true, 1, safetyNetEnabled) }
                StackedChoiceRow("Analysis board", "Explore any position freely") { vm.newGame(false, 0, false) }
                StackedChoiceRow("Paste PGN", "Import a game from clipboard") { vm.openNewGameSheet(false); onPastePgn() }
                StackedChoiceRow("Open PGN file", "Load a .pgn file from device") { vm.openNewGameSheet(false); onOpenPgn() }
                StackedChoiceRow("Set position (FEN)", "Load any position from FEN") { vm.openNewGameSheet(false); onOpenFen() }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Games list sheet (Task 2: newest first, title, date, result, delete w/ confirm)
    if (showGamesSheet) {
        val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
        ModalBottomSheet(
            onDismissRequest = { vm.openGamesSheet(false) },
            containerColor = CoachColors.Surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CoachDimens.SpaceLg, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Saved games", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                if (savedGames.isEmpty()) {
                    Text("No saved games yet.", fontSize = 13.sp, color = CoachColors.TextMuted)
                } else {
                    savedGames.forEach { rec ->
                        val active = rec.id == snap.gameId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                                .background(if (active) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                                .border(
                                    width = if (active) 1.dp else 0.5.dp,
                                    color = if (active) CoachColors.Accent else CoachColors.Border,
                                    shape = RoundedCornerShape(CoachDimens.RadiusMd)
                                )
                                .clickable { vm.openSavedGame(rec.id) }
                                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    rec.title,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) CoachColors.Accent else CoachColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val meta = buildList {
                                    add(fmt.format(Date(rec.updatedAtMs)))
                                    if (rec.result.isNotBlank() && rec.result != "*") add(rec.result)
                                    if (rec.assisted) add("Assisted")
                                }.joinToString(" · ")
                                Text(meta, fontSize = 11.sp, color = CoachColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { deleteTarget = rec }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete game", tint = CoachColors.TextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }

    // Resign confirmation dialog (Task 9)
    if (showResignConfirm) {
        AlertDialog(
            onDismissRequest = { showResignConfirm = false },
            containerColor = CoachColors.SurfaceElevated,
            shape = RoundedCornerShape(CoachDimens.RadiusLg),
            title = { Text("Resign game?", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = { Text("This ends the game as a loss and reviews your moves.", fontSize = 13.sp, color = CoachColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = { showResignConfirm = false; vm.resign() }) {
                    Text("Resign", color = CoachColors.Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResignConfirm = false }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
        )
    }

    // Delete game confirmation dialog (Task 2)
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = CoachColors.SurfaceElevated,
            shape = RoundedCornerShape(CoachDimens.RadiusLg),
            title = { Text("Delete game?", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = { Text("Remove \"${target.title}\" from saved games?", fontSize = 13.sp, color = CoachColors.TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    val id = target.id
                    deleteTarget = null
                    vm.deleteSavedGame(id)
                }) {
                    Text("Delete", color = CoachColors.Danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
        )
    }
}

@Composable
private fun NavIconBtn(icon: ImageVector, contentDesc: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(40.dp)) {
        Icon(
            icon,
            contentDescription = contentDesc,
            tint = if (enabled) CoachColors.TextPrimary else CoachColors.TextMuted.copy(alpha = 0.4f),
            modifier = Modifier.size(21.dp)
        )
    }
}

@Composable
private fun CoachPanelContent(
    snap: SessionSnapshot,
    review: ReviewDto?,
    summary: GameSummaryDto?,
    hint: com.chesscoach.app.nativebridge.HintDto?,
    posAnalysis: com.chesscoach.app.nativebridge.PosAnalysisDto?,
    threatsHtml: String?,
    focusOutcomeText: String?,
    focusBrokenMoves: List<MoveItemDto>,
    gameMistakeCount: Int,
    onGoToPly: (Int) -> Unit,
    onShowSummary: () -> Unit,
    onStartGuidedReview: () -> Unit,
    onPractiseMistakes: () -> Unit,
    onAskWhy: (ReviewDto) -> Unit,
    onPreviewBest: (Int) -> Unit,
    onPreviewPlayed: (Int) -> Unit,
    onToggleArrows: () -> Unit,
    onHandleAction: (String, String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hint != null) {
            Text("Hint: ${hint.san.ifBlank { "Suggested idea" }}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            if (hint.reason.isNotBlank()) Text(hint.reason, fontSize = 13.sp, color = CoachColors.TextPrimary, lineHeight = 19.sp)
            if (hint.line.isNotBlank()) Text("Line: ${hint.line}", style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextSecondary)
        } else if (posAnalysis != null) {
            Text("Best moves (${posAnalysis.evalText})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            if (posAnalysis.words.isNotBlank()) Text(posAnalysis.words, fontSize = 13.sp, color = CoachColors.TextSecondary, lineHeight = 19.sp)
            posAnalysis.lines.forEachIndexed { idx, ln ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .background(CoachColors.SurfaceElevated)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${idx + 1}. ${ln.san}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
                        Text(ln.evalText, style = TabularMono.copy(fontSize = 12.sp), color = CoachColors.TextSecondary)
                    }
                    if (ln.idea.isNotBlank()) Text(ln.idea, fontSize = 12.sp, color = CoachColors.TextPrimary)
                    if (ln.pvText.isNotBlank()) Text(ln.pvText, style = TabularMono.copy(fontSize = 11.sp), color = CoachColors.TextMuted)
                }
            }
        } else if (threatsHtml != null) {
            Text("Current threats", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Warning)
            Text(simpleHtmlToAnnotated(threatsHtml), fontSize = 13.sp, color = CoachColors.TextPrimary, lineHeight = 19.sp)
        } else if (snap.cursor == 0 && summary?.hasAnyReview == true) {
            // Task 7: Game Summary appears automatically at start position in Coach tab
            Text("Game summary", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            if (summary.resultText.isNotBlank()) {
                Text(summary.resultText, fontSize = 13.sp, color = CoachColors.TextSecondary)
            }
            if (focusOutcomeText != null) {
                Surface(
                    color = if (focusBrokenMoves.isEmpty()) CoachColors.AccentSoft else CoachColors.WarningSoft,
                    shape = RoundedCornerShape(CoachDimens.RadiusSm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            focusOutcomeText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (focusBrokenMoves.isEmpty()) CoachColors.Accent else CoachColors.Warning
                        )
                        if (focusBrokenMoves.isNotEmpty()) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                focusBrokenMoves.forEach { m ->
                                    CompactActionButton(moveLabelForPly(m.ply, m.san)) { onGoToPly(m.ply + 1) }
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                CompactActionButton("Guided review", primary = true, onClick = onStartGuidedReview)
                if (gameMistakeCount > 0) {
                    CompactActionButton("Practise now ($gameMistakeCount)", onClick = onPractiseMistakes)
                }
            }
            summary.sides.forEach { sd ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .background(CoachColors.SurfaceElevated)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(sd.playerName, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextPrimary)
                    Text(
                        "${sd.accuracy.toInt()}% accuracy",
                        style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = CoachColors.Accent
                    )
                }
            }
            if (summary.turningPoints.isNotEmpty()) {
                Text("Key moments", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextSecondary)
                summary.turningPoints.take(5).forEach { tp ->
                    StackedChoiceRow(
                        title = "${tp.label} · ${tp.cls}",
                        subtitle = tp.summary,
                        onClick = { onGoToPly(tp.ply + 1) }
                    )
                }
            }
            summary.recommendations.forEach { rec ->
                StackedChoiceRow(
                    title = rec.title,
                    subtitle = rec.detail,
                    highlighted = true,
                    onClick = { onHandleAction(rec.action, rec.arg) }
                )
            }
        } else if (review != null) {
            val badgeCol = moveClassColor(review.cls, review.color)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(badgeCol))
                    Text(
                        "${review.label} · ${review.cls}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeCol
                    )
                }
                if (summary?.hasAnyReview == true) {
                    Text(
                        "Summary",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoachColors.Accent,
                        modifier = Modifier.clickable(onClick = onShowSummary).padding(4.dp)
                    )
                }
            }
            if (review.summary.isNotBlank()) Text(review.summary, fontSize = 13.sp, color = CoachColors.TextPrimary, lineHeight = 19.sp)
            review.what.forEach { Text("• $it", fontSize = 12.sp, color = CoachColors.TextSecondary, lineHeight = 18.sp) }
            review.why.forEach { Text("• $it", fontSize = 12.sp, color = CoachColors.TextSecondary, lineHeight = 18.sp) }
            review.fix.forEach { Text("Better: $it", fontSize = 12.sp, color = CoachColors.Accent, lineHeight = 18.sp) }
            if (review.terms.isNotEmpty()) {
                review.terms.forEach { t ->
                    Text("${t.title}: ${t.text}", fontSize = 11.sp, color = CoachColors.TextMuted, lineHeight = 16.sp)
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactActionButton("Ask why") { onAskWhy(review) }
                if (review.hasBestPv) CompactActionButton("Better line") { onPreviewBest(review.ply) }
                if (review.hasAfterPv && isFlaggedCls(review.cls)) CompactActionButton("See punishment") { onPreviewPlayed(review.ply) }
                CompactActionButton("Arrows", onClick = onToggleArrows)
            }
        } else {
            if (snap.oppWarnings.isNotEmpty()) {
                snap.oppWarnings.forEach { w ->
                    Text(w, fontSize = 13.sp, color = CoachColors.Warning, fontWeight = FontWeight.Medium)
                }
            }
            if (snap.oppOpportunity.isNotBlank()) {
                Text(snap.oppOpportunity, fontSize = 13.sp, color = CoachColors.Accent)
            }
            if (snap.oppWarnings.isEmpty() && snap.oppOpportunity.isBlank()) {
                Text(
                    if (snap.totalPlies == 0) "Make a move or start a new game to begin coaching."
                    else "Tap Review game or step through moves to inspect coaching notes.",
                    fontSize = 13.sp,
                    color = CoachColors.TextMuted,
                    lineHeight = 19.sp
                )
            }
        }
    }
}

@Composable
private fun MovesPanelContent(snap: SessionSnapshot, onGoToPly: (Int) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (snap.evalGraph.size >= 2) {
            EvalGraph(
                evalGraph = snap.evalGraph,
                moves = snap.moves,
                cursor = snap.cursor,
                onPickPly = onGoToPly,
            )
        }
        val pairs = snap.moves.chunked(2)
        pairs.forEachIndexed { idx, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${idx + 1}.",
                    style = TabularMono.copy(fontSize = 12.sp),
                    color = CoachColors.TextMuted,
                    modifier = Modifier.width(26.dp)
                )
                row.forEach { m ->
                    val isCur = snap.cursor == m.ply + 1
                    val col = if (m.reviewed && isFlaggedCls(m.cls)) moveClassColor(m.cls, m.color) else CoachColors.TextPrimary
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isCur) CoachColors.AccentSoft else Color.Transparent)
                            .clickable { onGoToPly(m.ply + 1) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            m.san,
                            style = TabularMono.copy(fontSize = 13.sp, fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal),
                            color = if (isCur) CoachColors.Accent else col
                        )
                        if (m.symbol.isNotBlank()) {
                            Text(m.symbol, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = col)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AskPanelContent(
    history: List<AskChatItem>,
    loading: Boolean,
    onSend: (String) -> Unit,
    onHandleAction: (String, String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (history.isEmpty()) {
                Text(
                    "Ask about plans, threats, tactics, openings, or the best move in this position.",
                    fontSize = 12.sp,
                    color = CoachColors.TextMuted
                )
            }
            history.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                        .background(if (item.isUser) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (item.isUser) AnnotatedString(item.text) else simpleHtmlToAnnotated(item.text),
                        fontSize = 13.sp,
                        color = if (item.isUser) CoachColors.Accent else CoachColors.TextPrimary,
                        lineHeight = 18.sp
                    )
                    if (!item.isUser && item.action.isNotBlank()) {
                        CompactActionButton("Open ${item.action}", onClick = { onHandleAction(item.action, item.arg) })
                    }
                }
            }
            if (loading) {
                Text("Thinking…", fontSize = 12.sp, color = CoachColors.TextMuted)
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Ask the coach…", color = CoachColors.TextMuted, fontSize = 13.sp) },
                singleLine = true,
                shape = RoundedCornerShape(CoachDimens.RadiusMd),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CoachColors.Accent,
                    unfocusedBorderColor = CoachColors.Border,
                    focusedTextColor = CoachColors.TextPrimary,
                    unfocusedTextColor = CoachColors.TextPrimary,
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    val q = draft.trim()
                    if (q.isNotEmpty()) {
                        draft = ""
                        onSend(q)
                    }
                },
                enabled = draft.isNotBlank() && !loading,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = CoachColors.Accent)
            }
        }
    }
}
