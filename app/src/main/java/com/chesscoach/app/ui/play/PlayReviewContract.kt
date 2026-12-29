package com.chesscoach.app.ui.play

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.PendingConfirmMove
import com.chesscoach.app.PendingSafetyWarning
import com.chesscoach.app.PlayPanelTab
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

    // Board & moves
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

    // Navigation & view controls
    fun onGoToPly(ply: Int)
    fun onGoToNode(nodeId: Int)
    fun onReturnToGame()
    fun onDeleteVariation()
    fun onStepBack()
    fun onStepFwd()
    fun onUndo()
    fun onFlipBoard()
    fun onSelectPanelTab(tab: PlayPanelTab)

    // Coaching & analysis
    fun onRequestHint()
    fun onRunFullReview()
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
    if (t.startsWith("#-")) {
        return "Black M${t.removePrefix("#-")}" to -1
    }
    if (t.startsWith("#")) {
        return "White M${t.removePrefix("#")}" to 1
    }
    if (t.startsWith("M") || t.startsWith("+M")) {
        return "White $t" to 1
    }
    if (t.startsWith("-M")) {
        return "Black $t" to -1
    }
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
 * Thin lifecycle-aware adapter binding [ChessCoachViewModel] to pure
 * [PlayReviewUiState] + [PlayReviewActions] contracts.
 */
@Composable
fun rememberPlayReviewBinding(
    vm: ChessCoachViewModel,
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
    val snap by vm.snapshot.collectAsState()
    val selectedSq by vm.selectedSq.collectAsState()
    val legalFromSelected by vm.legalFromSelected.collectAsState()
    val pendingPromo by vm.pendingPromo.collectAsState()
    val pendingConfirm by vm.pendingConfirmMove.collectAsState()
    val pendingSafety by vm.pendingSafetyWarning.collectAsState()
    val engineError by vm.engineError.collectAsState()
    val opponentError by vm.opponentError.collectAsState()
    val engineThinking by vm.engineThinking.collectAsState()
    val liveEvaluating by vm.liveEvaluating.collectAsState()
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
    val autoPlayEngines by vm.autoPlayEngines.collectAsState()
    val engineDelayMs by vm.engineDelayMs.collectAsState()
    val customMoveForEngine by vm.customMoveForEngine.collectAsState()
    val settings by vm.settings.collectAsState()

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

    val actions = remember(vm, onBack, onOpenSettings, onOpenPgnFile, onPastePgn, onOpenExampleGames, onOpenFen, onSavePgn, onSharePgn, onCopyFen, onCopyPgn) {
        object : PlayReviewActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onOpenNewGameSheet(open: Boolean) = vm.openNewGameSheet(open)
            override fun onOpenGamesSheet(open: Boolean) = vm.openGamesSheet(open)
            override fun onOpenSavedGame(gameId: String) = vm.openSavedGame(gameId)
            override fun onDeleteSavedGame(gameId: String) = vm.deleteSavedGame(gameId)
            override fun onNewGame(vsEngine: Boolean, humanColor: Int, safetyNet: Boolean) =
                vm.newGame(vsEngine, humanColor, safetyNet)
            override fun onNewGameConfigured(
                whiteIsEngine: Boolean,
                blackIsEngine: Boolean,
                whiteElo: Int,
                blackElo: Int,
                whiteLimitStrength: Boolean,
                blackLimitStrength: Boolean,
                safetyNet: Boolean,
            ) = vm.newGameWithControllers(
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
            ) = vm.updateActiveControllers(
                whiteIsEngine, blackIsEngine,
                whiteElo, blackElo,
                whiteLimitStrength, blackLimitStrength,
                safetyNet,
            )
            override fun onToggleAutoPlay() = vm.toggleAutoPlayEngines()
            override fun onCycleEngineSpeed() = vm.cycleEngineDelayMs()
            override fun onSetEngineDelayMs(delayMs: Int) = vm.setEngineDelayMs(delayMs)
            override fun onManualEngineMove() = vm.triggerManualEngineMove()
            override fun onToggleCustomMove() = vm.toggleCustomMoveForEngine()
            override fun onSetSafetyNet(enabled: Boolean) = vm.setSafetyNetEnabled(enabled)
            override fun onOpenPgnFile() = onOpenPgnFile()
            override fun onPastePgn() = onPastePgn()
            override fun onOpenExampleGames() = onOpenExampleGames()
            override fun onOpenFen() = onOpenFen()
            override fun onSavePgn(annotated: Boolean) = onSavePgn(annotated)
            override fun onSharePgn() = onSharePgn()
            override fun onCopyFen() = onCopyFen()
            override fun onCopyPgn() = onCopyPgn()
            override fun onResign() = vm.resign()
            override fun onRetryEngines() = vm.startEngines()
            override fun onRetryOpponentMove() = vm.retryOpponentMove()
            override fun canStartDrag(sq: Int): Boolean = vm.canStartDragOnBoard(sq)
            override fun isMoveLegal(from: Int, to: Int): Boolean = vm.isMoveLegalOnBoard(from, to)
            override fun onSquareTap(sq: Int) = vm.onSquareTap(sq)
            override fun onDragMove(from: Int, to: Int) = vm.onDragMove(from, to)
            override fun onSubmitPromotion(piece: Char) = vm.submitPromotion(piece)
            override fun onCancelPromotion() = vm.cancelPromotion()
            override fun onConfirmPendingMove() = vm.confirmPendingMove()
            override fun onCancelPendingMove() = vm.cancelPendingMove()
            override fun onTakeBackSafetyMove() = vm.takeBackSafetyMove()
            override fun onPlayThroughSafetyWarning() = vm.playThroughSafetyWarning()
            override fun onGoToPly(ply: Int) = vm.goTo(ply)
            override fun onGoToNode(nodeId: Int) = vm.goToNode(nodeId)
            override fun onReturnToGame() = vm.returnToGame()
            override fun onDeleteVariation() = vm.deleteVariation()
            override fun onStepBack() = vm.stepBack()
            override fun onStepFwd() = vm.stepFwd()
            override fun onUndo() = vm.undo()
            override fun onFlipBoard() = vm.flipBoard()
            override fun onSelectPanelTab(tab: PlayPanelTab) = vm.selectPlayPanelTab(tab)
            override fun onRequestHint() = vm.requestHint()
            override fun onRunFullReview() = vm.runFullReview()
            override fun onAnalyzePosition() = vm.analyzePosition()
            override fun onShowThreats() = vm.showThreats()
            override fun onPlayFromHere() = vm.playFromHere()
            override fun onShowSummary() = vm.showSummaryInCoach()
            override fun onStartGuidedReview() = vm.startGuidedReview()
            override fun onPractiseMistakes() = vm.practiseGameMistakes()
            override fun onAskAboutMove(rv: ReviewDto) = vm.askAboutMove("Explain my last move")
            override fun onAskCoach(question: String) = vm.askCoach(question)
            override fun onStartPreview(kind: String, ply: Int, altIndex: Int, stepIdx: Int) =
                vm.startPreview(kind, ply, altIndex, stepIdx)
            override fun onStartPreviewLine(fen: String, ucis: List<String>, stepIdx: Int) =
                vm.startPreviewLine(fen, ucis, stepIdx)
            override fun onStepPreview(delta: Int) = vm.stepPreview(delta)
            override fun onEndPreview() = vm.endPreview()
            override fun onDismissCoachOverlay() = vm.dismissCoachOverlay()
            override fun onHandleActionLink(action: String, arg: String) = vm.handleActionLink(action, arg)
        }
    }

    return state to actions
}
