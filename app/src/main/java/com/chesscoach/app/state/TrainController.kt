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

/** Manages puzzles, quizzes, mistake/threat/opening drill decks, and guided review. */
class TrainController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val drillStore: DrillDeckStore,
    private val progress: ProgressController,
) {
    // ---- Drill helpers (Tasks 6, 12, 13, 16, 18)
    suspend fun getLegalMovesForFenAndMoves(startFen: String, uciMoves: List<String>): LegalMovesSeqDto =
        withContext(runtime.stateDispatcher) {
            BridgeParser.parseLegalMovesSeq(
                NativeBridge.nativeLegalMovesForFenAndMoves(startFen, uciMoves.toTypedArray())
            )
        }

    suspend fun getThreatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto? =
        withContext(runtime.stateDispatcher) {
            BridgeParser.parseThreatsAgainst(NativeBridge.nativeGetThreatsAgainst(fen, victimColor))
        }

    fun refreshDrills() {
        scope.launch(runtime.stateDispatcher) {
            val (d, _) = drillStore.load()
            state._drills.value = d
        }
    }

    fun startDueMistakeDrills() {
        val due = state._drills.value.dueMistakes()
        if (due.isEmpty()) {
            state._toast.value = "No mistake reviews due right now."
            return
        }
        state._mistakeDeckSession.value = ActiveMistakeDeckSession(queue = due, index = 0, updateSchedule = true, fromCurrentGame = false)
        state._trainSection.value = TrainSection.MISTAKES
        state._tab.value = AppTab.TRAIN
    }

    fun practiseAllActiveMistakes() {
        val items = state._drills.value.activeMistakes()
        if (items.isEmpty()) {
            state._toast.value = "No mistakes saved yet. Run Review game first."
            return
        }
        state._mistakeDeckSession.value = ActiveMistakeDeckSession(queue = items, index = 0, updateSchedule = false, fromCurrentGame = false)
        state._trainSection.value = TrainSection.MISTAKES
        state._tab.value = AppTab.TRAIN
    }

    fun practiseGameMistakes() {
        val gameId = state._snapshot.value.gameId
        val items = state._drills.value.mistakes.filter { it.gameId == gameId }
        if (items.isEmpty()) {
            state._toast.value = "No mistakes saved from this game."
            return
        }
        state._mistakeDeckSession.value = ActiveMistakeDeckSession(queue = items, index = 0, updateSchedule = false, fromCurrentGame = true)
        state._trainSection.value = TrainSection.MISTAKES
        state._tab.value = AppTab.TRAIN
    }

    // NEVER calls nativeRecordPuzzleResult — deck drills never touch puzzle rating or streak!
    fun recordMistakeDeckOutcome(item: MistakeDrillItem, solved: Boolean) {
        val session = state._mistakeDeckSession.value ?: return
        scope.launch(runtime.stateDispatcher) {
            val next = drillStore.recordMistakeOutcome(item.id, solved, session.updateSchedule)
            state._drills.value = next
        }
    }

    fun advanceMistakeDeck() {
        state._mistakeDeckSession.update { cur ->
            if (cur == null) null
            else if (cur.index + 1 < cur.queue.size) cur.copy(index = cur.index + 1)
            else null
        }
    }

    fun startThreatDrills(dueOnly: Boolean) {
        val list = if (dueOnly) state._drills.value.dueThreats() else state._drills.value.activeThreats()
        if (list.isEmpty()) return
        state._threatUpdateSchedule.value = dueOnly
        state._threatDeckQueue.value = list
        state._trainSection.value = TrainSection.THREATS
        state._tab.value = AppTab.TRAIN
    }

    fun recordThreatDeckOutcome(item: ThreatDrillItem, solved: Boolean) {
        val updateSched = state._threatUpdateSchedule.value
        scope.launch(runtime.stateDispatcher) {
            state._drills.value = drillStore.recordThreatOutcome(item.id, solved, updateSched)
        }
    }

    fun advanceThreatDeck() {
        state._threatDeckQueue.update { it.drop(1) }
    }

    fun startOpeningDrills(dueOnly: Boolean) {
        val list = if (dueOnly) state._drills.value.dueOpenings() else state._drills.value.activeOpenings()
        if (list.isEmpty()) return
        state._openingUpdateSchedule.value = dueOnly
        state._openingDeckQueue.value = list
        state._trainSection.value = TrainSection.OPENINGS
        state._tab.value = AppTab.TRAIN
    }

    fun recordOpeningDeckOutcome(item: OpeningDrillItem, solved: Boolean) {
        val updateSched = state._openingUpdateSchedule.value
        scope.launch(runtime.stateDispatcher) {
            state._drills.value = drillStore.recordOpeningOutcome(item.id, solved, updateSched)
        }
    }

    fun advanceOpeningDeck() {
        state._openingDeckQueue.update { it.drop(1) }
    }

    // Task 13: Guided review — up to 3 largest-drop flagged moves, in game order
    fun startGuidedReview() {
        val snap = state._snapshot.value
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs
        val flagged = snap.moves.filter { m ->
            m.reviewed &&
                isFlaggedCls(m.cls) &&
                m.beforeFen.isNotBlank() &&
                m.bestUci.isNotBlank() &&
                (userSide < 0 || m.stm == userSide)
        }
        if (flagged.isEmpty()) {
            state._toast.value = "No key mistakes found in this game."
            return
        }
        val top3 = flagged.sortedByDescending { it.drop }.take(3).sortedBy { it.ply }
        val mistakeByFen = state._drills.value.mistakes.associateBy { it.fen }
        val items = top3.map { m ->
            val mk = mistakeByFen[m.beforeFen]
            val accepted = buildList {
                add(m.bestUci)
                if (mk != null) addAll(mk.accepted)
            }.distinct()
            val expl = buildList {
                if (mk != null && mk.explanation.isNotBlank()) addAll(mk.explanation.lines())
                else if (m.bestSan.isNotBlank()) add("Best was ${m.bestSan} instead of ${m.san}.")
            }
            GuidedReviewItem(
                ply = m.ply,
                san = m.san,
                moveLabel = moveLabelForPly(m.ply, m.san),
                beforeFen = m.beforeFen,
                bestSan = m.bestSan,
                bestUci = m.bestUci,
                acceptedUcis = accepted,
                explanation = expl,
                cls = m.cls,
                drop = m.drop,
            )
        }
        state._guidedReviewItems.value = items
        state._showGuidedReview.value = true
    }

    fun closeGuidedReview() {
        state._showGuidedReview.value = false
    }


    fun refreshPuzzleThemes() {
        scope.launch(runtime.stateDispatcher) {
            val (total, themes) = BridgeParser.parsePuzzleThemes(NativeBridge.nativeGetPuzzleThemes())
            state._puzzleTotalCount.value = total
            state._puzzleThemes.value = themes
        }
    }

    fun startPuzzleTheme(theme: String, switchToTab: Boolean = true) {
        state._selectedPuzzleTheme.value = theme
        if (switchToTab) {
            state._trainSection.value = TrainSection.PUZZLES
            state._tab.value = AppTab.TRAIN
        }
        loadNextPuzzle(theme, "")
    }

    fun loadNextPuzzle(theme: String = state._selectedPuzzleTheme.value, excludeId: String = state._activePuzzle.value?.id ?: "") {
        scope.launch(runtime.stateDispatcher) {
            val json = NativeBridge.nativePickPuzzle(theme, excludeId)
            val o = runtime.safeJsonObject(json) ?: run {
                state._toast.value = "No puzzle found"
                return@launch
            }
            val pz = o.optJSONObject("puzzle")
            if (o.optBoolean("ok", false) && pz != null) {
                state._activePuzzle.value = BridgeParser.parsePuzzle(pz)
            } else {
                state._toast.value = o.optString("error", "No puzzle found")
            }
        }
    }

    fun recordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) {
        scope.launch(runtime.stateDispatcher) {
            NativeBridge.nativeRecordPuzzleResult(puzzle.id, puzzle.themes.toTypedArray(), solved, puzzle.rating, hintsUsed)
            progress.refreshProgress()
        }
    }

    fun startQuiz(kind: String, count: Int = 6, switchToTab: Boolean = true) {
        if (switchToTab) {
            state._trainSection.value = TrainSection.QUIZ
            state._tab.value = AppTab.TRAIN
        }
        scope.launch(runtime.stateDispatcher) {
            state._quizQuestions.value = BridgeParser.parseQuiz(NativeBridge.nativeGenerateQuiz(kind, count))
        }
    }

    fun recordQuizResult(kind: String, score: Int, total: Int) {
        scope.launch(runtime.stateDispatcher) {
            NativeBridge.nativeRecordQuizResult(kind, score, total)
            progress.refreshProgress()
        }
    }

}
