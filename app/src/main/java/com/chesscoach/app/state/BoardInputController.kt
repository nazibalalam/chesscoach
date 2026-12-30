package com.chesscoach.app.state

import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.sqToUci
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Manages board tap/drag input, promotions, confirm move, safety net, variations, navigation & previews. */
class BoardInputController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val engine: EngineLifecycleController,
    private val review: ReviewAnalysisController,
) {
    val selectedSq: StateFlow<Int> = state.selectedSq
    val legalFromSelected: StateFlow<List<LegalMoveDto>> = state.legalFromSelected
    val pendingPromo: StateFlow<Pair<Int, Int>?> = state.pendingPromo
    val pendingConfirmMove: StateFlow<PendingConfirmMove?> = state.pendingConfirmMove
    val pendingSafetyWarning: StateFlow<PendingSafetyWarning?> = state.pendingSafetyWarning

    fun dismissCoachOverlay() {
        state._hint.value = null
        state._posAnalysis.value = null
        state._threatsHtml.value = null
    }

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
                if (ReviewBridge.checkSafetyNet(prevFen, uci).warn) {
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
        val res = GameBridge.applyUciMove(uci, !isCustomEngineMove)
        if (isCustomEngineMove) state._customMoveForEngine.value = false

        val parsed = res.getOrNull() ?: return
        val finalSnap = if (markAssisted && !parsed.assisted) {
            GameBridge.setGameMeta(parsed.gameId, parsed.gameTitle, true, true) ?: parsed
        } else parsed

        val prevSnap = state._snapshot.value
        val branchChanged = state.branchKeyFor(finalSnap) != state.branchKeyFor(prevSnap) ||
            state.lineHashFor(finalSnap) != state.lineHashFor(prevSnap)
        if (branchChanged) {
            state.hydrateSavedReviewForCurrentBranch(finalSnap)
        } else {
            state.applySnapshot(finalSnap)
        }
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
                engine.maybeRequestOpponentMove(manual = false, delayBeforeMoveMs = 0L)
            } else {
                review.maybeAutoHint(finalSnap)
            }
        }
    }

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
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            GameBridge.undo()?.let { snap ->
                state.applySnapshot(snap)
                state.persistCurrentGameLocked()
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
                if (snap.statusNote.isNotEmpty()) state._toast.value = snap.statusNote
                if (snap.cursor > 0) review.reviewPlyOnce(snap.sessionId, snap.cursor - 1)
                if (!snap.inVariation && state.shouldAutoPlayEngineTurn(snap)) {
                    engine.maybeRequestOpponentMove(manual = false)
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
            GameBridge.goTo(ply)?.let {
                applyNavSnapshot(it)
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
            GameBridge.goToNode(nodeId)?.let {
                applyNavSnapshot(it)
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
            GameBridge.returnToGame()?.let {
                applyNavSnapshot(it)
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
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            GameBridge.deleteVariation()?.let {
                applyNavSnapshot(it)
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
            GameBridge.stepBack()?.let {
                applyNavSnapshot(it)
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
            GameBridge.stepFwd()?.let {
                applyNavSnapshot(it)
                if (it.cursor > 0) review.reviewPlyOnce(it.sessionId, it.cursor - 1)
                review.maybeAutoHint(it)
            }
        }
    }

    private fun applyNavSnapshot(next: com.chesscoach.app.nativebridge.SessionSnapshot) {
        val prev = state._snapshot.value
        val branchChanged = state.branchKeyFor(next) != state.branchKeyFor(prev) ||
            state.lineHashFor(next) != state.lineHashFor(prev)
        if (branchChanged) {
            if (state.reviewSessionId == next.sessionId) {
                state.reviewSessionId = -1
                state._reviewProgress.value = null
            }
            state.hydrateSavedReviewForCurrentBranch(next)
        } else {
            state.applySnapshot(next)
        }
        state.refreshAllLegalMovesLocked()
    }

    fun flipBoard() {
        scope.launch(runtime.stateDispatcher) {
            GameBridge.flip()?.let(state::applySnapshot)
        }
    }

    fun toggleBestArrow() {
        scope.launch(runtime.stateDispatcher) {
            GameBridge.toggleBestArrow()?.let(state::applySnapshot)
        }
    }

    fun startPreview(kind: String, ply: Int, altIndex: Int = 0, stepIdx: Int = 0) {
        scope.launch(runtime.stateDispatcher) {
            GameBridge.startPreview(kind, ply, altIndex, stepIdx)?.let(state::applySnapshot)
        }
    }

    fun startPreviewLine(fen: String, ucis: List<String>, stepIdx: Int = 0) {
        if (ucis.isEmpty()) return
        scope.launch(runtime.stateDispatcher) {
            GameBridge.startPreviewLine(fen, ucis, stepIdx)?.let(state::applySnapshot)
        }
    }

    fun stepPreview(delta: Int) {
        scope.launch(runtime.stateDispatcher) {
            GameBridge.stepPreview(delta)?.let(state::applySnapshot)
        }
    }

    fun endPreview() {
        scope.launch(runtime.stateDispatcher) {
            GameBridge.endPreview()?.let(state::applySnapshot)
        }
    }
}
