package com.chesscoach.app.state

import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.BridgeOutcome
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.TrainBridge
import com.chesscoach.app.ui.components.isFlaggedCls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manages live ply evals, full game reviews, post-review drill harvesting, hints, threats & analysis. */
class ReviewAnalysisController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val drillStore: DrillDeckStore,
    private val progress: ProgressController,
) {
    val liveEvaluating: StateFlow<Boolean> = state.liveEvaluating
    val reviewProgress: StateFlow<Pair<Int, Int>?> = state.reviewProgress
    val hint: StateFlow<HintDto?> = state.hint
    val posAnalysis: StateFlow<PosAnalysisDto?> = state.posAnalysis
    val threatsHtml: StateFlow<String?> = state.threatsHtml
    val summary: StateFlow<GameSummaryDto?> = state.summary

    /** Queues a single-shot engine review for [ply] on coachDispatcher without interrupting opponent turns. */
    fun reviewPlyOnce(sid: Int, ply: Int, force: Boolean = false) {
        val snap = state._snapshot.value
        if (!snap.coachReady || ply !in 0 until snap.totalPlies) return
        if (state.reviewSessionId == sid) return
        if (!force && snap.moves.getOrNull(ply)?.reviewed == true) return
        synchronized(state.pendingReviewQueue) {
            state.pendingReviewQueue.removeAll { it.first != sid }
            val existing = state.pendingReviewQueue.indexOfFirst { it.first == sid && it.second == ply }
            if (existing >= 0) {
                if (force) {
                    val prev = state.pendingReviewQueue.elementAt(existing)
                    if (!prev.third) {
                        state.pendingReviewQueue.removeAt(existing)
                        state.pendingReviewQueue.addLast(Triple(sid, ply, true))
                    }
                }
            } else {
                state.pendingReviewQueue.addLast(Triple(sid, ply, force))
            }
            if (state.liveEvalJob?.isActive == true) return
            state.liveEvalJob = scope.launch(runtime.coachDispatcher) {
                state._liveEvaluating.value = true
                try {
                    while (true) {
                        val next = synchronized(state.pendingReviewQueue) {
                            if (state.pendingReviewQueue.isEmpty()) {
                                state.liveEvalJob = null
                                null
                            } else state.pendingReviewQueue.removeFirst()
                        } ?: break
                        val (qSid, qPly, qForce) = next
                        if (!state.isCurrentSession(qSid) || state.reviewSessionId == qSid) continue
                        val curSnap = state._snapshot.value
                        if (qPly !in 0 until curSnap.totalPlies) continue
                        if (!qForce && curSnap.moves.getOrNull(qPly)?.reviewed == true) continue
                        val rs = ReviewBridge.reviewPly(qSid, qPly)
                        if (rs != null && state.isCurrentSession(qSid)) {
                            state.applySnapshot(rs)
                            withContext(runtime.stateDispatcher) { state.persistCurrentGameLocked() }
                        }
                    }
                } finally {
                    synchronized(state.pendingReviewQueue) {
                        if (state.liveEvalJob === coroutineContext[Job]) {
                            state.liveEvalJob = null
                        }
                    }
                    state._liveEvaluating.value = false
                }
            }
        }
    }

    fun runFullReview() {
        val snap = state._snapshot.value
        if (snap.totalPlies == 0) {
            state._toast.value = "Play some moves or load a PGN first."
            return
        }
        if (!snap.coachReady) {
            state._toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val excluded = snap.excludedFromProgress || snap.assisted
        state.clearOverlays()
        synchronized(state.pendingReviewQueue) { state.pendingReviewQueue.clear() }
        state.reviewSessionId = sid
        state._reviewProgress.value = 0 to snap.totalPlies
        scope.launch(runtime.coachDispatcher) {
            val outcome = ReviewBridge.runFullReview(sid)
            if (state.reviewSessionId == sid) {
                state.reviewSessionId = -1
                state._reviewProgress.value = null
            }
            when (outcome) {
                is BridgeOutcome.Ok -> {
                    val reviewed = outcome.value
                    if (state.isCurrentSession(sid)) {
                        withContext(runtime.stateDispatcher) {
                            state.applySnapshot(reviewed)
                            state._summary.value = ReviewBridge.getSummary()
                            state._playPanelTab.value = PlayPanelTab.SUMMARY
                            state.refreshAllLegalMovesLocked()
                            if (!excluded) {
                                harvestPostReviewDrillsLocked(reviewed)
                            }
                        }
                        progress.refreshProgress()
                    }
                }
                BridgeOutcome.Cancelled, BridgeOutcome.Skipped -> Unit
                is BridgeOutcome.Err -> {
                    if (state.isCurrentSession(sid)) {
                        state._toast.value = "Review error: ${outcome.message}"
                    }
                }
            }
        }
    }

    private fun harvestPostReviewDrillsLocked(snap: SessionSnapshot) {
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs

        // 1. Mistake deck
        val mistakePuzzles = TrainBridge.mistakePuzzles()
        if (mistakePuzzles.isNotEmpty()) {
            val newMistakes = mistakePuzzles.map { p ->
                MistakeDrillItem(
                    id = MistakeDrillItem.makeId(p.fen, p.sol),
                    gameId = snap.gameId,
                    fen = p.fen,
                    sol = p.sol,
                    accepted = p.accepted,
                    themes = p.themes,
                    themeLabels = p.themeLabels,
                    title = p.title,
                    note = p.note,
                    explanation = p.explanation.joinToString("\n"),
                    rating = p.rating,
                    stage = 0,
                    dueAtMs = System.currentTimeMillis() + 86_400_000L,
                )
            }
            drillStore.addMistakes(newMistakes)
        }

        // 2. Spot the threat deck
        val newThreats = mutableListOf<ThreatDrillItem>()
        for (m in snap.moves) {
            if (!m.reviewed || !isFlaggedCls(m.cls) || m.theme != "ignored_threat") continue
            if (userSide >= 0 && m.stm != userSide) continue
            if (m.beforeFen.isBlank()) continue
            val td = ReviewBridge.threatsAgainst(m.beforeFen, m.stm) ?: continue
            if (td.kind == "none" || td.threats.isEmpty()) continue
            newThreats += ThreatDrillItem(
                id = ThreatDrillItem.makeId(m.beforeFen, m.stm),
                gameId = snap.gameId,
                fen = m.beforeFen,
                victimColor = m.stm,
                stage = 0,
                dueAtMs = System.currentTimeMillis() + 86_400_000L,
            )
        }
        if (newThreats.isNotEmpty()) drillStore.addThreats(newThreats)

        // 3. Opening repair deck
        val newOpenings = mutableListOf<OpeningDrillItem>()
        for (i in snap.moves.indices) {
            val m = snap.moves[i]
            if (!m.reviewed || !isFlaggedCls(m.cls) || !m.leftBook || m.theoryMoves.isEmpty()) continue
            if (userSide >= 0 && m.stm != userSide) continue
            val replay = snap.moves.take(i).map { it.uci }
            newOpenings += OpeningDrillItem(
                id = OpeningDrillItem.makeId(snap.startFen, replay, m.theoryMoves),
                gameId = snap.gameId,
                startFen = snap.startFen,
                replayUciMoves = replay,
                departurePly = i,
                userColor = m.stm,
                theoryMoves = m.theoryMoves,
                playedSan = m.san,
                stage = 0,
                dueAtMs = System.currentTimeMillis() + 86_400_000L,
            )
        }
        if (newOpenings.isNotEmpty()) drillStore.addOpenings(newOpenings)

        val (updated, _) = drillStore.load()
        state._drills.value = updated
    }

    fun requestHint() {
        val snap = state._snapshot.value
        if (!snap.coachReady) {
            state._toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val expectedFen = snap.fen
        state._posAnalysis.value = null
        state._threatsHtml.value = null
        state._playPanelTab.value = PlayPanelTab.COACH
        scope.launch(runtime.coachDispatcher) {
            val res = ReviewBridge.getHint(sid).getOrNull() ?: return@launch
            if (!state.isCurrentSession(sid) || state._snapshot.value.fen != expectedFen) return@launch
            res.snapshot?.let(state::applySnapshot)
            state._hint.value = res.hint
        }
    }

    fun maybeAutoHint(snap: SessionSnapshot) {
        val st = state._settings.value
        if (!st.autoHint || !snap.coachReady) return
        if (snap.gameOver || snap.inVariation || snap.previewing) return
        if (snap.isCvC || snap.isEngineTurn || snap.cursor != snap.totalPlies) return
        if (state._engineThinking.value || state._reviewProgress.value != null) return
        if (!(snap.whiteIsEngine != snap.blackIsEngine || snap.mode == "free")) return

        val key = "${snap.sessionId}:${snap.fen}:${st.autoHintShowArrow}"
        if (state.lastAutoHintKey == key) return
        state.lastAutoHintKey = key
        val sid = snap.sessionId
        val wantArrow = st.autoHintShowArrow

        state.autoHintJob?.cancel()
        state.autoHintJob = scope.launch(runtime.coachDispatcher) {
            if (!state._settings.value.autoHint) return@launch
            var res = ReviewBridge.getHint(sid).getOrNull() ?: return@launch
            if (!state.isCurrentSession(sid) || !state._settings.value.autoHint) return@launch
            if (wantArrow && res.hint.level < 2) {
                val second = ReviewBridge.getHint(sid).getOrNull()
                if (second != null && state.isCurrentSession(sid) && state._settings.value.autoHint) {
                    res = second
                }
            }
            val latest = state._snapshot.value
            if (
                !state.isCurrentSession(sid) ||
                !state._settings.value.autoHint ||
                latest.fen != snap.fen ||
                latest.previewing ||
                latest.gameOver ||
                state._posAnalysis.value != null ||
                state._threatsHtml.value != null
            ) return@launch
            res.snapshot?.let(state::applySnapshot)
            state._hint.value = res.hint
        }
    }

    fun analyzePosition() {
        val snap = state._snapshot.value
        if (!snap.coachReady) {
            state._toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val expectedFen = snap.fen
        state._hint.value = null
        state._threatsHtml.value = null
        state._playPanelTab.value = PlayPanelTab.COACH
        scope.launch(runtime.coachDispatcher) {
            val res = ReviewBridge.analyzePosition(sid, snap.fen).getOrNull() ?: return@launch
            if (!state.isCurrentSession(sid) || state._snapshot.value.fen != expectedFen) return@launch
            val updatedSnap = res.snapshot ?: GameBridge.snapshot()
            updatedSnap?.let(state::applySnapshot)
            state._posAnalysis.value = res.analysis
        }
    }

    fun showThreats() {
        val snap = state._snapshot.value
        if (!snap.coachReady) {
            state._toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val expectedFen = snap.fen
        state._hint.value = null
        state._posAnalysis.value = null
        state._playPanelTab.value = PlayPanelTab.COACH
        state._threatsHtml.value = "Calculating threats with Stockfish…"
        scope.launch(runtime.coachDispatcher) {
            val res = ReviewBridge.getThreats().getOrNull() ?: run {
                if (state.isCurrentSession(sid) && state._snapshot.value.fen == expectedFen) {
                    state._threatsHtml.value = null
                }
                return@launch
            }
            if (!state.isCurrentSession(sid) || state._snapshot.value.fen != expectedFen || state._threatsHtml.value == null) return@launch
            res.snapshot?.let(state::applySnapshot)
            state._threatsHtml.value = res.html
        }
    }

    fun showSummaryInCoach() {
        state._playPanelTab.value = PlayPanelTab.SUMMARY
        scope.launch(runtime.stateDispatcher) {
            state._summary.value = ReviewBridge.getSummary()
        }
    }
}
