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

/** Manages settings sync, coaching level, PGN/FEN import, backup/restore & action links. */
class SettingsLibraryController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val settingsStore: SettingsStore,
    private val drillStore: DrillDeckStore,
    private val backupManager: BackupManager,
    private val review: EngineReviewController,
    private val learn: LearnController,
    private val train: TrainController,
    private val progress: ProgressController,
) {
    // ---- Settings (Task 8, 11, 20)
    fun updateSettings(transform: (CoachSettings) -> CoachSettings) {
        scope.launch {
            val prev = state._settings.value
            settingsStore.update(transform)
            val next = settingsStore.current()
            state._settings.value = next
            state._engineDelayMs.value = next.oppMs
            withContext(runtime.stateDispatcher) {
                NativeBridge.nativeSetSettings(
                    next.depth, next.oppElo,
                    next.liveCoaching, next.showArrows, next.explainTerms,
                    next.multiPv, next.searchTimeMs, next.oppMs,
                    next.threads, next.hashMb, next.limitStrength
                )
                NativeBridge.nativeSetLevel(next.level)
                BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let(state::applySnapshot)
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


    // ---- PGN / FEN (Task 10)
    fun loadPgn(text: String, asSide: Int, isShareIntent: Boolean = false) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            state._toast.value = "That isn't a PGN"
            return
        }
        if (com.chesscoach.app.ui.components.looksLikeFen(trimmed)) {
            loadFen(trimmed)
            return
        }
        val newId = runtime.newUuid()
        state._customMoveForEngine.value = false
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val json = NativeBridge.nativeLoadPgn(newId, "", trimmed, asSide)
            val o = runtime.safeJsonObject(json) ?: run {
                state._toast.value = "That isn't a PGN"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                state.clearOverlays()
                state._opponentError.value = null
                state._summary.value = null
                state._askHistory.value = emptyList()
                state._playPanelTab.value = PlayPanelTab.COACH
                state._tab.value = AppTab.PLAY
                state._showNewGameSheet.value = false
                BridgeParser.parseSnapshot(json)?.let { snap ->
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
            } else {
                state._toast.value = if (isShareIntent) "That isn't a PGN" else o.optString("error", "That isn't a PGN")
            }
        }
    }

    fun loadFen(fen: String) {
        val newId = runtime.newUuid()
        state._customMoveForEngine.value = false
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val json = NativeBridge.nativeLoadFen(newId, "Custom position", fen.trim())
            val o = runtime.safeJsonObject(json) ?: run {
                state._toast.value = "Invalid FEN"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                state.clearOverlays()
                state._opponentError.value = null
                state._summary.value = null
                state._askHistory.value = emptyList()
                state._playPanelTab.value = PlayPanelTab.COACH
                state._tab.value = AppTab.PLAY
                state._showNewGameSheet.value = false
                BridgeParser.parseSnapshot(json)?.let { snap ->
                    state.applySnapshot(snap)
                    state.persistCurrentGameLocked()
                    state.refreshSavedGamesLocked()
                    state.refreshAllLegalMovesLocked()
                    if (snap.coachReady) review.analyzePosition()
                }
            } else {
                state._toast.value = o.optString("error", "Invalid FEN")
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
        if (com.chesscoach.app.ui.components.looksLikeFen(trimmed)) {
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
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val json = NativeBridge.nativeLoadPgn(newId, "", trimmed, -1)
            val o = runtime.safeJsonObject(json) ?: run {
                state._toast.value = "That isn't a PGN"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                val loaded = BridgeParser.parseSnapshot(json)
                if (loaded != null && loaded.totalPlies > 0) {
                    NativeBridge.nativeGoTo(loaded.totalPlies)
                }
                val finalSnap = BridgeParser.parseSnapshot(
                    NativeBridge.nativeConfigureControllers(
                        whiteIsEngine, blackIsEngine,
                        wElo, bElo,
                        whiteLimitStrength, blackLimitStrength,
                    )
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
                        review.maybeRequestOpponentMove(manual = false)
                    }
                }
            } else {
                state._toast.value = o.optString("error", "That isn't a PGN")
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
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            val json = NativeBridge.nativeLoadFen(newId, "Custom position", trimmed)
            val o = runtime.safeJsonObject(json) ?: run {
                state._toast.value = "Invalid FEN"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                val finalSnap = BridgeParser.parseSnapshot(
                    NativeBridge.nativeConfigureControllers(
                        whiteIsEngine, blackIsEngine,
                        wElo, bElo,
                        whiteLimitStrength, blackLimitStrength,
                    )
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
                        review.maybeRequestOpponentMove(manual = false)
                    }
                }
            } else {
                state._toast.value = o.optString("error", "Invalid FEN")
            }
        }
    }

    suspend fun validateImport(text: String): ImportValidationDto = withContext(runtime.stateDispatcher) {
        BridgeParser.parseImportValidation(NativeBridge.nativeValidateImport(text))
    }

    suspend fun exportPgnText(annotated: Boolean): Result<String> = withContext(runtime.stateDispatcher) {
        val o = runtime.safeJsonObject(NativeBridge.nativeExportPgn(annotated))
            ?: return@withContext Result.failure(Exception("Could not export PGN"))
        if (o.optBoolean("ok", false)) Result.success(o.optString("pgn"))
        else Result.failure(Exception(o.optString("error", "Could not export PGN")))
    }

    // ---- Backup & Restore (Task 14)
    fun exportBackupZip(uri: Uri) {
        scope.launch(runtime.stateDispatcher) {
            state.persistCurrentGameLocked()
            NativeBridge.nativeSaveProgress()
            when (val res = backupManager.exportZip(uri)) {
                is BackupResult.Success -> state._toast.value = res.message
                is BackupResult.Failure -> state._toast.value = res.error
            }
        }
    }

    fun importBackupZip(uri: Uri) {
        NativeBridge.nativeCancelActiveWork()
        scope.launch(runtime.stateDispatcher) {
            when (val res = backupManager.importZip(uri)) {
                is BackupResult.Success -> {
                    NativeBridge.nativeReloadProgress()
                    val nextSettings = settingsStore.current()
                    state._settings.value = nextSettings
                    state._engineDelayMs.value = nextSettings.oppMs
                    NativeBridge.nativeSetSettings(
                        nextSettings.depth, nextSettings.oppElo,
                        nextSettings.liveCoaching, nextSettings.showArrows, nextSettings.explainTerms,
                        nextSettings.multiPv, nextSettings.searchTimeMs, nextSettings.oppMs,
                        nextSettings.threads, nextSettings.hashMb, nextSettings.limitStrength
                    )
                    NativeBridge.nativeSetLevel(nextSettings.level)
                    val (d, _) = drillStore.load()
                    state._drills.value = d
                    state.refreshSavedGamesLocked()
                    val recent = state._savedGames.value.firstOrNull()
                    val snapJson = if (recent != null) {
                        runtime.restoreGameJson(recent)
                    } else {
                        NativeBridge.nativeNewGame(runtime.newUuid(), "Analysis", false, 0, nextSettings.oppElo, false, false)
                    }
                    BridgeParser.parseSnapshot(snapJson)?.let {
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
