package com.chesscoach.app.state

import com.chesscoach.app.data.DrillDeckState
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.BookBranchDto
import com.chesscoach.app.nativebridge.BridgeOutcome
import com.chesscoach.app.nativebridge.BridgeResult
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.GuidedReviewItem
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.OpeningBridge
import com.chesscoach.app.nativebridge.OpeningConceptDto
import com.chesscoach.app.nativebridge.OpeningFamilyDto
import com.chesscoach.app.nativebridge.OpeningHubDto
import com.chesscoach.app.nativebridge.OpeningMoveEvalDto
import com.chesscoach.app.nativebridge.OpeningPositionDto
import com.chesscoach.app.nativebridge.OpeningQuizDto
import com.chesscoach.app.nativebridge.OpeningTrapDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.nativebridge.TrainBridge
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manages puzzles, quizzes, mistake/threat/opening drill decks, guided review, and the C++17 Opening Trainer. */
class TrainController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val drillStore: DrillDeckStore,
    private val progress: ProgressController,
) {
    val section: StateFlow<TrainSection> = state.trainSection
    val puzzleThemes: StateFlow<List<PuzzleThemeDto>> = state.puzzleThemes
    val puzzleTotalCount: StateFlow<Int> = state.puzzleTotalCount
    val activePuzzle: StateFlow<PuzzleDto?> = state.activePuzzle
    val selectedPuzzleTheme: StateFlow<String> = state.selectedPuzzleTheme
    val quizQuestions: StateFlow<List<QuizQuestionDto>> = state.quizQuestions
    val drills: StateFlow<DrillDeckState> = state.drills
    val mistakeDeckSession: StateFlow<ActiveMistakeDeckSession?> = state.mistakeDeckSession
    val threatDeckQueue: StateFlow<List<ThreatDrillItem>> = state.threatDeckQueue
    val threatUpdateSchedule: StateFlow<Boolean> = state.threatUpdateSchedule
    val openingDeckQueue: StateFlow<List<OpeningDrillItem>> = state.openingDeckQueue
    val openingUpdateSchedule: StateFlow<Boolean> = state.openingUpdateSchedule

    // Pure C++17 Opening Trainer flows
    val openingHub: StateFlow<OpeningHubDto> = state.openingHub
    val openingMode: StateFlow<OpeningTrainerMode> = state.openingMode
    val activeOpeningFamily: StateFlow<OpeningFamilyDto?> = state.activeOpeningFamily
    val openingSparStyle: StateFlow<OpeningSparStyle> = state.openingSparStyle
    val openingBlunderCheck: StateFlow<Boolean> = state.openingBlunderCheck
    val openingTraps: StateFlow<List<OpeningTrapDto>> = state.openingTraps
    val openingQuizzes: StateFlow<List<OpeningQuizDto>> = state.openingQuizzes
    val openingConcepts: StateFlow<List<OpeningConceptDto>> = state.openingConcepts
    val openingPunishState: StateFlow<OpeningPunishUiState> = state.openingPunishState

    val guidedReviewItems: StateFlow<List<GuidedReviewItem>> = state.guidedReviewItems
    val showGuidedReview: StateFlow<Boolean> = state.showGuidedReview

    private val punishReqSeq = AtomicInteger(0)
    private var punishJob: Job? = null

    fun selectSection(section: TrainSection) {
        if (section != TrainSection.REPERTOIRE) cancelOpeningPunish()
        state._trainSection.value = section
        if (section == TrainSection.REPERTOIRE && state._openingHub.value.families.isEmpty()) {
            refreshOpeningHub()
        }
    }

    suspend fun getLegalMovesForFenAndMoves(startFen: String, uciMoves: List<String>): LegalMovesSeqDto =
        withContext(runtime.stateDispatcher) {
            GameBridge.legalMovesSeq(startFen, uciMoves)
        }

    suspend fun getThreatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto? =
        withContext(runtime.stateDispatcher) {
            ReviewBridge.threatsAgainst(fen, victimColor)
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

    // NEVER calls recordPuzzleResult — deck drills never touch puzzle rating or streak!
    fun recordMistakeDeckOutcome(item: MistakeDrillItem, solved: Boolean) {
        val session = state._mistakeDeckSession.value ?: return
        scope.launch(runtime.stateDispatcher) {
            state._drills.value = drillStore.recordMistakeOutcome(item.id, solved, session.updateSchedule)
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
            val (total, themes) = TrainBridge.puzzleThemes()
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

    fun loadNextPuzzle(
        theme: String = state._selectedPuzzleTheme.value,
        excludeId: String = state._activePuzzle.value?.id ?: "",
    ) {
        scope.launch(runtime.stateDispatcher) {
            when (val res = TrainBridge.pickPuzzle(theme, excludeId)) {
                is BridgeResult.Ok -> state._activePuzzle.value = res.value
                is BridgeResult.Err -> state._toast.value = res.message
            }
        }
    }

    fun recordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) {
        scope.launch(runtime.stateDispatcher) {
            TrainBridge.recordPuzzleResult(puzzle.id, puzzle.themes, solved, puzzle.rating, hintsUsed)
            progress.refreshProgress()
        }
    }

    fun startQuiz(kind: String, count: Int = 6, switchToTab: Boolean = true) {
        if (switchToTab) {
            state._trainSection.value = TrainSection.QUIZ
            state._tab.value = AppTab.TRAIN
        }
        scope.launch(runtime.stateDispatcher) {
            state._quizQuestions.value = TrainBridge.generateQuiz(kind, count)
        }
    }

    fun recordQuizResult(kind: String, score: Int, total: Int) {
        scope.launch(runtime.stateDispatcher) {
            TrainBridge.recordQuizResult(kind, score, total)
            progress.refreshProgress()
        }
    }

    // ---- Pure C++17 Interactive Opening Trainer ----

    fun refreshOpeningHub() {
        scope.launch(runtime.stateDispatcher) {
            val hub = OpeningBridge.hub()
            state._openingHub.value = hub
            state._activeOpeningFamily.value?.let { active ->
                hub.families.firstOrNull { it.id == active.id }?.let { updated ->
                    state._activeOpeningFamily.value = updated
                }
            }
        }
    }

    fun openOpeningHub() {
        cancelOpeningPunish()
        state._openingMode.value = OpeningTrainerMode.HUB
        state._activeOpeningFamily.value = null
        refreshOpeningHub()
    }

    fun openOpeningFamily(family: OpeningFamilyDto, style: OpeningSparStyle = state._openingSparStyle.value) {
        cancelOpeningPunish()
        state._openingSparStyle.value = style
        state._activeOpeningFamily.value = family
        state._openingMode.value = OpeningTrainerMode.BRANCH_SPAR
        state._trainSection.value = TrainSection.REPERTOIRE
    }

    fun openNextOpeningFamily(currentId: String) {
        val list = state._openingHub.value.families
        val idx = list.indexOfFirst { it.id == currentId }
        val next = if (idx >= 0) list[(idx + 1) % list.size] else list.firstOrNull()
        cancelOpeningPunish()
        state._activeOpeningFamily.value = next
    }

    fun setOpeningSparStyle(style: OpeningSparStyle) {
        state._openingSparStyle.value = style
    }

    fun setOpeningBlunderCheck(enabled: Boolean) {
        state._openingBlunderCheck.value = enabled
    }

    fun startOpeningTraps(familyId: String = "") {
        cancelOpeningPunish()
        state._openingMode.value = OpeningTrainerMode.TRAPS
        state._trainSection.value = TrainSection.REPERTOIRE
        scope.launch(runtime.stateDispatcher) {
            state._openingTraps.value = OpeningBridge.traps(familyId)
        }
    }

    fun startOpeningQuizzes(familyId: String = "") {
        cancelOpeningPunish()
        state._openingMode.value = OpeningTrainerMode.MOVE_QUIZ
        state._trainSection.value = TrainSection.REPERTOIRE
        scope.launch(runtime.stateDispatcher) {
            state._openingQuizzes.value = OpeningBridge.quizzes(familyId)
        }
    }

    fun startOpeningConcepts(familyId: String = "") {
        cancelOpeningPunish()
        state._openingMode.value = OpeningTrainerMode.CONCEPT_CHECK
        state._trainSection.value = TrainSection.REPERTOIRE
        scope.launch(runtime.stateDispatcher) {
            state._openingConcepts.value = OpeningBridge.concepts(familyId)
        }
    }

    suspend fun inspectOpeningPosition(
        fen: String,
        familyId: String = "",
        expectedUci: String = "",
    ): OpeningPositionDto = withContext(runtime.stateDispatcher) {
        OpeningBridge.inspectPosition(fen, familyId, expectedUci)
    }

    suspend fun pickOpeningSparringReply(
        fen: String,
        familyId: String = "",
        preferredUci: String = "",
        preferSurprise: Boolean = false,
    ): BookBranchDto? = withContext(runtime.stateDispatcher) {
        OpeningBridge.pickSparringReply(fen, familyId, preferredUci, preferSurprise)
    }

    suspend fun evaluateOpeningMove(
        prevFen: String,
        userUci: String,
        familyId: String = "",
        expectedUci: String = "",
    ): OpeningMoveEvalDto = withContext(runtime.stateDispatcher) {
        OpeningBridge.evaluateMove(prevFen, userUci, familyId, expectedUci)
    }

    fun recordOpeningRun(familyId: String, accuracyPct: Int, blundersInRun: Int, cleanRun: Boolean) {
        scope.launch(runtime.stateDispatcher) {
            OpeningBridge.recordRun(familyId, accuracyPct, blundersInRun, cleanRun)
            val hub = OpeningBridge.hub()
            state._openingHub.value = hub
            hub.families.firstOrNull { it.id == familyId }?.let { updated ->
                if (state._activeOpeningFamily.value?.id == familyId) {
                    state._activeOpeningFamily.value = updated
                }
            }
        }
    }

    fun recordOpeningTrapResult(trapId: String, solved: Boolean) {
        scope.launch(runtime.stateDispatcher) {
            OpeningBridge.recordTrap(trapId, solved)
            state._openingHub.value = OpeningBridge.hub()
        }
    }

    fun recordOpeningQuizResult(correct: Boolean) {
        scope.launch(runtime.stateDispatcher) {
            OpeningBridge.recordQuiz(correct)
            state._openingHub.value = OpeningBridge.hub()
        }
    }

    fun recordOpeningConceptResult(correct: Boolean) {
        scope.launch(runtime.stateDispatcher) {
            OpeningBridge.recordConcept(correct)
            state._openingHub.value = OpeningBridge.hub()
        }
    }

    fun resetOpeningProgress() {
        scope.launch(runtime.stateDispatcher) {
            OpeningBridge.resetProgress()
            state._openingHub.value = OpeningBridge.hub()
            state._toast.value = "Opening trainer progress reset."
        }
    }

    fun cancelOpeningPunish() {
        punishJob?.cancel()
        punishJob = null
        punishReqSeq.incrementAndGet()
        OpeningBridge.cancelPunishAnalysis()
        state._openingPunishState.value = OpeningPunishUiState.Idle
    }

    /** Optional Stockfish refutation check dispatched on coachDispatcher with stale-request cancellation. */
    fun analyzeOpeningPunish(prevFen: String, playedUci: String) {
        if (prevFen.isBlank() || playedUci.length < 4) return
        punishJob?.cancel()
        OpeningBridge.cancelPunishAnalysis()
        val reqId = punishReqSeq.incrementAndGet()
        state._openingPunishState.value = OpeningPunishUiState.Loading(reqId)
        punishJob = scope.launch(runtime.coachDispatcher) {
            val outcome = OpeningBridge.analyzePunishLine(reqId, prevFen, playedUci)
            if (punishReqSeq.get() != reqId) return@launch
            when (outcome) {
                is BridgeOutcome.Ok -> {
                    state._openingPunishState.value = if (!outcome.value.engineReady) {
                        OpeningPunishUiState.EngineWarming
                    } else {
                        OpeningPunishUiState.Ready(outcome.value)
                    }
                }
                BridgeOutcome.Cancelled, BridgeOutcome.Skipped -> {
                    if (punishReqSeq.get() == reqId) {
                        state._openingPunishState.value = OpeningPunishUiState.Idle
                    }
                }
                is BridgeOutcome.Err -> {
                    state._openingPunishState.value = OpeningPunishUiState.Error(outcome.message)
                }
            }
        }
    }
}
