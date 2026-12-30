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
import java.io.File

/** Manages Stockfish engine lifecycle, live/full review, hints, threats, analysis & opponent turns. */
class EngineReviewController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val drillStore: DrillDeckStore,
    private val settingsStore: SettingsStore,
    private val progress: ProgressController,
) {
    // ---- Engine Lifecycle
    fun startEngines() {
        scope.launch(runtime.coachDispatcher) {
            if (!File(runtime.stockfishPath).exists()) {
                state._engineError.value = "Chess engine is unavailable on this device. Please reinstall the runtime.app or tap Retry."
                return@launch
            }
            val res = runtime.safeJsonObject(NativeBridge.nativeStartEngines(runtime.stockfishPath))
            val ok = res?.optBoolean("ok", false) == true
            state._engineName.value = res?.optString("engineName").orEmpty()
            state._engineError.value = if (ok) null else res?.optString("error", "Failed to start Stockfish") ?: "Failed to start Stockfish"
            withContext(runtime.stateDispatcher) {
                BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let(state::applySnapshot)
            }
            if (ok) {
                if (state.reviewInterruptedByPause) {
                    state.reviewInterruptedByPause = false
                    runFullReview()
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
            NativeBridge.nativeSaveProgress()
        }
    }

    fun onAppResumed() {
        scope.launch(runtime.stateDispatcher) {
            val st = runtime.safeJsonObject(NativeBridge.nativeEngineStatus()) ?: return@launch
            if (!st.optBoolean("coachReady", false) || !st.optBoolean("oppReady", false)) {
                if (File(runtime.stockfishPath).exists()) startEngines()
            } else if (state.reviewInterruptedByPause) {
                state.reviewInterruptedByPause = false
                runFullReview()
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
                NativeBridge.nativeSetSettings(
                    current.depth, current.oppElo,
                    current.liveCoaching, current.showArrows, current.explainTerms,
                    current.multiPv, current.searchTimeMs, current.oppMs,
                    current.threads, current.hashMb, current.limitStrength
                )
                NativeBridge.nativeSetLevel(current.level)
            }
            startEngines()
        }
    }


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
                        val reviewedJson = NativeBridge.nativeReviewPly(qSid, qPly)
                        val rs = BridgeParser.parseSnapshot(reviewedJson)
                        if (rs != null && state.isCurrentSession(qSid)) {
                            state.applySnapshot(rs)
                            withContext(runtime.stateDispatcher) { state.persistCurrentGameLocked() }
                        }
                    }
                } finally {
                    synchronized(state.pendingReviewQueue) {
                        if (state.liveEvalJob === coroutineContext[kotlinx.coroutines.Job]) {
                            state.liveEvalJob = null
                        }
                    }
                    state._liveEvaluating.value = false
                }
            }
        }
    }

    // Stockfish auto-move: always auto-plays in PvC/CvP; respects pause/delay in CvC only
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
                kotlinx.coroutines.delay(delayBeforeMoveMs)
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
            val json = NativeBridge.nativeRequestOpponentMove(sid)
            state._engineThinking.value = false
            val o = runtime.safeJsonObject(json) ?: run {
                if (state.isCurrentSession(sid)) state._opponentError.value = "Engine didn't reply"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                val updated = BridgeParser.parseSnapshot(json)
                if (updated != null && state.isCurrentSession(sid) && !state._customMoveForEngine.value) {
                    withContext(runtime.stateDispatcher) {
                        state.applySnapshot(updated)
                        state.persistCurrentGameLocked()
                        state.refreshSavedGamesLocked()
                        state.refreshAllLegalMovesLocked()
                    }
                    if (updated.gameOver && updated.totalPlies >= 4 && updated.coachReady) {
                        runFullReview()
                    } else {
                        if (updated.totalPlies > 0 && updated.coachReady) {
                            reviewPlyOnce(sid, updated.totalPlies - 1, force = true)
                        }
                        if (state.shouldAutoPlayEngineTurn(updated)) {
                            maybeRequestOpponentMove(manual = false, delayBeforeMoveMs = 0L)
                        } else {
                            maybeAutoHint(updated)
                        }
                    }
                }
            } else if (!o.optBoolean("cancelled", false) && !o.optBoolean("skipped", false)) {
                if (state.isCurrentSession(sid)) {
                    state._opponentError.value = "Engine didn't reply"
                }
            }
        }
    }

    fun retryOpponentMove() {
        state._opponentError.value = null
        maybeRequestOpponentMove(manual = true)
    }

    // Task 9: Resign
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
                runFullReview()
            }
        }
    }

    // Task 7, 12, 16, 18: Full review + populate mistake, threat, and opening repair decks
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
            val json = NativeBridge.nativeRunFullReview(sid)
            if (state.reviewSessionId == sid) {
                state.reviewSessionId = -1
                state._reviewProgress.value = null
            }
            val o = runtime.safeJsonObject(json) ?: run {
                if (state.isCurrentSession(sid)) state._toast.value = "Review error: invalid engine response"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                val reviewed = BridgeParser.parseSnapshot(json)
                if (reviewed != null && state.isCurrentSession(sid)) {
                    withContext(runtime.stateDispatcher) {
                        state.applySnapshot(reviewed)
                        val sum = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
                        state._summary.value = sum
                        // Show dedicated Summary tab after full review completes
                        state._playPanelTab.value = PlayPanelTab.SUMMARY
                        state.refreshAllLegalMovesLocked()
                        if (!excluded) {
                            harvestPostReviewDrillsLocked(reviewed)
                        }
                    }
                    progress.refreshProgress()
                }
            } else if (!o.optBoolean("cancelled", false)) {
                state._toast.value = "Review error: ${o.optString("error")}"
            }
        }
    }

    private fun harvestPostReviewDrillsLocked(snap: SessionSnapshot) {
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs

        // 1. Mistake deck (Task 12)
        val rawMistakes = runtime.safeJsonObject(NativeBridge.nativeGetMistakePuzzles())?.optJSONArray("puzzles")
        if (rawMistakes != null && rawMistakes.length() > 0) {
            val newMistakes = buildList {
                for (i in 0 until rawMistakes.length()) {
                    val p = BridgeParser.parsePuzzle(rawMistakes.getJSONObject(i))
                    val id = MistakeDrillItem.makeId(p.fen, p.sol)
                    add(
                        MistakeDrillItem(
                            id = id,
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
                    )
                }
            }
            drillStore.addMistakes(newMistakes)
        }

        // 2. Spot the threat deck (Task 16)
        val newThreats = mutableListOf<ThreatDrillItem>()
        for (m in snap.moves) {
            if (!m.reviewed || !isFlaggedCls(m.cls) || m.theme != "ignored_threat") continue
            if (userSide >= 0 && m.stm != userSide) continue
            if (m.beforeFen.isBlank()) continue
            val tJson = NativeBridge.nativeGetThreatsAgainst(m.beforeFen, m.stm)
            val td = BridgeParser.parseThreatsAgainst(tJson) ?: continue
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

        // 3. Opening repair deck (Task 18)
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

    // ---- Hint / Best moves / Threats / Ask / Navigation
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
            val json = NativeBridge.nativeGetHint(sid)
            val o = runtime.safeJsonObject(json) ?: return@launch
            if (!o.optBoolean("ok", false) || !state.isCurrentSession(sid) || state._snapshot.value.fen != expectedFen) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let(state::applySnapshot) }
            state._hint.value = HintDto(
                level = o.optInt("level"),
                highlightSq = o.optInt("highlightSq", -1),
                san = o.optString("san"),
                evalText = o.optString("evalText"),
                reason = o.optString("reason"),
                line = o.optString("line"),
            )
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
            var o = runtime.safeJsonObject(NativeBridge.nativeGetHint(sid)) ?: return@launch
            if (!o.optBoolean("ok", false) || !state.isCurrentSession(sid) || !state._settings.value.autoHint) return@launch
            if (wantArrow && o.optInt("level", 1) < 2) {
                val second = runtime.safeJsonObject(NativeBridge.nativeGetHint(sid))
                if (second != null && second.optBoolean("ok", false) && state.isCurrentSession(sid) && state._settings.value.autoHint) {
                    o = second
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
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let(state::applySnapshot) }
            state._hint.value = HintDto(
                level = o.optInt("level"),
                highlightSq = o.optInt("highlightSq", -1),
                san = o.optString("san"),
                evalText = o.optString("evalText"),
                reason = o.optString("reason"),
                line = o.optString("line"),
            )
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
            val json = NativeBridge.nativeAnalyzePosition(sid)
            val o = runtime.safeJsonObject(json) ?: return@launch
            if (!o.optBoolean("ok", false) || !state.isCurrentSession(sid) || state._snapshot.value.fen != expectedFen) return@launch
            val updatedSnap = o.optJSONObject("snapshot")?.toString() ?: NativeBridge.nativeSnapshot()
            BridgeParser.parseSnapshot(updatedSnap)?.let(state::applySnapshot)
            val linesArr = o.optJSONArray("lines")
            val lines = if (linesArr != null) {
                List(linesArr.length()) { i ->
                    linesArr.getJSONObject(i).let {
                        val pvArr = it.optJSONArray("pvUcis")
                        val pvUcis = if (pvArr != null) List(pvArr.length()) { j -> pvArr.optString(j) } else emptyList()
                        PosAnalysisLineDto(
                            san = it.optString("san"),
                            uci = it.optString("uci"),
                            evalText = it.optString("evalText"),
                            pvText = it.optString("pvText"),
                            idea = it.optString("idea"),
                            pvUcis = pvUcis,
                        )
                    }
                }
            } else emptyList()
            val pw = o.optJSONArray("pressureWhite")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
            val pb = o.optJSONArray("pressureBlack")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
            state._posAnalysis.value = PosAnalysisDto(
                evalText = o.optString("evalText"),
                words = o.optString("words"),
                sideToMove = o.optInt("sideToMove"),
                pressureWhite = pw,
                pressureBlack = pb,
                lines = lines,
                fen = o.optString("fen", snap.fen),
            )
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
            val o = runtime.safeJsonObject(NativeBridge.nativeGetThreats()) ?: run {
                if (state.isCurrentSession(sid) && state._snapshot.value.fen == expectedFen) state._threatsHtml.value = null
                return@launch
            }
            if (!o.optBoolean("ok", false) || !state.isCurrentSession(sid) || state._snapshot.value.fen != expectedFen || state._threatsHtml.value == null) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let(state::applySnapshot) }
            state._threatsHtml.value = o.optString("html")
        }
    }

    fun showSummaryInCoach() {
        state._playPanelTab.value = PlayPanelTab.SUMMARY
        scope.launch(runtime.stateDispatcher) {
            state._summary.value = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
        }
    }

}
