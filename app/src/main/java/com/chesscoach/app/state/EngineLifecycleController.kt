package com.chesscoach.app.state

import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.nativebridge.BridgeOutcome
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.ProgressBridge
import com.chesscoach.app.nativebridge.ReviewBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Manages Stockfish engine startup, pause/resume lifecycle, restarts, and opponent turn loop. */
class EngineLifecycleController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val settingsStore: SettingsStore,
    private val review: ReviewAnalysisController,
) {
    val engineError: StateFlow<String?> = state.engineError
    val opponentError: StateFlow<String?> = state.opponentError
    val engineName: StateFlow<String> = state.engineName
    val engineThinking: StateFlow<Boolean> = state.engineThinking

    fun startEngines() {
        scope.launch(runtime.coachDispatcher) {
            if (!File(runtime.stockfishPath).exists()) {
                state._engineError.value = "Chess engine is unavailable on this device. Please reinstall the app or tap Retry."
                return@launch
            }
            val res = EngineBridge.start(runtime.stockfishPath)
            state._engineName.value = res.engineName
            state._engineError.value = if (res.ok) null else res.error
            withContext(runtime.stateDispatcher) {
                GameBridge.snapshot()?.let(state::applySnapshot)
            }
            if (res.ok) {
                if (state.reviewInterruptedByPause) {
                    state.reviewInterruptedByPause = false
                    review.runFullReview()
                } else {
                    maybeRequestOpponentMove()
                }
            }
        }
    }

    fun onAppBackgrounded() {
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        if (state._reviewProgress.value != null) {
            state.reviewInterruptedByPause = true
        }
        scope.launch(runtime.stateDispatcher) {
            state.persistCurrentGameLocked()
            ProgressBridge.save()
        }
    }

    fun onAppResumed() {
        scope.launch(runtime.stateDispatcher) {
            val st = EngineBridge.status() ?: return@launch
            if (!st.coachReady || !st.oppReady) {
                if (File(runtime.stockfishPath).exists()) startEngines()
            } else if (state.reviewInterruptedByPause) {
                state.reviewInterruptedByPause = false
                review.runFullReview()
            } else {
                maybeRequestOpponentMove()
            }
        }
    }

    fun applyAndRestartEngines() {
        scope.launch {
            val current = settingsStore.current()
            state._settings.value = current
            withContext(runtime.stateDispatcher) {
                GameBridge.setSettings(
                    current.depth, current.oppElo,
                    current.liveCoaching, current.showArrows, current.explainTerms,
                    current.multiPv, current.searchTimeMs, current.oppMs,
                    current.threads, current.hashMb, current.limitStrength,
                )
                GameBridge.setLevel(current.level)
            }
            startEngines()
        }
    }

    fun maybeRequestOpponentMove(manual: Boolean = false, delayBeforeMoveMs: Long = 0L) {
        val snap = state._snapshot.value
        if (!snap.isEngineTurn || snap.gameOver || snap.cursor != snap.totalPlies) return
        if (!snap.oppReady || state._engineThinking.value) return
        if (!manual && !state.shouldAutoPlayEngineTurn(snap)) return
        val sid = snap.sessionId
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null

        if (delayBeforeMoveMs > 0L && !manual) {
            state.pendingCvCDelayJob = scope.launch {
                delay(delayBeforeMoveMs)
                state.pendingCvCDelayJob = null
                val latest = state._snapshot.value
                if (state.isCurrentSession(sid) && state.shouldAutoPlayEngineTurn(latest) && !state._engineThinking.value) {
                    launchOpponentMove(sid)
                }
            }
            return
        }
        launchOpponentMove(sid)
    }

    private fun launchOpponentMove(sid: Int) {
        val snap = state._snapshot.value
        if (!snap.isEngineTurn || !snap.oppReady || state._engineThinking.value || !state.isCurrentSession(sid)) return
        state._opponentError.value = null
        state._engineThinking.value = true
        scope.launch(runtime.oppDispatcher) {
            val outcome = ReviewBridge.requestOpponentMove(sid)
            state._engineThinking.value = false
            when (outcome) {
                is BridgeOutcome.Ok -> {
                    val updated = outcome.value
                    if (state.isCurrentSession(sid) && !state._customMoveForEngine.value) {
                        withContext(runtime.stateDispatcher) {
                            state.applySnapshot(updated)
                            state.persistCurrentGameLocked()
                            state.refreshSavedGamesLocked()
                            state.refreshAllLegalMovesLocked()
                        }
                        if (updated.gameOver && updated.totalPlies >= 4 && updated.coachReady) {
                            review.runFullReview()
                        } else {
                            if (updated.totalPlies > 0 && updated.coachReady) {
                                review.reviewPlyOnce(sid, updated.totalPlies - 1, force = true)
                            }
                            if (state.shouldAutoPlayEngineTurn(updated)) {
                                maybeRequestOpponentMove(manual = false, delayBeforeMoveMs = 0L)
                            } else {
                                review.maybeAutoHint(updated)
                            }
                        }
                    }
                }
                BridgeOutcome.Cancelled, BridgeOutcome.Skipped -> Unit
                is BridgeOutcome.Err -> {
                    if (state.isCurrentSession(sid)) {
                        state._opponentError.value = outcome.message
                    }
                }
            }
        }
    }

    fun retryOpponentMove() {
        state._opponentError.value = null
        maybeRequestOpponentMove(manual = true)
    }
}
