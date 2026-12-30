package com.chesscoach.app.ui.play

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.state.PlayPanelTab
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.PromotionPickerDialog
import com.chesscoach.app.ui.components.VerticalEvalBar
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

/**
 * Play & Review screen shell.
 * Delegates top bar / banners to [PlayReviewTopBar] and [PlayStatusBanners],
 * contextual bottom bubbles to [PlayReviewBottomBar], and modals to sibling files.
 */
@Composable
fun PlayReviewScreen(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val snap = state.snapshot

    var showModeSheet by remember { mutableStateOf(false) }
    var showDelayDialog by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedGameRecord?>(null) }
    var askSelectedCategory by rememberSaveable { mutableIntStateOf(0) }

    val statusText = remember(
        snap,
        state.engineThinking,
        state.opponentError,
        state.autoPlayEngines,
        state.customMoveForEngine,
    ) {
        playStatusLabel(
            snap = snap,
            engineThinking = state.engineThinking,
            opponentError = state.opponentError,
            autoPlayEngines = state.autoPlayEngines,
            customMoveForEngine = state.customMoveForEngine,
        )
    }
    val subtitle = remember(snap, statusText) {
        buildList {
            if (snap.isVariation) add("Variation")
            add(statusText)
            when {
                state.customMoveForEngine && snap.isEngineTurn -> add("Custom")
                snap.assisted -> add("Assisted")
                snap.whiteIsEngine != snap.blackIsEngine && !snap.gameOver && state.activeFocus != null ->
                    add(state.activeFocus.shortPrompt)
            }
        }.joinToString(" · ")
    }

    val hasSummaryActions = (state.summary?.hasAnyReview == true) ||
        (!snap.allReviewed && snap.totalPlies > 0) ||
        state.gameMistakeCount > 0
    val hasMovesActions = snap.inVariation || (!snap.allReviewed && snap.totalPlies > 0)
    val showBottomBubbles = when (state.panelTab) {
        PlayPanelTab.SUMMARY -> hasSummaryActions
        PlayPanelTab.COACH -> true
        PlayPanelTab.MOVES -> hasMovesActions
        PlayPanelTab.ASK -> true
    }

    StudioScaffold(
        topBar = {
            PlayReviewTopBar(
                state = state,
                subtitle = subtitle,
                actions = actions,
                onOpenModeSheet = { showModeSheet = true },
                onRequestResign = { showResignConfirm = true },
                onRequestDeleteActive = {
                    state.savedGames.firstOrNull { it.id == snap.gameId }?.let { deleteTarget = it }
                },
            )
        },
        bottomBar = if (showBottomBubbles) {
            {
                PlayReviewBottomBar(
                    state = state,
                    askSelectedCategory = askSelectedCategory,
                    onSelectAskCategory = { askSelectedCategory = it },
                    actions = actions,
                )
            }
        } else {
            null
        },
    ) {
        PlayStatusBanners(state = state, actions = actions)

        StudioBoardStage(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            portraitBoardFraction = 0.54f,
            board = { boardSide ->
                val boardShape = RoundedCornerShape(spec.shapes.sm)
                val innerBoard = (boardSide - 34.dp).coerceAtLeast(160.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    VerticalEvalBar(
                        winPctWhite = snap.evalWinPct,
                        evalText = snap.evalText,
                        flipped = snap.flipped,
                        modifier = Modifier.height(innerBoard),
                    )
                    Box(
                        modifier = Modifier
                            .size(innerBoard)
                            .studioSurface(role = SurfaceRole.Inset, shape = boardShape, borderWidth = StudioMetrics.Hairline),
                    ) {
                        ChessBoardCanvas(
                            board = snap.board,
                            flipped = snap.flipped,
                            interactive = !snap.previewing,
                            lastFrom = snap.lastFrom,
                            lastTo = snap.lastTo,
                            selectedSq = state.selectedSq,
                            legalTargets = state.legalFromSelected.map { it.to }.toSet(),
                            hintSq = snap.hintSq,
                            inCheckSq = snap.inCheckSq,
                            arrows = snap.arrows,
                            badgeSq = snap.badgeSq,
                            badgeText = snap.badgeText,
                            badgeColor = snap.badgeColor,
                            pendingMove = state.pendingConfirm?.let { it.from to it.to },
                            pendingPromoChar = state.pendingConfirm?.promoChar,
                            canStartDrag = actions::canStartDrag,
                            isMoveAllowed = actions::isMoveLegal,
                            onSquareTap = actions::onSquareTap,
                            onDragMove = actions::onDragMove,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            toolbar = {
                BoardToolbar(
                    state = state,
                    actions = actions,
                    onOpenDelayDialog = { showDelayDialog = true },
                )
            },
            panel = {
                when (state.panelTab) {
                    PlayPanelTab.SUMMARY -> SummaryPanel(state = state, actions = actions)
                    PlayPanelTab.COACH -> CoachPanel(state = state, actions = actions)
                    PlayPanelTab.MOVES -> MovesPanel(
                        snap = snap,
                        onGoToPly = actions::onGoToPly,
                        onGoToNode = actions::onGoToNode,
                    )
                    PlayPanelTab.ASK -> AskPanel(
                        history = state.askHistory,
                        loading = state.askLoading,
                        onSend = actions::onAskCoach,
                        onHandleAction = actions::onHandleActionLink,
                        onPreviewLine = actions::onStartPreviewLine,
                    )
                }
            },
        )
    }

    state.pendingPromo?.let {
        PromotionPickerDialog(
            isWhite = snap.stm == 0,
            onSelect = actions::onSubmitPromotion,
            onDismiss = actions::onCancelPromotion,
        )
    }

    if (state.showNewGameSheet) {
        NewGameModal(
            safetyNetEnabled = state.safetyNetEnabled,
            initialWhiteIsEngine = snap.whiteIsEngine,
            initialBlackIsEngine = snap.blackIsEngine,
            initialWhiteElo = state.defaultWhiteElo,
            initialBlackElo = state.defaultBlackElo,
            initialWhiteLimitStrength = state.defaultWhiteLimitStrength,
            initialBlackLimitStrength = state.defaultBlackLimitStrength,
            initialDelayMs = state.engineDelayMs,
            onDelayChange = actions::onSetEngineDelayMs,
            onSetSafetyNet = actions::onSetSafetyNet,
            onDismiss = { actions.onOpenNewGameSheet(false) },
            onStartConfigured = actions::onNewGameConfigured,
            onPastePgn = { actions.onOpenNewGameSheet(false); actions.onPastePgn() },
            onOpenPgnFile = { actions.onOpenNewGameSheet(false); actions.onOpenPgnFile() },
            onOpenExampleGames = { actions.onOpenNewGameSheet(false); actions.onOpenExampleGames() },
            onSetFen = { actions.onOpenNewGameSheet(false); actions.onOpenFen() },
        )
    }

    if (showModeSheet) {
        MatchModeModal(
            safetyNetEnabled = state.safetyNetEnabled,
            initialWhiteIsEngine = snap.whiteIsEngine,
            initialBlackIsEngine = snap.blackIsEngine,
            initialWhiteElo = if (snap.whiteIsEngine) snap.whiteElo else state.defaultWhiteElo,
            initialBlackElo = if (snap.blackIsEngine) snap.blackElo else state.defaultBlackElo,
            initialWhiteLimitStrength = if (snap.whiteIsEngine) snap.whiteLimitStrength else state.defaultWhiteLimitStrength,
            initialBlackLimitStrength = if (snap.blackIsEngine) snap.blackLimitStrength else state.defaultBlackLimitStrength,
            initialDelayMs = state.engineDelayMs,
            onDismiss = { showModeSheet = false },
            onApply = { wEng, bEng, wElo, bElo, wLim, bLim, safetyNet, delayMs ->
                showModeSheet = false
                actions.onSetEngineDelayMs(delayMs)
                actions.onUpdateActiveControllers(wEng, bEng, wElo, bElo, wLim, bLim, safetyNet)
            },
        )
    }

    if (showDelayDialog) {
        CvcDelayDialog(
            initialDelayMs = state.engineDelayMs,
            onApply = { delayMs ->
                showDelayDialog = false
                actions.onSetEngineDelayMs(delayMs)
            },
            onDismiss = { showDelayDialog = false },
        )
    }

    if (state.showGamesSheet) {
        SavedGamesModal(
            games = state.savedGames,
            activeGameId = snap.gameId,
            onDismiss = { actions.onOpenGamesSheet(false) },
            onOpenGame = actions::onOpenSavedGame,
            onRequestDelete = { deleteTarget = it },
        )
    }

    if (showResignConfirm) {
        ConfirmResignDialog(
            onConfirm = { showResignConfirm = false; actions.onResign() },
            onDismiss = { showResignConfirm = false },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteGameDialog(
            target = target,
            onConfirm = {
                val id = target.id
                deleteTarget = null
                actions.onDeleteSavedGame(id)
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun BoardToolbar(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
    onOpenDelayDialog: () -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    val snap = state.snapshot

    Column(modifier = Modifier.fillMaxWidth()) {
        state.pendingConfirm?.let {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Raised, shape = RectangleShape, borderWidth = 0.dp)
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Confirm move?", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                StudioButton(label = "Cancel", compact = true, onClick = actions::onCancelPendingMove)
                StudioButton(label = "Confirm", variant = StudioButtonVariant.Primary, compact = true, onClick = actions::onConfirmPendingMove)
            }
        }

        state.pendingSafety?.let {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(
                        role = SurfaceRole.Raised,
                        shape = RectangleShape,
                        borderWidth = 0.dp,
                        overrideBaseColor = c.warningSoft,
                    )
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Check what they can take",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.warning,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StudioButton(label = "Take back", variant = StudioButtonVariant.Primary, compact = true, onClick = actions::onTakeBackSafetyMove)
                StudioButton(label = "Play it", compact = true, onClick = actions::onPlayThroughSafetyWarning)
            }
        }

        if (state.customMoveForEngine && snap.isEngineTurn && !snap.gameOver) {
            val sideName = if (snap.stm == 0) "White" else "Black"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(
                        role = SurfaceRole.Raised,
                        shape = RectangleShape,
                        borderWidth = 0.dp,
                        overrideBaseColor = c.accentSoft,
                    )
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Custom move — play for $sideName",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.accent,
                    modifier = Modifier.weight(1f),
                )
                StudioButton(
                    label = "Let CPU move",
                    compact = true,
                    modifier = Modifier.testTag("cancel_custom_move_button"),
                    onClick = actions::onToggleCustomMove,
                )
            }
        }

        if (snap.previewing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Raised, shape = RectangleShape, borderWidth = 0.dp)
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Preview ${snap.previewIdx}/${snap.previewMoves.size}",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = c.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StudioButton(label = "Back", compact = true, onClick = { actions.onStepPreview(-1) })
                StudioButton(label = "Next", compact = true, onClick = { actions.onStepPreview(1) })
                StudioButton(label = "Done", variant = StudioButtonVariant.Primary, compact = true, onClick = actions::onEndPreview)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceXs),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioIconButton(onClick = { actions.onGoToPly(0) }, enabled = snap.cursor > 0, contentDescription = "Start of game", icon = Icons.Default.FirstPage)
            StudioIconButton(onClick = actions::onStepBack, enabled = snap.cursor > 0, contentDescription = "Previous move", icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft)
            StudioIconButton(onClick = actions::onStepFwd, enabled = snap.cursor < snap.totalPlies, contentDescription = "Next move", icon = Icons.AutoMirrored.Filled.KeyboardArrowRight)
            StudioIconButton(onClick = { actions.onGoToPly(snap.totalPlies) }, enabled = snap.cursor < snap.totalPlies, contentDescription = "End of game", icon = Icons.AutoMirrored.Filled.LastPage)
            StudioIconButton(onClick = actions::onUndo, enabled = snap.totalPlies > 0, contentDescription = "Undo move", icon = Icons.AutoMirrored.Filled.Undo, modifier = Modifier.testTag("play_undo_button"))
            StudioIconButton(onClick = actions::onFlipBoard, contentDescription = "Flip board", icon = Icons.Default.Cached)
        }

        if (snap.isCvC && !snap.gameOver) {
            val speedLabel = formatDelayLabel(state.engineDelayMs)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioIconButton(
                    onClick = actions::onToggleAutoPlay,
                    contentDescription = if (state.autoPlayEngines) "Pause auto-play" else "Resume auto-play",
                    icon = if (state.autoPlayEngines) Icons.Default.Pause else Icons.Default.PlayArrow,
                    highlighted = state.autoPlayEngines,
                    modifier = Modifier.testTag("cvc_play_pause_button"),
                )
                StudioButton(
                    label = "Move now",
                    compact = true,
                    icon = Icons.Default.SkipNext,
                    enabled = snap.isEngineTurn && !state.engineThinking && !state.customMoveForEngine,
                    modifier = Modifier.testTag("cvc_move_now_button"),
                    onClick = actions::onManualEngineMove,
                )
                Spacer(Modifier.weight(1f))
                StudioButton(
                    label = "Time: $speedLabel",
                    compact = true,
                    modifier = Modifier.testTag("cvc_speed_button"),
                    onClick = onOpenDelayDialog,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
        ) {
            StudioSegmentedControl(
                items = listOf(
                    PlayPanelTab.SUMMARY to "Summary",
                    PlayPanelTab.COACH to "Coach",
                    PlayPanelTab.MOVES to "Moves",
                    PlayPanelTab.ASK to "Ask",
                ),
                selected = state.panelTab,
                onSelect = actions::onSelectPanelTab,
            )
        }
        StudioDivider()
    }
}
