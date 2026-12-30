package com.chesscoach.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.app.data.BackupManager
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.DrillDeckState
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.FocusOutcome
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.GuidedReviewItem
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto
import com.chesscoach.app.nativebridge.NativeBridge
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.state.AskController
import com.chesscoach.app.state.EngineReviewController
import com.chesscoach.app.state.EngineRuntime
import com.chesscoach.app.state.GameBoardController
import com.chesscoach.app.state.LearnController
import com.chesscoach.app.state.ProgressController
import com.chesscoach.app.state.SessionStateHolder
import com.chesscoach.app.state.SettingsLibraryController
import com.chesscoach.app.state.TrainController
import com.chesscoach.app.nativebridge.ImportBridge
import com.chesscoach.app.nativebridge.ImportValidationDto
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Thin lifecycle-aware coordinator composing Chess Coach's focused domain controllers.
 *
 * Domain implementations live cleanly under `com.chesscoach.app.state`:
 * - [GameBoardController] — games CRUD, controller roles, gestures, safety net, variations & previews
 * - [EngineReviewController] — Stockfish lifecycle, live/full review, hints, threats & analysis
 * - [AskController] — Ask the Coach Q&A routed via typed [com.chesscoach.app.nativebridge.AskBridge]
 * - [TrainController] — puzzles, quizzes, mistake/threat/opening decks & guided review
 * - [LearnController] — curriculum lessons & reader state
 * - [ProgressController] — trends, weak spots & single focus goal
 * - [SettingsLibraryController] — settings sync, PGN/FEN import, backup/restore & action links
 */
class ChessCoachViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    private val gameStore = GameStore(app.filesDir)
    private val drillStore = DrillDeckStore(app.filesDir)
    private val backupManager = BackupManager(app, settingsStore, gameStore, drillStore)

    private val runtime = EngineRuntime(app)
    private val state = SessionStateHolder(gameStore)

    val progressController = ProgressController(viewModelScope, runtime, state)
    val learnController = LearnController(viewModelScope, runtime, state, progressController)
    val trainController = TrainController(viewModelScope, runtime, state, drillStore, progressController)
    val askController = AskController(viewModelScope, runtime, state)
    val reviewController = EngineReviewController(viewModelScope, runtime, state, drillStore, settingsStore, progressController)
    val gameController = GameBoardController(
        viewModelScope, runtime, state, gameStore, settingsStore, reviewController, progressController,
        updateSettings = { transform -> updateSettings(transform) }
    )
    val settingsController = SettingsLibraryController(
        viewModelScope, runtime, state, settingsStore, drillStore, backupManager,
        reviewController, learnController, trainController, progressController
    )

    // Exposed immutable state streams
    val tab: StateFlow<AppTab> = state.tab
    val trainSection: StateFlow<TrainSection> = state.trainSection
    val settings: StateFlow<CoachSettings> = state.settings
    val savedGames: StateFlow<List<SavedGameRecord>> = state.savedGames
    val snapshot: StateFlow<SessionSnapshot> = state.snapshot
    val selectedSq: StateFlow<Int> = state.selectedSq
    val legalFromSelected: StateFlow<List<LegalMoveDto>> = state.legalFromSelected
    val pendingPromo: StateFlow<Pair<Int, Int>?> = state.pendingPromo
    val safetyNetEnabled: StateFlow<Boolean> = state.safetyNetEnabled
    val pendingConfirmMove: StateFlow<PendingConfirmMove?> = state.pendingConfirmMove
    val pendingSafetyWarning: StateFlow<PendingSafetyWarning?> = state.pendingSafetyWarning
    val engineError: StateFlow<String?> = state.engineError
    val opponentError: StateFlow<String?> = state.opponentError
    val engineName: StateFlow<String> = state.engineName
    val engineThinking: StateFlow<Boolean> = state.engineThinking
    val liveEvaluating: StateFlow<Boolean> = state.liveEvaluating
    val reviewProgress: StateFlow<Pair<Int, Int>?> = state.reviewProgress
    val hint: StateFlow<HintDto?> = state.hint
    val posAnalysis: StateFlow<PosAnalysisDto?> = state.posAnalysis
    val threatsHtml: StateFlow<String?> = state.threatsHtml
    val summary: StateFlow<GameSummaryDto?> = state.summary
    val askHistory: StateFlow<List<AskChatItem>> = state.askHistory
    val askLoading: StateFlow<Boolean> = state.askLoading
    val playPanelTab: StateFlow<PlayPanelTab> = state.playPanelTab
    val toast: StateFlow<String?> = state.toast
    val lessons: StateFlow<List<LessonSummaryDto>> = state.lessons
    val activeLesson: StateFlow<LessonDetailDto?> = state.activeLesson
    val puzzleThemes: StateFlow<List<PuzzleThemeDto>> = state.puzzleThemes
    val puzzleTotalCount: StateFlow<Int> = state.puzzleTotalCount
    val activePuzzle: StateFlow<PuzzleDto?> = state.activePuzzle
    val selectedPuzzleTheme: StateFlow<String> = state.selectedPuzzleTheme
    val quizQuestions: StateFlow<List<QuizQuestionDto>> = state.quizQuestions
    val progress: StateFlow<ProgressDto> = state.progress
    val drills: StateFlow<DrillDeckState> = state.drills
    val mistakeDeckSession: StateFlow<ActiveMistakeDeckSession?> = state.mistakeDeckSession
    val threatDeckQueue: StateFlow<List<ThreatDrillItem>> = state.threatDeckQueue
    val threatUpdateSchedule: StateFlow<Boolean> = state.threatUpdateSchedule
    val openingDeckQueue: StateFlow<List<OpeningDrillItem>> = state.openingDeckQueue
    val openingUpdateSchedule: StateFlow<Boolean> = state.openingUpdateSchedule
    val guidedReviewItems: StateFlow<List<GuidedReviewItem>> = state.guidedReviewItems
    val showGuidedReview: StateFlow<Boolean> = state.showGuidedReview
    val activeFocus: StateFlow<FocusInfo?> = state.activeFocus
    val focusOutcome: StateFlow<FocusOutcome?> = state.focusOutcome
    val showSettingsSheet: StateFlow<Boolean> = state.showSettingsSheet
    val showLicensesDialog: StateFlow<Boolean> = state.showLicensesDialog
    val showNewGameSheet: StateFlow<Boolean> = state.showNewGameSheet
    val showGamesSheet: StateFlow<Boolean> = state.showGamesSheet
    val autoPlayEngines: StateFlow<Boolean> = state.autoPlayEngines
    val engineDelayMs: StateFlow<Int> = state.engineDelayMs
    val customMoveForEngine: StateFlow<Boolean> = state.customMoveForEngine

    init {
        ReviewBridge.setProgressListener { cur, total ->
            if (state.reviewSessionId == state._snapshot.value.sessionId) {
                state._reviewProgress.value = cur to total
            }
        }
        viewModelScope.launch {
            val saved = settingsStore.settingsFlow.first().normalized()
            state._settings.value = saved
            state._autoPlayEngines.value = saved.cvcAutoPlay
            state._engineDelayMs.value = saved.oppMs
            withContext(runtime.stateDispatcher) {
                runtime.copyOpeningAssetsIfNeeded()
                EngineBridge.init(app.filesDir.absolutePath)
                GameBridge.setSettings(
                    saved.depth, saved.oppElo,
                    saved.liveCoaching, saved.showArrows, saved.explainTerms,
                    saved.multiPv, saved.searchTimeMs, saved.oppMs,
                    saved.threads, saved.hashMb, saved.limitStrength
                )
                GameBridge.setLevel(saved.level)

                val (loadedDrills, drillErr) = drillStore.load()
                state._drills.value = loadedDrills
                if (drillErr != null) state._toast.value = drillErr

                val (recent, badGames) = gameStore.mostRecentGame()
                if (badGames > 0) {
                    state._toast.value = "Some saved game files could not be read and were moved aside."
                }

                val parsed = if (recent != null) {
                    com.chesscoach.app.nativebridge.GameParser.parseSnapshot(runtime.restoreGameJson(recent))
                } else {
                    GameBridge.newGame(runtime.newUuid(), "Analysis", false, 0, saved.oppElo, false, false)
                }

                if (parsed != null) {
                    state.applySnapshot(parsed)
                    if (recent == null) state.persistCurrentGameLocked()
                }
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
            }
            learnController.refreshLessons()
            trainController.refreshPuzzleThemes()
            progressController.refreshProgress()
            reviewController.startEngines()
        }
    }

    // ---- Navigation / Sheets
    fun selectTab(tab: AppTab) {
        state._tab.value = tab
        if (tab == AppTab.LEARN && state._lessons.value.isEmpty()) learnController.refreshLessons()
        if (tab == AppTab.TRAIN && state._puzzleThemes.value.isEmpty()) trainController.refreshPuzzleThemes()
        if (tab == AppTab.PROGRESS) progressController.refreshProgress()
    }
    fun selectTrainSection(section: TrainSection) { state._trainSection.value = section }
    fun selectPlayPanelTab(panelTab: PlayPanelTab) { state._playPanelTab.value = panelTab }
    fun clearToast() { state._toast.value = null }
    fun showToast(msg: String) { state._toast.value = msg }
    fun openSettingsSheet(open: Boolean) { state._showSettingsSheet.value = open }
    fun openLicensesDialog(open: Boolean) { state._showLicensesDialog.value = open }
    fun openNewGameSheet(open: Boolean) { state._showNewGameSheet.value = open }
    fun openGamesSheet(open: Boolean) {
        state._showGamesSheet.value = open
        if (open) viewModelScope.launch(runtime.stateDispatcher) { state.refreshSavedGamesLocked() }
    }
    fun setSafetyNetEnabled(enabled: Boolean) { state._safetyNetEnabled.value = enabled }

    // ---- Engine Lifecycle & Review delegations
    fun startEngines() = reviewController.startEngines()
    fun onAppBackgrounded() = reviewController.onAppBackgrounded()
    fun onAppResumed() = reviewController.onAppResumed()
    fun applyAndRestartEngines() = reviewController.applyAndRestartEngines()
    fun maybeRequestOpponentMove(manual: Boolean = false, delayBeforeMoveMs: Long = 0L) =
        reviewController.maybeRequestOpponentMove(manual, delayBeforeMoveMs)
    fun retryOpponentMove() = reviewController.retryOpponentMove()
    fun runFullReview() = reviewController.runFullReview()
    fun requestHint() = reviewController.requestHint()
    fun analyzePosition() = reviewController.analyzePosition()
    fun showThreats() = reviewController.showThreats()
    fun showSummaryInCoach() = reviewController.showSummaryInCoach()

    // ---- Settings, Import & Backup delegations
    fun updateSettings(transform: (CoachSettings) -> CoachSettings) = settingsController.updateSettings(transform)
    fun setLevel(level: Int) = settingsController.setLevel(level)
    fun dismissSuggestedLevel(level: Int) = settingsController.dismissSuggestedLevel(level)
    fun acceptSuggestedLevel(level: Int) = settingsController.acceptSuggestedLevel(level)
    fun loadPgn(text: String, asSide: Int, isShareIntent: Boolean = false) =
        settingsController.loadPgn(text, asSide, isShareIntent)
    fun loadFen(fen: String) = settingsController.loadFen(fen)
    fun loadPgnAndContinue(
        text: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int = state._settings.value.whiteElo,
        blackElo: Int = state._settings.value.blackElo,
        whiteLimitStrength: Boolean = state._settings.value.whiteLimitStrength,
        blackLimitStrength: Boolean = state._settings.value.blackLimitStrength,
    ) = settingsController.loadPgnAndContinue(
        text, whiteIsEngine, blackIsEngine, whiteElo, blackElo, whiteLimitStrength, blackLimitStrength
    )
    fun loadFenAndContinue(
        fen: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int = state._settings.value.whiteElo,
        blackElo: Int = state._settings.value.blackElo,
        whiteLimitStrength: Boolean = state._settings.value.whiteLimitStrength,
        blackLimitStrength: Boolean = state._settings.value.blackLimitStrength,
    ) = settingsController.loadFenAndContinue(
        fen, whiteIsEngine, blackIsEngine, whiteElo, blackElo, whiteLimitStrength, blackLimitStrength
    )
    fun exportBackupZip(uri: Uri) = settingsController.exportBackupZip(uri)
    fun importBackupZip(uri: Uri) = settingsController.importBackupZip(uri)
    fun handleActionLink(action: String, arg: String) = settingsController.handleActionLink(action, arg)

    // ---- Game & Board delegations
    fun newGame(playMode: Boolean, humanColor: Int, safetyNet: Boolean = state._safetyNetEnabled.value) =
        gameController.newGame(playMode, humanColor, safetyNet)
    fun newGameWithControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean = state._safetyNetEnabled.value,
    ) = gameController.newGameWithControllers(
        whiteIsEngine, blackIsEngine, whiteElo, blackElo,
        whiteLimitStrength, blackLimitStrength, safetyNet
    )
    fun toggleAutoPlayEngines() = gameController.toggleAutoPlayEngines()
    fun toggleCustomMoveForEngine() = gameController.toggleCustomMoveForEngine()
    fun setEngineDelayMs(delayMs: Int) = gameController.setEngineDelayMs(delayMs)
    fun cycleEngineDelayMs() = gameController.cycleEngineDelayMs()
    fun updateActiveControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean = state._safetyNetEnabled.value,
    ) = gameController.updateActiveControllers(
        whiteIsEngine, blackIsEngine, whiteElo, blackElo, whiteLimitStrength, blackLimitStrength, safetyNet
    )
    suspend fun validateImport(text: String): ImportValidationDto =
        withContext(runtime.stateDispatcher) { ImportBridge.validate(text) }
    suspend fun exportPgnText(annotated: Boolean): Result<String> =
        withContext(runtime.stateDispatcher) {
            val o = ImportBridge.exportPgn(annotated)
            if (o != null && o.optBoolean("ok", false)) Result.success(o.optString("pgn", ""))
            else Result.failure(IllegalStateException(o?.optString("error", "Export failed") ?: "Export failed"))
        }
    suspend fun getLegalMovesForFenAndMoves(startFen: String, uciMoves: List<String>): LegalMovesSeqDto =
        withContext(runtime.stateDispatcher) { GameBridge.legalMovesSeq(startFen, uciMoves.toTypedArray()) }
    suspend fun getThreatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto? =
        withContext(runtime.stateDispatcher) { ReviewBridge.threatsAgainst(fen, victimColor) }
    fun triggerManualEngineMove() = gameController.triggerManualEngineMove()
    fun openSavedGame(id: String) = gameController.openSavedGame(id)
    fun deleteSavedGame(id: String) = gameController.deleteSavedGame(id)
    fun playFromHere() = gameController.playFromHere()
    fun dismissCoachOverlay() = gameController.dismissCoachOverlay()
    fun canStartDragOnBoard(sq: Int): Boolean = gameController.canStartDragOnBoard(sq)
    fun isMoveLegalOnBoard(from: Int, to: Int): Boolean = gameController.isMoveLegalOnBoard(from, to)
    fun onSquareTap(sq: Int) = gameController.onSquareTap(sq)
    fun onDragMove(from: Int, to: Int) = gameController.onDragMove(from, to)
    fun submitPromotion(promoChar: Char) = gameController.submitPromotion(promoChar)
    fun cancelPromotion() = gameController.cancelPromotion()
    fun confirmPendingMove() = gameController.confirmPendingMove()
    fun cancelPendingMove() = gameController.cancelPendingMove()
    fun takeBackSafetyMove() = gameController.takeBackSafetyMove()
    fun playThroughSafetyWarning() = gameController.playThroughSafetyWarning()
    fun resign() = gameController.resign()
    fun undo() = gameController.undo()
    fun goTo(ply: Int) = gameController.goTo(ply)
    fun goToNode(nodeId: Int) = gameController.goToNode(nodeId)
    fun returnToGame() = gameController.returnToGame()
    fun deleteVariation() = gameController.deleteVariation()
    fun stepBack() = gameController.stepBack()
    fun stepFwd() = gameController.stepFwd()
    fun flipBoard() = gameController.flipBoard()
    fun toggleBestArrow() = gameController.toggleBestArrow()
    fun startPreview(kind: String, ply: Int, altIndex: Int = 0, stepIdx: Int = 0) =
        gameController.startPreview(kind, ply, altIndex, stepIdx)
    fun startPreviewLine(fen: String, ucis: List<String>, stepIdx: Int = 0) =
        gameController.startPreviewLine(fen, ucis, stepIdx)
    fun stepPreview(delta: Int) = gameController.stepPreview(delta)
    fun endPreview() = gameController.endPreview()

    // ---- Ask delegations
    fun askAboutMove(prompt: String) = askController.askAboutMove(prompt)
    fun askCoach(question: String) = askController.askCoach(question)

    // ---- Train & Drills delegations
    fun refreshDrills() = trainController.refreshDrills()
    fun startDueMistakeDrills() = trainController.startDueMistakeDrills()
    fun practiseAllActiveMistakes() = trainController.practiseAllActiveMistakes()
    fun practiseGameMistakes() = trainController.practiseGameMistakes()
    fun recordMistakeDeckOutcome(item: MistakeDrillItem, solved: Boolean) =
        trainController.recordMistakeDeckOutcome(item, solved)
    fun advanceMistakeDeck() = trainController.advanceMistakeDeck()
    fun startThreatDrills(dueOnly: Boolean) = trainController.startThreatDrills(dueOnly)
    fun recordThreatDeckOutcome(item: ThreatDrillItem, solved: Boolean) =
        trainController.recordThreatDeckOutcome(item, solved)
    fun advanceThreatDeck() = trainController.advanceThreatDeck()
    fun startOpeningDrills(dueOnly: Boolean) = trainController.startOpeningDrills(dueOnly)
    fun recordOpeningDeckOutcome(item: OpeningDrillItem, solved: Boolean) =
        trainController.recordOpeningDeckOutcome(item, solved)
    fun advanceOpeningDeck() = trainController.advanceOpeningDeck()
    fun startGuidedReview() = trainController.startGuidedReview()
    fun closeGuidedReview() = trainController.closeGuidedReview()
    fun startPuzzleTheme(theme: String, switchToTab: Boolean = true) =
        trainController.startPuzzleTheme(theme, switchToTab)
    fun loadNextPuzzle(
        theme: String = state._selectedPuzzleTheme.value,
        excludeId: String = state._activePuzzle.value?.id ?: "",
    ) = trainController.loadNextPuzzle(theme, excludeId)
    fun recordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) =
        trainController.recordPuzzleResult(puzzle, solved, hintsUsed)
    fun startQuiz(kind: String, count: Int = 6, switchToTab: Boolean = true) =
        trainController.startQuiz(kind, count, switchToTab)
    fun recordQuizResult(kind: String, score: Int, total: Int) =
        trainController.recordQuizResult(kind, score, total)

    // ---- Learn & Progress delegations
    fun refreshLessons() = learnController.refreshLessons()
    fun openLesson(id: String) = learnController.openLesson(id)
    fun closeLesson() = learnController.closeLesson()
    fun completeLesson(id: String) = learnController.completeLesson(id)
    fun refreshProgress() = progressController.refreshProgress()

    override fun onCleared() {
        super.onCleared()
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        ReviewBridge.setProgressListener(null)
        EngineBridge.cancelActiveWork()
        EngineBridge.stop()
        runtime.shutdown()
    }
}
