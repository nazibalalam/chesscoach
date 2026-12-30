package com.chesscoach.app.ui.play

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.state.AskController
import com.chesscoach.app.state.BoardInputController
import com.chesscoach.app.state.EngineLifecycleController
import com.chesscoach.app.state.GameLifecycleController
import com.chesscoach.app.state.PendingConfirmMove
import com.chesscoach.app.state.PendingSafetyWarning
import com.chesscoach.app.state.PlayPanelTab
import com.chesscoach.app.state.ProgressController
import com.chesscoach.app.state.ReviewAnalysisController
import com.chesscoach.app.state.SettingsLibraryController
import com.chesscoach.app.state.TrainController
import kotlinx.coroutines.flow.StateFlow

/**
 * Pure immutable UI state for Play & Review.
 * Screens consume this contract directly without holding a ViewModel reference.
 */
@Immutable
data class PlayReviewUiState(
    val snapshot: SessionSnapshot,
    val selectedSq: Int,
    val legalFromSelected: List<LegalMoveDto>,
    val pendingPromo: Pair<Int, Int>?,
    val pendingConfirm: PendingConfirmMove?,
    val pendingSafety: PendingSafetyWarning?,
    val engineError: String?,
    val opponentError: String?,
    val engineThinking: Boolean,
    val liveEvaluating: Boolean,
    val reviewProgress: Pair<Int, Int>?,
    val reviewSettingsMismatch: String? = null,
    val hint: HintDto?,
    val posAnalysis: PosAnalysisDto?,
    val threatsHtml: String?,
    val summary: GameSummaryDto?,
    val askHistory: List<AskChatItem>,
    val askLoading: Boolean,
    val panelTab: PlayPanelTab,
    val activeFocus: FocusInfo?,
    val focusOutcomeText: String?,
    val focusBrokenMoves: List<MoveItemDto>,
    val gameMistakeCount: Int,
    val savedGames: List<SavedGameRecord>,
    val showNewGameSheet: Boolean,
    val showGamesSheet: Boolean,
    val safetyNetEnabled: Boolean,
    val autoPlayEngines: Boolean = true,
    val engineDelayMs: Int = 1200,
    val customMoveForEngine: Boolean = false,
    val defaultWhiteElo: Int = 1400,
    val defaultBlackElo: Int = 1400,
    val defaultWhiteLimitStrength: Boolean = true,
    val defaultBlackLimitStrength: Boolean = true,
) {
    val unfinishedPlay: Boolean get() = snapshot.whiteIsEngine != snapshot.blackIsEngine && !snapshot.gameOver
    val canOfferCustomMove: Boolean
        get() {
            if (!snapshot.hasEngineSide || snapshot.gameOver || snapshot.cursor != snapshot.totalPlies) return false
            if (customMoveForEngine || snapshot.isEngineTurn) return true
            if (snapshot.totalPlies <= 0) return false
            val prevSide = 1 - snapshot.stm
            return if (prevSide == 0) snapshot.whiteIsEngine else snapshot.blackIsEngine
        }
    val currentMoveReviewed: Boolean
        get() = snapshot.cursor > 0 && snapshot.moves.getOrNull(snapshot.cursor - 1)?.reviewed == true
    val hasCoachOverlay: Boolean
        get() = hint != null || posAnalysis != null || threatsHtml != null
}

/** Pure action callbacks emitted by Play & Review UI. */
interface PlayReviewActions {
    fun onBack()
    fun onOpenSettings()
    fun onOpenNewGameSheet(open: Boolean)
    fun onOpenGamesSheet(open: Boolean)
    fun onOpenSavedGame(gameId: String)
    fun onDeleteSavedGame(gameId: String)
    fun onNewGame(vsEngine: Boolean, humanColor: Int, safetyNet: Boolean)
    fun onNewGameConfigured(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean,
    )
    fun onUpdateActiveControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean,
    )
    fun onToggleAutoPlay()
    fun onCycleEngineSpeed()
    fun onSetEngineDelayMs(delayMs: Int)
    fun onManualEngineMove()
    fun onToggleCustomMove()
    fun onSetSafetyNet(enabled: Boolean)
    fun onOpenPgnFile()
    fun onPastePgn()
    fun onOpenExampleGames()
    fun onOpenFen()
    fun onSavePgn(annotated: Boolean)
    fun onSharePgn()
    fun onCopyFen()
    fun onCopyPgn()
    fun onResign()
    fun onRetryEngines()
    fun onRetryOpponentMove()

    fun canStartDrag(sq: Int): Boolean
    fun isMoveLegal(from: Int, to: Int): Boolean
    fun onSquareTap(sq: Int)
    fun onDragMove(from: Int, to: Int)
    fun onSubmitPromotion(piece: Char)
    fun onCancelPromotion()
    fun onConfirmPendingMove()
    fun onCancelPendingMove()
    fun onTakeBackSafetyMove()
    fun onPlayThroughSafetyWarning()

    fun onGoToPly(ply: Int)
    fun onGoToNode(nodeId: Int)
    fun onReturnToGame()
    fun onDeleteVariation()
    fun onStepBack()
    fun onStepFwd()
    fun onUndo()
    fun onFlipBoard()
    fun onSelectPanelTab(tab: PlayPanelTab)

    fun onRequestHint()
    fun onRunFullReview()
    fun onReReviewGame()
    fun onDismissReviewMismatch()
    fun onAnalyzePosition()
    fun onShowThreats()
    fun onPlayFromHere()
    fun onShowSummary()
    fun onStartGuidedReview()
    fun onPractiseMistakes()
    fun onAskAboutMove(rv: ReviewDto)
    fun onAskCoach(question: String)
    fun onStartPreview(kind: String, ply: Int, altIndex: Int = 0, stepIdx: Int = 0)
    fun onStartPreviewLine(fen: String, ucis: List<String>, stepIdx: Int = 0)
    fun onStepPreview(delta: Int)
    fun onEndPreview()
    fun onDismissCoachOverlay()
    fun onHandleActionLink(action: String, arg: String)
}

fun modeBadgeLabel(snap: SessionSnapshot): String = when {
    snap.whiteIsEngine && snap.blackIsEngine -> "CvC"
    snap.whiteIsEngine -> "CvP"
    snap.blackIsEngine -> "PvC"
    else -> "PvP"
}

/** Concise status string driven by actual session snapshot. */
fun playStatusLabel(
    snap: SessionSnapshot,
    engineThinking: Boolean,
    opponentError: String?,
    autoPlayEngines: Boolean = true,
    customMoveForEngine: Boolean = false,
): String {
    if (opponentError != null) return opponentError
    if (snap.gameOver) {
        return when (snap.gameStatus) {
            "resigned" -> "You resigned · ${snap.result}"
            "checkmate" -> "Checkmate · ${snap.result}"
            "stalemate" -> "Stalemate · ½-½"
            "repetition" -> "Draw by repetition · ½-½"
            "fifty_move" -> "Draw (50 moves) · ½-½"
            "insufficient" -> "Draw (insufficient material) · ½-½"
            else -> if (snap.result.isNotBlank() && snap.result != "*") "Game over · ${snap.result}" else "Game over"
        }
    }
    val sideName = if (snap.stm == 0) "White" else "Black"
    if (customMoveForEngine && snap.isEngineTurn) {
        return "Custom move · play for $sideName"
    }
    val eloTag = if (snap.stm == 0) {
        if (snap.whiteLimitStrength) "${snap.whiteElo}" else "Max"
    } else {
        if (snap.blackLimitStrength) "${snap.blackElo}" else "Max"
    }
    if (engineThinking) return "$sideName (CPU $eloTag) thinking…"
    val turn = "$sideName to move"
    return when {
        snap.hasEngineSide && snap.cursor != snap.totalPlies -> "Move ${snap.cursor}/${snap.totalPlies}"
        snap.inCheck -> "$turn · Check"
        snap.isCvC && snap.isEngineTurn && !autoPlayEngines -> "Paused · $sideName (CPU $eloTag)"
        snap.isEngineTurn -> "$sideName (CPU $eloTag) turn"
        snap.hasEngineSide && snap.whiteIsEngine != snap.blackIsEngine -> "$sideName (You) to move"
        else -> turn
    }
}

/** Concise real-time advantage badge for the current board position. */
fun whoIsWinningLabel(evalText: String, winPctWhite: Double, evaluating: Boolean = false): Pair<String, Int> {
    val t = evalText.trim()
    if (t.isEmpty()) return (if (evaluating) "Evaluating…" else "Equal 0.0") to 0
    if (t.startsWith("#-")) return "Black M${t.removePrefix("#-")}" to -1
    if (t.startsWith("#")) return "White M${t.removePrefix("#")}" to 1
    if (t.startsWith("M") || t.startsWith("+M")) return "White $t" to 1
    if (t.startsWith("-M")) return "Black $t" to -1
    val cp = t.removePrefix("+").toDoubleOrNull()
    return when {
        cp != null && cp >= 0.4 -> "White +${"%.1f".format(cp)}" to 1
        cp != null && cp <= -0.4 -> "Black ${"%.1f".format(cp)}" to -1
        winPctWhite >= 56.0 -> "White $t" to 1
        winPctWhite <= 44.0 -> "Black $t" to -1
        else -> "Equal $t" to 0
    }
}

/**
 * Lifecycle-aware adapter binding Play & Review directly to the focused domain controllers.
 */
@Composable
fun rememberPlayReviewBinding(
    game: GameLifecycleController,
    board: BoardInputController,
    engine: EngineLifecycleController,
    review: ReviewAnalysisController,
    ask: AskController,
    train: TrainController,
    settingsController: SettingsLibraryController,
    progressController: ProgressController,
    panelTabFlow: StateFlow<PlayPanelTab>,
    showNewGameSheetFlow: StateFlow<Boolean>,
    showGamesSheetFlow: StateFlow<Boolean>,
    onSelectPanelTab: (PlayPanelTab) -> Unit,
    onOpenNewGameSheet: (Boolean) -> Unit,
    onOpenGamesSheet: (Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPgnFile: () -> Unit,
    onPastePgn: () -> Unit,
    onOpenExampleGames: () -> Unit,
    onOpenFen: () -> Unit,
    onSavePgn: (Boolean) -> Unit,
    onSharePgn: () -> Unit,
    onCopyFen: () -> Unit,
    onCopyPgn: () -> Unit,
): Pair<PlayReviewUiState, PlayReviewActions> {
    val snap by game.snapshot.collectAsState()
    val selectedSq by board.selectedSq.collectAsState()
    val legalFromSelected by board.legalFromSelected.collectAsState()
    val pendingPromo by board.pendingPromo.collectAsState()
    val pendingConfirm by board.pendingConfirmMove.collectAsState()
    val pendingSafety by board.pendingSafetyWarning.collectAsState()
    val engineError by engine.engineError.collectAsState()
    val opponentError by engine.opponentError.collectAsState()
    val engineThinking by engine.engineThinking.collectAsState()
    val liveEvaluating by review.liveEvaluating.collectAsState()
    val reviewProgress by review.reviewProgress.collectAsState()
    val reviewSettingsMismatch by review.reviewSettingsMismatch.collectAsState()
    val hint by review.hint.collectAsState()
    val posAnalysis by review.posAnalysis.collectAsState()
    val threatsHtml by review.threatsHtml.collectAsState()
    val summary by review.summary.collectAsState()
    val askHistory by ask.history.collectAsState()
    val askLoading by ask.loading.collectAsState()
    val panelTab by panelTabFlow.collectAsState()
    val activeFocus by progressController.activeFocus.collectAsState()
    val focusOutcome by progressController.focusOutcome.collectAsState()
    val drills by train.drills.collectAsState()
    val savedGames by game.savedGames.collectAsState()
    val showNewSheet by showNewGameSheetFlow.collectAsState()
    val showGamesSheet by showGamesSheetFlow.collectAsState()
    val safetyNetEnabled by game.safetyNetEnabled.collectAsState()
    val autoPlayEngines by game.autoPlayEngines.collectAsState()
    val engineDelayMs by game.engineDelayMs.collectAsState()
    val customMoveForEngine by game.customMoveForEngine.collectAsState()
    val settings by settingsController.settings.collectAsState()

    val gameMistakeCount = remember(drills, snap.gameId) {
        drills.mistakes.count { it.gameId == snap.gameId }
    }
    val focusOutcomeText = focusOutcome?.let { fo ->
        if (fo.brokenMoves.isEmpty()) "Focus (${fo.focus.title}): Kept"
        else "Focus (${fo.focus.title}): Broken ${fo.brokenMoves.size}×"
    }

    val state = PlayReviewUiState(
        snapshot = snap,
        selectedSq = selectedSq,
        legalFromSelected = legalFromSelected,
        pendingPromo = pendingPromo,
        pendingConfirm = pendingConfirm,
        pendingSafety = pendingSafety,
        engineError = engineError,
        opponentError = opponentError,
        engineThinking = engineThinking,
        liveEvaluating = liveEvaluating,
        reviewProgress = reviewProgress,
        reviewSettingsMismatch = reviewSettingsMismatch,
        hint = hint,
        posAnalysis = posAnalysis,
        threatsHtml = threatsHtml,
        summary = summary,
        askHistory = askHistory,
        askLoading = askLoading,
        panelTab = panelTab,
        activeFocus = activeFocus,
        focusOutcomeText = focusOutcomeText,
        focusBrokenMoves = focusOutcome?.brokenMoves ?: emptyList(),
        gameMistakeCount = gameMistakeCount,
        savedGames = savedGames,
        showNewGameSheet = showNewSheet,
        showGamesSheet = showGamesSheet,
        safetyNetEnabled = safetyNetEnabled,
        autoPlayEngines = autoPlayEngines,
        engineDelayMs = engineDelayMs,
        customMoveForEngine = customMoveForEngine,
        defaultWhiteElo = settings.whiteElo,
        defaultBlackElo = settings.blackElo,
        defaultWhiteLimitStrength = settings.whiteLimitStrength,
        defaultBlackLimitStrength = settings.blackLimitStrength,
    )

    val actions = remember(
        game, board, engine, review, ask, train, settingsController,
        onSelectPanelTab, onOpenNewGameSheet, onOpenGamesSheet,
        onBack, onOpenSettings, onOpenPgnFile, onPastePgn, onOpenExampleGames,
        onOpenFen, onSavePgn, onSharePgn, onCopyFen, onCopyPgn,
    ) {
        object : PlayReviewActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onOpenNewGameSheet(open: Boolean) = onOpenNewGameSheet(open)
            override fun onOpenGamesSheet(open: Boolean) = onOpenGamesSheet(open)
            override fun onOpenSavedGame(gameId: String) = game.openSavedGame(gameId)
            override fun onDeleteSavedGame(gameId: String) = game.deleteSavedGame(gameId)
            override fun onNewGame(vsEngine: Boolean, humanColor: Int, safetyNet: Boolean) =
                game.newGame(vsEngine, humanColor, safetyNet)
            override fun onNewGameConfigured(
                whiteIsEngine: Boolean,
                blackIsEngine: Boolean,
                whiteElo: Int,
                blackElo: Int,
                whiteLimitStrength: Boolean,
                blackLimitStrength: Boolean,
                safetyNet: Boolean,
            ) = game.newGameWithControllers(
                whiteIsEngine, blackIsEngine,
                whiteElo, blackElo,
                whiteLimitStrength, blackLimitStrength,
                safetyNet,
            )
            override fun onUpdateActiveControllers(
                whiteIsEngine: Boolean,
                blackIsEngine: Boolean,
                whiteElo: Int,
                blackElo: Int,
                whiteLimitStrength: Boolean,
                blackLimitStrength: Boolean,
                safetyNet: Boolean,
            ) = game.updateActiveControllers(
                whiteIsEngine, blackIsEngine,
                whiteElo, blackElo,
                whiteLimitStrength, blackLimitStrength,
                safetyNet,
            )
            override fun onToggleAutoPlay() = game.toggleAutoPlayEngines()
            override fun onCycleEngineSpeed() = game.cycleEngineDelayMs()
            override fun onSetEngineDelayMs(delayMs: Int) = game.setEngineDelayMs(delayMs)
            override fun onManualEngineMove() = game.triggerManualEngineMove()
            override fun onToggleCustomMove() = game.toggleCustomMoveForEngine()
            override fun onSetSafetyNet(enabled: Boolean) = game.setSafetyNetEnabled(enabled)
            override fun onOpenPgnFile() = onOpenPgnFile()
            override fun onPastePgn() = onPastePgn()
            override fun onOpenExampleGames() = onOpenExampleGames()
            override fun onOpenFen() = onOpenFen()
            override fun onSavePgn(annotated: Boolean) = onSavePgn(annotated)
            override fun onSharePgn() = onSharePgn()
            override fun onCopyFen() = onCopyFen()
            override fun onCopyPgn() = onCopyPgn()
            override fun onResign() = game.resign()
            override fun onRetryEngines() = engine.startEngines()
            override fun onRetryOpponentMove() = engine.retryOpponentMove()
            override fun canStartDrag(sq: Int): Boolean = board.canStartDragOnBoard(sq)
            override fun isMoveLegal(from: Int, to: Int): Boolean = board.isMoveLegalOnBoard(from, to)
            override fun onSquareTap(sq: Int) = board.onSquareTap(sq)
            override fun onDragMove(from: Int, to: Int) = board.onDragMove(from, to)
            override fun onSubmitPromotion(piece: Char) = board.submitPromotion(piece)
            override fun onCancelPromotion() = board.cancelPromotion()
            override fun onConfirmPendingMove() = board.confirmPendingMove()
            override fun onCancelPendingMove() = board.cancelPendingMove()
            override fun onTakeBackSafetyMove() = board.takeBackSafetyMove()
            override fun onPlayThroughSafetyWarning() = board.playThroughSafetyWarning()
            override fun onGoToPly(ply: Int) = board.goTo(ply)
            override fun onGoToNode(nodeId: Int) = board.goToNode(nodeId)
            override fun onReturnToGame() = board.returnToGame()
            override fun onDeleteVariation() = board.deleteVariation()
            override fun onStepBack() = board.stepBack()
            override fun onStepFwd() = board.stepFwd()
            override fun onUndo() = board.undo()
            override fun onFlipBoard() = board.flipBoard()
            override fun onSelectPanelTab(tab: PlayPanelTab) = onSelectPanelTab(tab)
            override fun onRequestHint() = review.requestHint()
            override fun onRunFullReview() = review.runFullReview()
            override fun onReReviewGame() = review.reReviewGame()
            override fun onDismissReviewMismatch() = review.dismissReviewMismatch()
            override fun onAnalyzePosition() = review.analyzePosition()
            override fun onShowThreats() = review.showThreats()
            override fun onPlayFromHere() = game.playFromHere()
            override fun onShowSummary() = review.showSummaryInCoach()
            override fun onStartGuidedReview() = train.startGuidedReview()
            override fun onPractiseMistakes() = train.practiseGameMistakes()
            override fun onAskAboutMove(rv: ReviewDto) = ask.askAboutMove("Explain my last move")
            override fun onAskCoach(question: String) = ask.askCoach(question)
            override fun onStartPreview(kind: String, ply: Int, altIndex: Int, stepIdx: Int) =
                board.startPreview(kind, ply, altIndex, stepIdx)
            override fun onStartPreviewLine(fen: String, ucis: List<String>, stepIdx: Int) =
                board.startPreviewLine(fen, ucis, stepIdx)
            override fun onStepPreview(delta: Int) = board.stepPreview(delta)
            override fun onEndPreview() = board.endPreview()
            override fun onDismissCoachOverlay() = board.dismissCoachOverlay()
            override fun onHandleActionLink(action: String, arg: String) = settingsController.handleActionLink(action, arg)
        }
    }

    return state to actions
}
