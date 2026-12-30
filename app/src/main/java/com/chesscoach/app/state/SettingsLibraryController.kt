package com.chesscoach.app.state

import android.net.Uri
import com.chesscoach.app.data.BackupManager
import com.chesscoach.app.data.BackupResult
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.DrillDeckStore
import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.nativebridge.BridgeResult
import com.chesscoach.app.nativebridge.EngineBridge
import com.chesscoach.app.nativebridge.GameBridge
import com.chesscoach.app.nativebridge.ImportBridge
import com.chesscoach.app.nativebridge.ImportValidationDto
import com.chesscoach.app.nativebridge.ProgressBridge
import com.chesscoach.app.ui.components.looksLikeFen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Manages settings sync, coaching level, PGN/FEN import/export, backup/restore & action links. */
class SettingsLibraryController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val settingsStore: SettingsStore,
    private val drillStore: DrillDeckStore,
    private val backupManager: BackupManager,
    private val engine: EngineLifecycleController,
    private val review: ReviewAnalysisController,
    private val learn: LearnController,
    private val train: TrainController,
    private val progress: ProgressController,
) {
    val settings: StateFlow<CoachSettings> = state.settings

    fun updateSettings(transform: (CoachSettings) -> CoachSettings) {
        scope.launch {
            val prev = state._settings.value
            settingsStore.update(transform)
            val next = settingsStore.current()
            state._settings.value = next
            state._engineDelayMs.value = next.oppMs
            withContext(runtime.stateDispatcher) {
                GameBridge.setSettings(
                    next.depth, next.oppElo,
                    next.liveCoaching, next.showArrows, next.explainTerms,
                    next.multiPv, next.searchTimeMs, next.oppMs,
                    next.threads, next.hashMb, next.limitStrength,
                )
                GameBridge.setLevel(next.level)
                GameBridge.snapshot()?.let(state::applySnapshot)
            }
            if (!next.autoHint && prev.autoHint) {
                state.autoHintJob?.cancel()
                state.autoHintJob = null
                state.lastAutoHintKey = null
            } else if (next.autoHint && (!prev.autoHint || next.autoHintShowArrow != prev.autoHintShowArrow)) {
                state.lastAutoHintKey = null
                review.maybeAutoHint(state._snapshot.value)
            }
        }
    }

    fun setLevel(level: Int) {
        updateSettings { it.copy(level = level) }
        val snap = state._snapshot.value
        if (snap.moves.any { it.reviewed } && snap.coachReady && state._reviewProgress.value == null) {
            review.runFullReview()
        }
    }

    fun dismissSuggestedLevel(level: Int) {
        updateSettings { it.copy(dismissedSuggestedLevel = level) }
    }

    fun acceptSuggestedLevel(level: Int) {
        updateSettings { it.copy(level = level, dismissedSuggestedLevel = level) }
        progress.refreshProgress()
    }

    fun loadPgn(text: String, asSide: Int, isShareIntent: Boolean = false) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            state._toast.value = "That isn't a PGN"
            return
        }
        if (looksLikeFen(trimmed)) {
            loadFen(trimmed)
            return
        }
        val newId = runtime.newUuid()
        state._customMoveForEngine.value = false
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = ImportBridge.loadPgn(newId, "", trimmed, asSide)) {
                is BridgeResult.Ok -> {
                    val snap = res.value
                    state.clearOverlays()
                    state._opponentError.value = null
                    state._summary.value = null
                    state._askHistory.value = emptyList()
                    state._playPanelTab.value = PlayPanelTab.COACH
                    state._tab.value = AppTab.PLAY
                    state._showNewGameSheet.value = false
                    state.applySnapshot(snap)
                    state.persistCurrentGameLocked()
                    state.refreshSavedGamesLocked()
                    state.refreshAllLegalMovesLocked()
                    if (snap.totalPlies > 0) {
                        val fullMoves = (snap.totalPlies + 1) / 2
                        state._toast.value = "Imported $fullMoves moves · jumped to end"
                        if (snap.coachReady) review.runFullReview()
                    } else {
                        state._toast.value = "Position loaded"
                        if (snap.coachReady) review.analyzePosition()
                    }
                }
                is BridgeResult.Err -> {
                    state._toast.value = if (isShareIntent) "That isn't a PGN" else res.message
                }
            }
        }
    }

    fun loadFen(fen: String) {
        val newId = runtime.newUuid()
        state._customMoveForEngine.value = false
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = ImportBridge.loadFen(newId, "Custom position", fen.trim())) {
                is BridgeResult.Ok -> {
                    val snap = res.value
                    state.clearOverlays()
                    state._opponentError.value = null
                    state._summary.value = null
                    state._askHistory.value = emptyList()
                    state._playPanelTab.value = PlayPanelTab.COACH
                    state._tab.value = AppTab.PLAY
                    state._showNewGameSheet.value = false
                    state.applySnapshot(snap)
                    state.persistCurrentGameLocked()
                    state.refreshSavedGamesLocked()
                    state.refreshAllLegalMovesLocked()
                    if (snap.coachReady) review.analyzePosition()
                }
                is BridgeResult.Err -> {
                    state._toast.value = res.message
                }
            }
        }
    }

    fun loadPgnAndContinue(
        text: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int = state._settings.value.whiteElo,
        blackElo: Int = state._settings.value.blackElo,
        whiteLimitStrength: Boolean = state._settings.value.whiteLimitStrength,
        blackLimitStrength: Boolean = state._settings.value.blackLimitStrength,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            state._toast.value = "That isn't a PGN"
            return
        }
        if (looksLikeFen(trimmed)) {
            loadFenAndContinue(
                trimmed, whiteIsEngine, blackIsEngine,
                whiteElo, blackElo, whiteLimitStrength, blackLimitStrength,
            )
            return
        }
        val wElo = whiteElo.coerceIn(800, 3190)
        val bElo = blackElo.coerceIn(800, 3190)
        val modeLabel = when {
            whiteIsEngine && blackIsEngine -> "CvC"
            whiteIsEngine -> "CvP"
            blackIsEngine -> "PvC"
            else -> "PvP"
        }
        val newId = runtime.newUuid()
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = ImportBridge.loadPgn(newId, "", trimmed, -1)) {
                is BridgeResult.Ok -> {
                    val loaded = res.value
                    if (loaded.totalPlies > 0) GameBridge.goTo(loaded.totalPlies)
                    val finalSnap = GameBridge.configureControllers(
                        whiteIsEngine, blackIsEngine,
                        wElo, bElo,
                        whiteLimitStrength, blackLimitStrength,
                    )
                    state.clearOverlays()
                    state._opponentError.value = null
                    state._summary.value = null
                    state._askHistory.value = emptyList()
                    state._playPanelTab.value = PlayPanelTab.COACH
                    state._tab.value = AppTab.PLAY
                    state._showNewGameSheet.value = false
                    if (finalSnap != null) {
                        state.applySnapshot(finalSnap)
                        state.persistCurrentGameLocked()
                        state.refreshSavedGamesLocked()
                        state.refreshAllLegalMovesLocked()
                        val fullMoves = (finalSnap.totalPlies + 1) / 2
                        state._toast.value = if (finalSnap.gameOver) {
                            "Loaded $fullMoves moves · game is already finished"
                        } else {
                            "Loaded $fullMoves moves · continuing as $modeLabel"
                        }
                        if (state.shouldAutoPlayEngineTurn(finalSnap)) {
                            engine.maybeRequestOpponentMove(manual = false)
                        }
                    }
                }
                is BridgeResult.Err -> {
                    state._toast.value = res.message
                }
            }
        }
    }

    fun loadFenAndContinue(
        fen: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int = state._settings.value.whiteElo,
        blackElo: Int = state._settings.value.blackElo,
        whiteLimitStrength: Boolean = state._settings.value.whiteLimitStrength,
        blackLimitStrength: Boolean = state._settings.value.blackLimitStrength,
    ) {
        val trimmed = fen.trim()
        if (trimmed.isEmpty()) {
            state._toast.value = "Invalid FEN"
            return
        }
        val wElo = whiteElo.coerceIn(800, 3190)
        val bElo = blackElo.coerceIn(800, 3190)
        val modeLabel = when {
            whiteIsEngine && blackIsEngine -> "CvC"
            whiteIsEngine -> "CvP"
            blackIsEngine -> "PvC"
            else -> "PvP"
        }
        val newId = runtime.newUuid()
        state.pendingCvCDelayJob?.cancel()
        state.pendingCvCDelayJob = null
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = ImportBridge.loadFen(newId, "Custom position", trimmed)) {
                is BridgeResult.Ok -> {
                    val finalSnap = GameBridge.configureControllers(
                        whiteIsEngine, blackIsEngine,
                        wElo, bElo,
                        whiteLimitStrength, blackLimitStrength,
                    )
                    state.clearOverlays()
                    state._opponentError.value = null
                    state._summary.value = null
                    state._askHistory.value = emptyList()
                    state._playPanelTab.value = PlayPanelTab.COACH
                    state._tab.value = AppTab.PLAY
                    state._showNewGameSheet.value = false
                    if (finalSnap != null) {
                        state.applySnapshot(finalSnap)
                        state.persistCurrentGameLocked()
                        state.refreshSavedGamesLocked()
                        state.refreshAllLegalMovesLocked()
                        state._toast.value = if (finalSnap.gameOver) {
                            "Position loaded · game is already finished"
                        } else {
                            "Position loaded · continuing as $modeLabel"
                        }
                        if (state.shouldAutoPlayEngineTurn(finalSnap)) {
                            engine.maybeRequestOpponentMove(manual = false)
                        }
                    }
                }
                is BridgeResult.Err -> {
                    state._toast.value = res.message
                }
            }
        }
    }

    suspend fun validateImport(text: String): ImportValidationDto = withContext(runtime.stateDispatcher) {
        ImportBridge.validate(text)
    }

    suspend fun exportPgnText(annotated: Boolean): Result<String> = withContext(runtime.stateDispatcher) {
        when (val res = ImportBridge.exportPgn(annotated)) {
            is BridgeResult.Ok -> Result.success(res.value)
            is BridgeResult.Err -> Result.failure(IllegalStateException(res.message))
        }
    }

    fun exportBackupZip(uri: Uri) {
        scope.launch(runtime.stateDispatcher) {
            state.persistCurrentGameLocked()
            ProgressBridge.save()
            when (val res = backupManager.exportZip(uri)) {
                is BackupResult.Success -> state._toast.value = res.message
                is BackupResult.Failure -> state._toast.value = res.error
            }
        }
    }

    fun importBackupZip(uri: Uri) {
        EngineBridge.cancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = backupManager.importZip(uri)) {
                is BackupResult.Success -> {
                    ProgressBridge.reload()
                    val nextSettings = settingsStore.current()
                    state._settings.value = nextSettings
                    state._engineDelayMs.value = nextSettings.oppMs
                    GameBridge.setSettings(
                        nextSettings.depth, nextSettings.oppElo,
                        nextSettings.liveCoaching, nextSettings.showArrows, nextSettings.explainTerms,
                        nextSettings.multiPv, nextSettings.searchTimeMs, nextSettings.oppMs,
                        nextSettings.threads, nextSettings.hashMb, nextSettings.limitStrength,
                    )
                    GameBridge.setLevel(nextSettings.level)
                    val (d, _) = drillStore.load()
                    state._drills.value = d
                    state.refreshSavedGamesLocked()
                    val recent = state._savedGames.value.firstOrNull()
                    val snap = if (recent != null) {
                        GameBridge.restoreGame(recent.toGameExportDto())
                    } else {
                        GameBridge.newGame(runtime.newUuid(), "Analysis", false, 0, nextSettings.oppElo, false, false)
                    }
                    snap?.let {
                        state.applySnapshot(it)
                        state.refreshAllLegalMovesLocked()
                    }
                    learn.refreshLessons()
                    train.refreshPuzzleThemes()
                    progress.refreshProgress()
                    state._toast.value = res.message
                }
                is BackupResult.Failure -> state._toast.value = res.error
            }
        }
    }

    fun handleActionLink(action: String, arg: String) {
        when (action) {
            "lesson" -> if (arg.isNotEmpty()) learn.openLesson(arg) else state._tab.value = AppTab.LEARN
            "puzzles" -> train.startPuzzleTheme(arg.ifEmpty { "any" })
            "quiz" -> train.startQuiz(arg.ifEmpty { "mixed" })
            "review" -> {
                state._tab.value = AppTab.PLAY
                state._playPanelTab.value = PlayPanelTab.COACH
            }
        }
    }
}
