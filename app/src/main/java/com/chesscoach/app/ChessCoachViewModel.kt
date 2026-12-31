package com.chesscoach.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.app.data.BackupManager
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.ReviewCacheStore
import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.state.AppTab
import com.chesscoach.app.state.AskController
import com.chesscoach.app.state.BoardInputController
import com.chesscoach.app.state.EngineLifecycleController
import com.chesscoach.app.state.EngineRuntime
import com.chesscoach.app.state.GameLifecycleController
import com.chesscoach.app.state.LearnController
import com.chesscoach.app.state.PlayPanelTab
import com.chesscoach.app.state.ProgressController
import com.chesscoach.app.state.ReviewAnalysisController
import com.chesscoach.app.state.SessionStateHolder
import com.chesscoach.app.state.SettingsLibraryController
import com.chesscoach.app.state.TrainController
import com.chesscoach.app.state.toGameExportDto
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Slim lifecycle coordinator owning the 3-lane [EngineRuntime], shared [SessionStateHolder],
 * and the 9 focused domain controllers directly (no flat facade mirroring).
 *
 * UI contracts bind directly to the controller(s) they require:
 * - [game]     — game CRUD, controller roles, CvC auto-play, saved games, resign
 * - [board]    — tap/drag moves, promotions, safety net, variations, navigation & previews
 * - [engine]   — Stockfish start/stop/restart, pause/resume, opponent turn loop
 * - [review]   — live eval queue, full review, drill harvesting, hints, threats & analysis
 * - [ask]      — Ask the Coach Q&A
 * - [train]    — puzzles, quizzes, mistake/threat/opening drills & guided review
 * - [learn]    — curriculum lessons & reader
 * - [progress] — trends, weak spots & focus goal
 * - [settings] — preferences, PGN/FEN import/export, backup/restore & action links
 */
class ChessCoachViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    private val gameStore = GameStore(app.filesDir)
    private val drillStore = DrillDeckStore(app.filesDir)
    private val reviewCacheStore = ReviewCacheStore(app.filesDir)
    private val backupManager = BackupManager(app, settingsStore, gameStore, drillStore, reviewCacheStore)

    private val runtime = EngineRuntime(app)
    private val state = SessionStateHolder(gameStore, reviewCacheStore)

    val progress = ProgressController(viewModelScope, runtime, state)
    val learn = LearnController(viewModelScope, runtime, state, progress)
    val train = TrainController(viewModelScope, runtime, state, drillStore, progress)
    val ask = AskController(viewModelScope, runtime, state)
    val review = ReviewAnalysisController(viewModelScope, runtime, state, drillStore, progress)
    val engine = EngineLifecycleController(viewModelScope, runtime, state, settingsStore, review)
    val settings = SettingsLibraryController(
        viewModelScope, runtime, state, settingsStore, drillStore, backupManager,
        engine, review, learn, train, progress,
    )
    val game = GameLifecycleController(
        viewModelScope, runtime, state, gameStore, engine, review,
        updateSettings = { transform -> settings.updateSettings(transform) },
    )
    val board = BoardInputController(viewModelScope, runtime, state, engine, review)

    // App-shell navigation & sheet state only
    val tab: StateFlow<AppTab> = state.tab
    val playPanelTab: StateFlow<PlayPanelTab> = state.playPanelTab
    val toast: StateFlow<String?> = state.toast
    val showSettingsSheet: StateFlow<Boolean> = state.showSettingsSheet
    val showLicensesDialog: StateFlow<Boolean> = state.showLicensesDialog
    val showNewGameSheet: StateFlow<Boolean> = state.showNewGameSheet
    val showGamesSheet: StateFlow<Boolean> = state.showGamesSheet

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
                    saved.threads, saved.hashMb, saved.limitStrength,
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
                    GameBridge.restoreGame(recent.toGameExportDto())
                } else {
                    GameBridge.newGame(runtime.newUuid(), "Analysis", false, 0, saved.oppElo, false, false)
                }

                if (parsed != null) {
                    state.hydrateSavedReviewForCurrentBranch(parsed)
                    if (recent == null) state.persistCurrentGameLocked()
                }
                state.refreshSavedGamesLocked()
                state.refreshAllLegalMovesLocked()
            }
            learn.refreshLessons()
            train.refreshPuzzleThemes()
            train.refreshOpeningHub()
            progress.refreshProgress()
            engine.startEngines()
        }
    }

    fun selectTab(tab: AppTab) {
        state._tab.value = tab
        if (tab == AppTab.LEARN && state._lessons.value.isEmpty()) learn.refreshLessons()
        if (tab == AppTab.TRAIN && state._puzzleThemes.value.isEmpty()) train.refreshPuzzleThemes()
        if (tab == AppTab.PROGRESS) progress.refreshProgress()
    }

    fun selectPlayPanelTab(panelTab: PlayPanelTab) {
        state._playPanelTab.value = panelTab
    }

    fun clearToast() {
        state._toast.value = null
    }

    fun showToast(msg: String) {
        state._toast.value = msg
    }

    fun openSettingsSheet(open: Boolean) {
        state._showSettingsSheet.value = open
    }

    fun openLicensesDialog(open: Boolean) {
        state._showLicensesDialog.value = open
    }

    fun openNewGameSheet(open: Boolean) {
        state._showNewGameSheet.value = open
    }

    fun openGamesSheet(open: Boolean) {
        state._showGamesSheet.value = open
        if (open) viewModelScope.launch(runtime.stateDispatcher) { state.refreshSavedGamesLocked() }
    }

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
