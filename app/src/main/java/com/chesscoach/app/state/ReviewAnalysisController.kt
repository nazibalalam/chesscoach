package com.chesscoach.app.state

import com.chesscoach.app.data.BranchReviewCache
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.ProgressBridge
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.ReviewCacheCodec
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.TrainBridge
import com.chesscoach.app.ui.components.isFlaggedCls
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manages live ply evals, streaming full game reviews, saved branch caching, drill harvesting, hints, threats & analysis. */
class ReviewAnalysisController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val drillStore: DrillDeckStore,
    private val progress: ProgressController,
) {
    val liveEvaluating: StateFlow<Boolean> = state.liveEvaluating
    val reviewProgress: StateFlow<Pair<Int, Int>?> = state.reviewProgress
    val reviewSettingsMismatch: StateFlow<String?> = state.reviewSettingsMismatch
    val hint: StateFlow<HintDto?> = state.hint
    val posAnalysis: StateFlow<PosAnalysisDto?> = state.posAnalysis
    val threatsHtml: StateFlow<String?> = state.threatsHtml
    val summary: StateFlow<GameSummaryDto?> = state.summary

    fun dismissReviewMismatch() {
        state.dismissReviewMismatch()
    }

    fun reReviewGame() {
        runFullReview(force = true)
    }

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

    /**
     * Streams a full review ply-by-ply so finished early moves and a live running summary
     * appear immediately while the rest of the game analyzes. Preserves the user's current
     * board position (does not force a jump to ply 0) and saves progress per branch ("main"
     * or variation) capped at the 10 most recent reviewed games.
     */
    fun runFullReview(force: Boolean = false) {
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
        val gameId = snap.gameId
        val totalPlies = snap.totalPlies
        val branchKey = state.branchKeyFor(snap)
        val lineHash = state.lineHashFor(snap)
        val fingerprint = state.currentFingerprint()
        val isVariation = snap.inVariation
        val excluded = snap.excludedFromProgress || snap.assisted || isVariation
        val alreadyStatsRecorded = state.isStatsAlreadyRecorded(gameId, branchKey, lineHash)

        // Reuse existing cached ply reviews when resuming a non-forced partial review at matching settings.
        val existingBranch = state.activeBranchCache()?.takeIf {
            !force && it.branchKey == branchKey && it.lineHash == lineHash && it.fingerprint == fingerprint
        }
        val encodedByPly = existingBranch?.reviewsByPlyJson?.toMutableMap() ?: mutableMapOf()
        val decodedByPly = if (existingBranch != null) {
            state.activeDecodedCachedReviews().toMutableMap()
        } else {
            mutableMapOf()
        }

        if (force) {
            state.clearReviewMismatch()
        }
        state.clearOverlays()
        synchronized(state.pendingReviewQueue) { state.pendingReviewQueue.clear() }
        state.reviewSessionId = sid
        state._playPanelTab.value = PlayPanelTab.SUMMARY
        state._reviewProgress.value = 0 to totalPlies

        scope.launch(runtime.coachDispatcher) {
            var completedAll = true
            var lastSnap: SessionSnapshot? = null
            var lastSummary: GameSummaryDto? = null
            try {
                for (ply in 0 until totalPlies) {
                    if (state.reviewSessionId != sid || !state.isCurrentSession(sid)) {
                        completedAll = false
                        break
                    }
                    val curSnap = state._snapshot.value
                    if (state.branchKeyFor(curSnap) != branchKey || state.lineHashFor(curSnap) != lineHash) {
                        completedAll = false
                        break
                    }

                    val rs = ReviewBridge.reviewPly(sid, ply)
                    if (rs == null || !state.isCurrentSession(sid) || state.reviewSessionId != sid) {
                        completedAll = false
                        break
                    }
                    lastSnap = rs
                    state.applySnapshot(rs)
                    val liveSummary = ReviewBridge.getSummary()
                    if (liveSummary.hasAnyReview) {
                        lastSummary = liveSummary
                    }
                    state._reviewProgress.value = (ply + 1) to totalPlies

                    // Capture the full ReviewDto for this ply regardless of where the user's board cursor is.
                    val justReviewed = ReviewBridge.getReviewAt(ply)
                    val cachedForPly = justReviewed ?: decodedByPly[ply]
                    if (cachedForPly != null) {
                        decodedByPly[ply] = cachedForPly
                        encodedByPly[ply] = ReviewCacheCodec.encodeReview(cachedForPly)
                    }

                    // Persist partial progress incrementally so users don't lose work if they leave mid-review.
                    val isFinalPly = ply == totalPlies - 1
                    val shouldPersist = isFinalPly || (ply + 1) % 4 == 0
                    if (shouldPersist && encodedByPly.isNotEmpty()) {
                        val partialCache = BranchReviewCache(
                            branchKey = branchKey,
                            lineHash = lineHash,
                            fingerprint = fingerprint,
                            complete = isFinalPly,
                            statsRecorded = alreadyStatsRecorded,
                            reviewsByPlyJson = encodedByPly.toMap(),
                            summaryJson = lastSummary?.let(ReviewCacheCodec::encodeSummary),
                            evalGraph = rs.evalGraph,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                        state.saveAndActivateBranchReview(gameId, partialCache, decodedByPly.toMap(), lastSummary)
                    }
                }

                if (completedAll && lastSnap != null && state.isCurrentSession(sid) && state.reviewSessionId == sid) {
                    var statsNowRecorded = alreadyStatsRecorded
                    if (!excluded && !alreadyStatsRecorded) {
                        val progAck = ProgressBridge.recordCurrentGame(sid)
                        withContext(runtime.stateDispatcher) {
                            harvestPostReviewDrillsLocked(lastSnap)
                        }
                        if (progAck.ok) statsNowRecorded = true
                        statsNowRecorded = true
                        progress.refreshProgress()
                    }
                    // Ensure final summary + eval graph + statsRecorded flag are persisted.
                    val finalSummary = ReviewBridge.getSummary().takeIf { it.hasAnyReview } ?: lastSummary
                    if (encodedByPly.isNotEmpty() || finalSummary != null) {
                        val finalCache = BranchReviewCache(
                            branchKey = branchKey,
                            lineHash = lineHash,
                            fingerprint = fingerprint,
                            complete = true,
                            statsRecorded = statsNowRecorded,
                            reviewsByPlyJson = encodedByPly.toMap(),
                            summaryJson = finalSummary?.let(ReviewCacheCodec::encodeSummary),
                            evalGraph = lastSnap.evalGraph,
                            updatedAtMs = System.currentTimeMillis(),
                        )
                        state.saveAndActivateBranchReview(gameId, finalCache, decodedByPly.toMap(), finalSummary)
                    }
                    withContext(runtime.stateDispatcher) {
                        state.refreshAllLegalMovesLocked()
                    }
                }
            } finally {
                if (state.reviewSessionId == sid) {
                    state.reviewSessionId = -1
                    state._reviewProgress.value = null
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
            state.applySnapshot(state._snapshot.value)
        }
    }
}
