package com.chesscoach.app.state

import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.nativebridge.BridgeResult
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.SessionSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Manages active game CRUD, controller roles, CvC auto-play/delay, saved games, and resign. */
class GameLifecycleController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val gameStore: GameStore,
    private val engine: EngineLifecycleController,
    private val review: ReviewAnalysisController,
    private val updateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    val snapshot: StateFlow<SessionSnapshot> = state.snapshot
    val savedGames: StateFlow<List<SavedGameRecord>> = state.savedGames
    val autoPlayEngines: StateFlow<Boolean> = state.autoPlayEngines
    val engineDelayMs: StateFlow<Int> = state.engineDelayMs
    val customMoveForEngine: StateFlow<Boolean> = state.customMoveForEngine
    val safetyNetEnabled: StateFlow<Boolean> = state.safetyNetEnabled

    fun setSafetyNetEnabled(enabled: Boolean) {
        state._safetyNetEnabled.value = enabled
    }

    fun newGame(playMode: Boolean, humanColor: Int, safetyNet: Boolean = state._safetyNetEnabled.value) {
        val s = state._settings.value
        newGameWithControllers(
            whiteIsEngine = playMode && humanColor == 1,
            blackIsEngine = playMode && humanColor == 0,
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
        state.reviewSessionId = -1
        state.clearActiveReviewCache()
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

        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val snap = GameBridge.newGameWithControllers(
                id, title,
                whiteIsEngine, blackIsEngine,
                wElo, bElo,
                whiteLimitStrength, blackLimitStrength,
                false, isCvC || !singleHuman,
            )
            if (snap != null) {
                state.applySnapshot(snap)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                if (anyEngine && state.shouldAutoPlayEngineTurn(snap)) {
                    engine.maybeRequestOpponentMove(manual = false)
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
                engine.maybeRequestOpponentMove(manual = false)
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
                engine.maybeRequestOpponentMove(manual = false)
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
        EngineBridge.cancelActiveWork()

        if (canUndoPrevCpu) {
            scope.launch(runtime.stateDispatcher) {
                GameBridge.undo()?.let { undone ->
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

        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val snap = GameBridge.configureControllers(
                whiteIsEngine, blackIsEngine,
                wElo, bElo,
                whiteLimitStrength, blackLimitStrength,
            )
            if (snap != null) {
                state.applySnapshot(snap)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                state._toast.value = "Mode: $modeLabel"
                if (state.shouldAutoPlayEngineTurn(snap)) {
                    engine.maybeRequestOpponentMove(manual = false)
                }
            }
        }
    }

    fun triggerManualEngineMove() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        state._customMoveForEngine.value = false
        state._opponentError.value = null
        engine.maybeRequestOpponentMove(manual = true)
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
        state.reviewSessionId = -1
        state.clearActiveReviewCache()
        state._reviewProgress.value = null
        state._engineThinking.value = false
        state._playPanelTab.value = PlayPanelTab.COACH

        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val (rec, err) = gameStore.loadGame(id)
            if (err != null) state._toast.value = err
            if (rec == null) {
                state.refreshSavedGamesLocked()
                return@launch
            }
            val snap = GameBridge.restoreGame(rec.toGameExportDto())
            if (snap != null) {
                state.hydrateSavedReviewForCurrentBranch(snap)
                state.refreshAllLegalMovesLocked()
                if (state.shouldAutoPlayEngineTurn(snap)) {
                    engine.maybeRequestOpponentMove(manual = false)
                }
            }
        }
    }

    fun deleteSavedGame(id: String) {
        scope.launch(runtime.stateDispatcher) {
            val deletingActive = (state._snapshot.value.gameId == id)
            if (deletingActive) EngineBridge.cancelActiveWork()
            gameStore.deleteGame(id)
            state.reviewCacheStore.deleteGameReviews(id)
            val list = gameStore.listGames().games
            state._savedGames.value = list
            if (deletingActive) {
                state.clearOverlays()
                state._summary.value = null
                state._askHistory.value = emptyList()
                state.reviewSessionId = -1
                state.clearActiveReviewCache()
                state._reviewProgress.value = null
                state._engineThinking.value = false
                state._opponentError.value = null
                val next = list.firstOrNull()
                val snap = if (next != null) {
                    GameBridge.restoreGame(next.toGameExportDto())
                } else {
                    GameBridge.newGame(runtime.newUuid(), "Analysis", false, 0, state._settings.value.oppElo, false, false)
                }
                snap?.let {
                    state.hydrateSavedReviewForCurrentBranch(it)
                    if (next == null) {
                        state.persistCurrentGameLocked()
                        state.refreshSavedGamesLocked()
                    }
                    state.refreshAllLegalMovesLocked()
                }
            }
        }
    }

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
        val title = "$baseTitle · from move ${(snap.cursor / 2) + 1}"
        val id = runtime.newUuid()

        state.clearOverlays()
        state._opponentError.value = null
        state._summary.value = null
        state._askHistory.value = emptyList()
        state.reviewSessionId = -1
        state.clearActiveReviewCache()
        state._reviewProgress.value = null
        state._engineThinking.value = false
        state._safetyNetEnabled.value = false
        state._playPanelTab.value = PlayPanelTab.COACH

        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = GameBridge.startFromPosition(id, title, fen, userColor, elo, false, true)) {
                is BridgeResult.Ok -> {
                    val parsed = res.value
                    state.applySnapshot(parsed)
                    state.persistCurrentGameLocked()
                    state.refreshSavedGamesLocked()
                    state.refreshAllLegalMovesLocked()
                    if (state.shouldAutoPlayEngineTurn(parsed)) {
                        engine.maybeRequestOpponentMove(manual = false)
                    }
                }
                is BridgeResult.Err -> {
                    state._toast.value = "Could not start from this position."
                }
            }
        }
    }

    fun resign() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val snap = GameBridge.resign() ?: return@launch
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
}
