package com.chesscoach.app.state

import android.net.Uri
import com.chesscoach.app.ActiveMistakeDeckSession
import com.chesscoach.app.AppTab
import com.chesscoach.app.PendingConfirmMove
import com.chesscoach.app.PendingSafetyWarning
import com.chesscoach.app.PlayPanelTab
import com.chesscoach.app.TrainSection
import com.chesscoach.app.data.BackupManager
import com.chesscoach.app.data.BackupResult
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.DrillDeckState
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.AskAnswerDto
import com.chesscoach.app.nativebridge.AskBridge
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.BridgeParser
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.FocusOutcome
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.GuidedReviewItem
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.ImportBridge
import com.chesscoach.app.nativebridge.ImportValidationDto
import com.chesscoach.app.nativebridge.LearnBridge
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto
import com.chesscoach.app.nativebridge.NativeBridge
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.PosAnalysisLineDto
import com.chesscoach.app.nativebridge.ProgressBridge
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.nativebridge.TrainBridge
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.sqToUci
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Manages active games CRUD, controller roles, board gestures, safety net, variations & previews. */
class GameBoardController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val gameStore: GameStore,
    private val settingsStore: SettingsStore,
    private val review: EngineReviewController,
    private val progress: ProgressController,
    private val updateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    // ---- Games CRUD (Tasks 2, 4, 5, 9, 17, 19)
    fun newGame(playMode: Boolean, humanColor: Int, safetyNet: Boolean = state._safetyNetEnabled.value) {
        val s = state._settings.value
        val wEngine = playMode && humanColor == 1
        val bEngine = playMode && humanColor == 0
        newGameWithControllers(
            whiteIsEngine = wEngine,
            blackIsEngine = bEngine,
            whiteElo = s.oppElo,
            blackElo = s.oppElo,
            whiteLimitStrength = s.limitStrength,
            blackLimitStrength = s.limitStrength,
            safetyNet = safetyNet,
        )
    }

    fun newGameWithControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean = state._safetyNetEnabled.value,
    ) {
        val anyEngine = whiteIsEngine || blackIsEngine
        val isCvC = whiteIsEngine && blackIsEngine
        val singleHuman = whiteIsEngine != blackIsEngine
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state._safetyNetEnabled.value = singleHuman && safetyNet
        state._showNewGameSheet.value = false
        state._tab.value = AppTab.PLAY
        state.clearOverlays()
        state._opponentError.value = null
        state._summary.value = null
        state._askHistory.value = emptyList()
        state._reviewProgress.value = null
        state._engineThinking.value = false
        state._playPanelTab.value = PlayPanelTab.COACH

        val wElo = whiteElo.coerceIn(800, 3190)
        val bElo = blackElo.coerceIn(800, 3190)
        updateSettings {
            it.copy(
                whiteElo = wElo,
                blackElo = bElo,
                whiteLimitStrength = whiteLimitStrength,
                blackLimitStrength = blackLimitStrength,
                oppElo = if (singleHuman) (if (whiteIsEngine) wElo else bElo) else it.oppElo,
                limitStrength = if (singleHuman) (if (whiteIsEngine) whiteLimitStrength else blackLimitStrength) else it.limitStrength,
            )
        }

        val id = runtime.newUuid()

        val title = when {
            isCvC -> "CPU ${runtime.cpuTag(wElo, whiteLimitStrength)} vs CPU ${runtime.cpuTag(bElo, blackLimitStrength)}"
            whiteIsEngine -> "Black vs Stockfish (${runtime.cpuTag(wElo, whiteLimitStrength)})"
            blackIsEngine -> "White vs Stockfish (${runtime.cpuTag(bElo, blackLimitStrength)})"
            else -> "Player vs Player"
        }

        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val snap = BridgeParser.parseSnapshot(
                NativeBridge.nativeNewGameWithControllers(
                    id, title,
                    whiteIsEngine, blackIsEngine,
                    wElo, bElo,
                    whiteLimitStrength, blackLimitStrength,
                    false, isCvC || !singleHuman
                )
            )
            if (snap != null) {
                state.applySnapshot(snap)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                if (anyEngine && state.shouldAutoPlayEngineTurn(snap)) {
                    review.maybeRequestOpponentMove(manual = false)
                } else {
                    review.maybeAutoHint(snap)
                }
            }
        }
    }

    fun toggleAutoPlayEngines() {
        val next = !state._autoPlayEngines.value
        state._autoPlayEngines.value = next
        updateSettings { it.copy(cvcAutoPlay = next) }
        if (!next) {
            state.pendingCvCDelayJob?.cancel()
            state.pendingCvCDelayJob = null
        } else {
            val snap = state._snapshot.value
            if (snap.isCvC && state.shouldAutoPlayEngineTurn(snap) && !state._engineThinking.value) {
                review.maybeRequestOpponentMove(manual = false)
            }
        }
    }

    fun toggleCustomMoveForEngine() {
        val snap = state._snapshot.value
        if (state._customMoveForEngine.value) {
            state._customMoveForEngine.value = false
            state._selectedSq.value = -1
            state._legalFromSelected.value = emptyList()
            if (state.shouldAutoPlayEngineTurn(snap)) {
                review.maybeRequestOpponentMove(manual = false)
            }
            return
        }
        if (!snap.hasEngineSide || snap.gameOver || snap.cursor != snap.totalPlies) return
        val canUndoPrevCpu = !snap.isEngineTurn && state.lastMoverIsEngine(snap)
        if (!snap.isEngineTurn && !canUndoPrevCpu) return

        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state.clearOverlays()
        state._opponentError.value = null
        state._engineThinking.value = false
        state._customMoveForEngine.value = true
        NativeBridge.nativeCancelActiveWork()

        if (canUndoPrevCpu) {
            scope.launch(runtime.stateDispatcher) {
                BridgeParser.parseSnapshot(NativeBridge.nativeUndo())?.let { undone ->
                    state.applySnapshot(undone)
                    state.persistCurrentGameLocked()
                    state.refreshSavedGamesLocked()
                    state.refreshAllLegalMovesLocked()
                    val sideName = if (undone.stm == 0) "White" else "Black"
                    state._toast.value = "Custom move: play for $sideName"
                } ?: run {
                    state._customMoveForEngine.value = false
                }
            }
        } else {
            scope.launch(runtime.stateDispatcher) {
                state.refreshAllLegalMovesLocked()
                val sideName = if (snap.stm == 0) "White" else "Black"
                state._toast.value = "Custom move: play for $sideName"
            }
        }
    }

    fun setEngineDelayMs(delayMs: Int) {
        val clamped = delayMs.coerceIn(100, 15000)
        state._engineDelayMs.value = clamped
        updateSettings { it.copy(oppMs = clamped, cvcDelayMs = clamped) }
    }

    fun cycleEngineDelayMs() {
        val list = CoachSettings.allowedCvcDelays
        val next = list.firstOrNull { it > state._engineDelayMs.value } ?: list.first()
        setEngineDelayMs(next)
    }

    fun updateActiveControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean = state._safetyNetEnabled.value,
    ) {
        val isCvC = whiteIsEngine && blackIsEngine
        val singleHuman = whiteIsEngine != blackIsEngine
        val wElo = whiteElo.coerceIn(800, 3190)
        val bElo = blackElo.coerceIn(800, 3190)

        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state._safetyNetEnabled.value = singleHuman && safetyNet
        state._opponentError.value = null
        state._engineThinking.value = false
        state.clearOverlays()
        updateSettings {
            it.copy(
                whiteElo = wElo,
                blackElo = bElo,
                whiteLimitStrength = whiteLimitStrength,
                blackLimitStrength = blackLimitStrength,
                oppElo = if (singleHuman) (if (whiteIsEngine) wElo else bElo) else it.oppElo,
                limitStrength = if (singleHuman) (if (whiteIsEngine) whiteLimitStrength else blackLimitStrength) else it.limitStrength,
            )
        }

        val modeLabel = when {
            isCvC -> "CPU vs CPU"
            whiteIsEngine -> "Black vs CPU"
            blackIsEngine -> "White vs CPU"
            else -> "Player vs Player"
        }

        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val snap = BridgeParser.parseSnapshot(
                NativeBridge.nativeConfigureControllers(
                    whiteIsEngine, blackIsEngine,
                    wElo, bElo,
                    whiteLimitStrength, blackLimitStrength,
                )
            )
            if (snap != null) {
                state.applySnapshot(snap)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                state._toast.value = "Mode: $modeLabel"
                if (state.shouldAutoPlayEngineTurn(snap)) {
                    review.maybeRequestOpponentMove(manual = false)
                }
            }
        }
    }

    fun triggerManualEngineMove() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state._opponentError.value = null
        review.maybeRequestOpponentMove(manual = true)
    }

    fun openSavedGame(id: String) {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state._showGamesSheet.value = false
        state._tab.value = AppTab.PLAY
        state.clearOverlays()
        state._opponentError.value = null
        state._summary.value = null
        state._askHistory.value = emptyList()
        state._reviewProgress.value = null
        state._engineThinking.value = false
        state._playPanelTab.value = PlayPanelTab.COACH

        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val (rec, err) = gameStore.loadGame(id)
            if (err != null) state._toast.value = err
            if (rec == null) {
                state.refreshSavedGamesLocked()
                return@launch
            }
            val snapJson = runtime.restoreGameJson(rec)
            val snap = BridgeParser.parseSnapshot(snapJson)
            if (snap != null) {
                state.applySnapshot(snap)
                state.refreshAllLegalMovesLocked()
                if (state.shouldAutoPlayEngineTurn(snap)) {
                    review.maybeRequestOpponentMove(manual = false)
                }
            }
        }
    }

    fun deleteSavedGame(id: String) {
        scope.launch(runtime.stateDispatcher) {
            val deletingActive = (state._snapshot.value.gameId == id)
            if (deletingActive) {
                NativeBridge.nativeCancelActiveWork()
            }
            gameStore.deleteGame(id)
            val list = gameStore.listGames().games
            state._savedGames.value = list
            if (deletingActive) {
                state.clearOverlays()
                state._summary.value = null
                state._askHistory.value = emptyList()
                state._reviewProgress.value = null
                state._engineThinking.value = false
                state._opponentError.value = null
                val next = list.firstOrNull()
                val snapJson = if (next != null) {
                    runtime.restoreGameJson(next)
                } else {
                    NativeBridge.nativeNewGame(runtime.newUuid(), "Analysis", false, 0, state._settings.value.oppElo, false, false)
                }
                BridgeParser.parseSnapshot(snapJson)?.let {
                    state.applySnapshot(it)
                    if (next == null) {
                        state.persistCurrentGameLocked()
                        state.refreshSavedGamesLocked()
                    }
                    state.refreshAllLegalMovesLocked()
                }
            }
        }
    }

    // Task 17: Play from here (from reviewed position, excluded from progress)
    fun playFromHere() {
        val snap = state._snapshot.value
        val userColor = when {
            snap.mode == "play" -> snap.human
            snap.analyseAs == 0 || snap.analyseAs == 1 -> snap.analyseAs
            else -> snap.stm
        }
        val fen = snap.fen
        val elo = state._settings.value.oppElo
        val baseTitle = snap.gameTitle.removeSuffix(" (variation)")
        val title = "$baseTitle · from move ${((snap.cursor) / 2) + 1}"
        val id = runtime.newUuid()

        state.clearOverlays()
        state._opponentError.value = null
        state._summary.value = null
        state._askHistory.value = emptyList()
        state._reviewProgress.value = null
        state._engineThinking.value = false
        state._safetyNetEnabled.value = false
        state._playPanelTab.value = PlayPanelTab.COACH

        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val res = NativeBridge.nativeStartFromPosition(id, title, fen, userColor, elo, false, true)
            val parsed = BridgeParser.parseSnapshot(res)
            if (parsed != null) {
                state.applySnapshot(parsed)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                if (state.shouldAutoPlayEngineTurn(parsed)) {
                    review.maybeRequestOpponentMove(manual = false)
                }
            } else {
                state._toast.value = "Could not start from this position."
            }
        }
    }

    fun dismissCoachOverlay() {
        state._hint.value = null
        state._posAnalysis.value = null
        state._threatsHtml.value = null
    }



    // ---- Instant legality checks for unified ChessBoardCanvas (Task 6)
    fun canStartDragOnBoard(sq: Int): Boolean {
        val snap = state._snapshot.value
        if (snap.previewing || state._pendingConfirmMove.value != null || state._pendingSafetyWarning.value != null) return false
        val customOverride = state._customMoveForEngine.value && snap.isEngineTurn && !snap.gameOver && snap.cursor == snap.totalPlies
        if (snap.isCvC && !customOverride) return false
        val pc = snap.board.getOrNull(sq) ?: return false
        if (pc == '.') return false
        if (customOverride) return isPieceColor(pc, snap.stm)
        return if (snap.hasEngineSide) {
            !snap.gameOver &&
                snap.cursor == snap.totalPlies &&
                !snap.isEngineTurn &&
                isPieceColor(pc, snap.stm) &&
                !state._engineThinking.value
        } else {
            isPieceColor(pc, snap.stm)
        }
    }

    fun isMoveLegalOnBoard(from: Int, to: Int): Boolean {
        val snap = state._snapshot.value
        if (snap.previewing || state._pendingConfirmMove.value != null || state._pendingSafetyWarning.value != null) return false
        val customOverride = state._customMoveForEngine.value && snap.isEngineTurn && !snap.gameOver && snap.cursor == snap.totalPlies
        if (snap.isCvC && !customOverride) return false
        if (snap.hasEngineSide && !customOverride) {
            if (snap.gameOver || snap.cursor != snap.totalPlies || snap.isEngineTurn || state._engineThinking.value) {
                return false
            }
        }
        return state._allLegalMoves.value.any { it.from == from && it.to == to }
    }

    fun onSquareTap(sq: Int) {
        val snap = state._snapshot.value
        if (snap.previewing || state._pendingConfirmMove.value != null || state._pendingSafetyWarning.value != null) return
        val curSel = state._selectedSq.value
        if (curSel >= 0 && sq != curSel) {
            val matching = state._allLegalMoves.value.filter { it.from == curSel && it.to == sq }
            if (matching.isNotEmpty()) {
                if (matching.size > 1) {
                    state._pendingPromo.value = curSel to sq
                } else {
                    handleLegalUserMove(curSel, sq, null, matching.first().uci)
                }
                return
            }
        }
        val pc = snap.board.getOrNull(sq) ?: '.'
        if (pc == '.') {
            state._selectedSq.value = -1
            state._legalFromSelected.value = emptyList()
            return
        }
        if (!canStartDragOnBoard(sq)) {
            if (curSel < 0) {
                state._selectedSq.value = -1
                state._legalFromSelected.value = emptyList()
            }
            return
        }
        state._selectedSq.value = sq
        state._legalFromSelected.value = state._allLegalMoves.value.filter { it.from == sq }
    }

    fun onDragMove(from: Int, to: Int) {
        val snap = state._snapshot.value
        if (snap.previewing || state._pendingConfirmMove.value != null || state._pendingSafetyWarning.value != null) return
        val matching = state._allLegalMoves.value.filter { it.from == from && it.to == to }
        if (matching.isEmpty()) return
        if (matching.size > 1) {
            state._pendingPromo.value = from to to
        } else {
            handleLegalUserMove(from, to, null, matching.first().uci)
        }
    }

    fun submitPromotion(promoChar: Char) {
        val pair = state._pendingPromo.value ?: return
        state._pendingPromo.value = null
        val uci = sqToUci(pair.first) + sqToUci(pair.second) + promoChar.lowercaseChar()
        handleLegalUserMove(pair.first, pair.second, promoChar.lowercaseChar(), uci)
    }

    fun cancelPromotion() {
        state._pendingPromo.value = null
    }

    // Task 19 & 20 flow:
    // Promotion picker -> Confirm move (Play mode only) -> Safety net (Play mode only) -> Apply move!
    private fun handleLegalUserMove(from: Int, to: Int, promoChar: Char?, uci: String) {
        val snap = state._snapshot.value
        state._selectedSq.value = -1
        state._legalFromSelected.value = emptyList()
        val customOverride = state._customMoveForEngine.value && snap.isEngineTurn
        if (!customOverride && snap.whiteIsEngine != snap.blackIsEngine && state._settings.value.confirmMove) {
            state._pendingConfirmMove.value = PendingConfirmMove(
                from = from,
                to = to,
                promoChar = promoChar,
                uci = uci,
                prevFen = snap.fen,
            )
            return
        }
        checkSafetyOrSubmit(snap.fen, uci)
    }

    fun confirmPendingMove() {
        val pm = state._pendingConfirmMove.value ?: return
        state._pendingConfirmMove.value = null
        checkSafetyOrSubmit(pm.prevFen, pm.uci)
    }

    fun cancelPendingMove() {
        state._pendingConfirmMove.value = null
    }

    private fun checkSafetyOrSubmit(prevFen: String, uci: String) {
        val snap = state._snapshot.value
        val customOverride = state._customMoveForEngine.value && snap.isEngineTurn
        if (!customOverride && snap.whiteIsEngine != snap.blackIsEngine && state._safetyNetEnabled.value) {
            scope.launch(runtime.stateDispatcher) {
                val res = runtime.safeJsonObject(NativeBridge.nativeCheckSafetyNet(prevFen, uci))
                if (res?.optBoolean("ok", false) == true && res.optBoolean("warn", false)) {
                    state._pendingSafetyWarning.value = PendingSafetyWarning(uci = uci, prevFen = prevFen)
                } else {
                    applyUserMoveOnStateThread(uci, markAssisted = false)
                }
            }
            return
        }
        scope.launch(runtime.stateDispatcher) {
            applyUserMoveOnStateThread(uci, markAssisted = false)
        }
    }

    fun takeBackSafetyMove() {
        state._pendingSafetyWarning.value = null
    }

    fun playThroughSafetyWarning() {
        val w = state._pendingSafetyWarning.value ?: return
        state._pendingSafetyWarning.value = null
        scope.launch(runtime.stateDispatcher) {
            applyUserMoveOnStateThread(w.uci, markAssisted = true)
        }
    }

    private fun applyUserMoveOnStateThread(uci: String, markAssisted: Boolean) {
        state._hint.value = null
        state._posAnalysis.value = null
        state._threatsHtml.value = null
        state._opponentError.value = null

        val prevInVariation = state._snapshot.value.inVariation
        val isCustomEngineMove = state._customMoveForEngine.value && state._snapshot.value.isEngineTurn
        val raw = NativeBridge.nativeApplyUciMove(uci, !isCustomEngineMove)
        if (isCustomEngineMove) state._customMoveForEngine.value = false

        val parsed = BridgeParser.parseSnapshot(raw) ?: return
        val finalSnap = if (markAssisted && !parsed.assisted) {
            val updatedJson = NativeBridge.nativeSetGameMeta(parsed.gameId, parsed.gameTitle, true, true)
            BridgeParser.parseSnapshot(updatedJson) ?: parsed
        } else parsed

        state.applySnapshot(finalSnap)
        state.persistCurrentGameLocked()
        state.refreshSavedGamesLocked()
        state.refreshAllLegalMovesLocked()

        if (!prevInVariation && finalSnap.inVariation) {
            state._toast.value = "Started variation — original game is safe"
        }

        val ply = (finalSnap.cursor - 1).coerceAtLeast(0)
        val sid = finalSnap.sessionId
        if (!finalSnap.inVariation && finalSnap.gameOver && finalSnap.totalPlies >= 4 && finalSnap.coachReady) {
            review.runFullReview()
        } else {
            if (finalSnap.cursor > 0 && finalSnap.coachReady) {
                review.reviewPlyOnce(sid, ply, force = !finalSnap.inVariation)
            }
            if (!finalSnap.inVariation && state.shouldAutoPlayEngineTurn(finalSnap)) {
                review.maybeRequestOpponentMove(manual = false, delayBeforeMoveMs = 0L)
            } else {
                review.maybeAutoHint(finalSnap)
            }
        }
    }

    /**
     * Queues a single-shot engine search & move review for [ply] on runtime.coachDispatcher.
     * Drains sequentially so an opponent reply arriving immediately does not cancel
     * the human move's review. Never loops continuously.
     */

    fun resign() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val snap = BridgeParser.parseSnapshot(NativeBridge.nativeResign()) ?: return@launch
            state.clearOverlays()
            state._opponentError.value = null
            state._engineThinking.value = false
            state.applySnapshot(snap)
            state.persistCurrentGameLocked()
            state.refreshSavedGamesLocked()
            state.refreshAllLegalMovesLocked()
            if (snap.totalPlies >= 4 && snap.coachReady) {
                review.runFullReview()
            }
        }
    }

    // Task 7, 12, 16, 18: Full review + populate mistake, threat, and opening repair decks

    fun undo() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        state._opponentError.value = null
        state._reviewProgress.value = null
        state._engineThinking.value = false
        synchronized(state.pendingReviewQueue) { state.pendingReviewQueue.clear() }
        state.liveEvalJob?.cancel()
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeUndo())?.let { snap ->
                state.applySnapshot(snap)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                if (snap.statusNote.isNotEmpty()) state._toast.value = snap.statusNote
                if (snap.cursor > 0) review.reviewPlyOnce(snap.sessionId, snap.cursor - 1)
                if (!snap.inVariation && state.shouldAutoPlayEngineTurn(snap)) {
                    review.maybeRequestOpponentMove(manual = false)
                } else {
                    review.maybeAutoHint(snap)
                }
            }
        }
    }

    fun goTo(ply: Int) {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeGoTo(ply))?.let {
                state.applySnapshot(it)
                state.refreshAllLegalMovesLocked()
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
                review.maybeAutoHint(it)
            }
        }
    }

    fun goToNode(nodeId: Int) {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeGoToNode(nodeId))?.let {
                state.applySnapshot(it)
                state.refreshAllLegalMovesLocked()
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
                review.maybeAutoHint(it)
            }
        }
    }

    fun returnToGame() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeReturnToGame())?.let {
                state.applySnapshot(it)
                state.refreshAllLegalMovesLocked()
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
                review.maybeAutoHint(it)
            }
        }
    }

    fun deleteVariation() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeDeleteVariation())?.let {
                state.applySnapshot(it)
                state.refreshAllLegalMovesLocked()
                if (it.statusNote.isNotEmpty()) state._toast.value = it.statusNote
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
                review.maybeAutoHint(it)
            }
        }
    }

    fun stepBack() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepBack())?.let {
                state.applySnapshot(it)
                state.refreshAllLegalMovesLocked()
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
            }
        }
    }

    fun stepFwd() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state.clearOverlays()
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepFwd())?.let {
                state.applySnapshot(it)
                state.refreshAllLegalMovesLocked()
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
                review.maybeAutoHint(it)
            }
        }
    }

    fun flipBoard() {
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeFlip())?.let(state::applySnapshot)
        }
    }

    fun toggleBestArrow() {
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeToggleBestArrow())?.let(state::applySnapshot)
        }
    }

    fun startPreview(kind: String, ply: Int, altIndex: Int = 0, stepIdx: Int = 0) {
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStartPreview(kind, ply, altIndex, stepIdx))?.let(state::applySnapshot)
        }
    }

    fun startPreviewLine(fen: String, ucis: List<String>, stepIdx: Int = 0) {
        if (ucis.isEmpty()) return
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(
                NativeBridge.nativeStartPreviewLine(fen, ucis.toTypedArray(), stepIdx)
            )?.let(state::applySnapshot)
        }
    }

    fun stepPreview(delta: Int) {
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepPreview(delta))?.let(state::applySnapshot)
        }
    }

    fun endPreview() {
        scope.launch(runtime.stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeEndPreview())?.let(state::applySnapshot)
        }
    }

}
