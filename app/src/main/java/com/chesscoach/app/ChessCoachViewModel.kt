package com.chesscoach.app

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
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
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.BridgeParser
import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.FocusOutcome
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.GuidedReviewItem
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.ImportValidationDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto
import com.chesscoach.app.nativebridge.NativeBridge
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.PosAnalysisLineDto
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.sqToUci
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

enum class AppTab(val label: String) {
    PLAY("Play"),
    LEARN("Learn"),
    TRAIN("Train"),
    PROGRESS("Progress"),
}

enum class PlayPanelTab(val label: String) {
    SUMMARY("Summary"),
    COACH("Coach"),
    MOVES("Moves"),
    ASK("Ask"),
}

enum class TrainSection(val label: String) {
    PUZZLES("Puzzles"),
    QUIZ("Quiz"),
    MISTAKES("My mistakes"),
    THREATS("Spot the threat"),
    OPENINGS("Opening repair"),
}

data class PendingConfirmMove(
    val from: Int,
    val to: Int,
    val promoChar: Char?,
    val uci: String,
    val prevFen: String,
)

data class PendingSafetyWarning(
    val uci: String,
    val prevFen: String,
)

data class ActiveMistakeDeckSession(
    val queue: List<MistakeDrillItem>,
    val index: Int,
    val updateSchedule: Boolean,
    val fromCurrentGame: Boolean,
) {
    val current: MistakeDrillItem? get() = queue.getOrNull(index)
}

class ChessCoachViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    private val gameStore = GameStore(app.filesDir)
    private val drillStore = DrillDeckStore(app.filesDir)
    private val backupManager = BackupManager(app, settingsStore, gameStore, drillStore)

    // Task 3: 3 dedicated single-thread executors so UI/state never waits on Stockfish!
    private val stateExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-state") }
    private val coachExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-coach") }
    private val oppExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-opponent") }
    private val stateDispatcher = stateExecutor.asCoroutineDispatcher()
    private val coachDispatcher = coachExecutor.asCoroutineDispatcher()
    private val oppDispatcher = oppExecutor.asCoroutineDispatcher()

    private val stockfishPath: String =
        File(app.applicationInfo.nativeLibraryDir, "libstockfish.so").absolutePath

    private val _tab = MutableStateFlow(AppTab.PLAY)
    val tab: StateFlow<AppTab> = _tab.asStateFlow()

    private val _trainSection = MutableStateFlow(TrainSection.PUZZLES)
    val trainSection: StateFlow<TrainSection> = _trainSection.asStateFlow()

    private val _settings = MutableStateFlow(CoachSettings())
    val settings: StateFlow<CoachSettings> = _settings.asStateFlow()

    private val _savedGames = MutableStateFlow<List<SavedGameRecord>>(emptyList())
    val savedGames: StateFlow<List<SavedGameRecord>> = _savedGames.asStateFlow()

    private val _snapshot = MutableStateFlow(SessionSnapshot())
    val snapshot: StateFlow<SessionSnapshot> = _snapshot.asStateFlow()

    private val _allLegalMoves = MutableStateFlow<List<LegalMoveDto>>(emptyList())

    private val _selectedSq = MutableStateFlow(-1)
    val selectedSq: StateFlow<Int> = _selectedSq.asStateFlow()

    private val _legalFromSelected = MutableStateFlow<List<LegalMoveDto>>(emptyList())
    val legalFromSelected: StateFlow<List<LegalMoveDto>> = _legalFromSelected.asStateFlow()

    private val _pendingPromo = MutableStateFlow<Pair<Int, Int>?>(null)
    val pendingPromo: StateFlow<Pair<Int, Int>?> = _pendingPromo.asStateFlow()

    // Task 19 & 20: Play-mode overlays
    private val _safetyNetEnabled = MutableStateFlow(false)
    val safetyNetEnabled: StateFlow<Boolean> = _safetyNetEnabled.asStateFlow()

    private val _pendingConfirmMove = MutableStateFlow<PendingConfirmMove?>(null)
    val pendingConfirmMove: StateFlow<PendingConfirmMove?> = _pendingConfirmMove.asStateFlow()

    private val _pendingSafetyWarning = MutableStateFlow<PendingSafetyWarning?>(null)
    val pendingSafetyWarning: StateFlow<PendingSafetyWarning?> = _pendingSafetyWarning.asStateFlow()

    private val _engineError = MutableStateFlow<String?>(null)
    val engineError: StateFlow<String?> = _engineError.asStateFlow()

    private val _opponentError = MutableStateFlow<String?>(null)
    val opponentError: StateFlow<String?> = _opponentError.asStateFlow()

    private val _engineName = MutableStateFlow("")
    val engineName: StateFlow<String> = _engineName.asStateFlow()

    private val _engineThinking = MutableStateFlow(false)
    val engineThinking: StateFlow<Boolean> = _engineThinking.asStateFlow()

    private val _liveEvaluating = MutableStateFlow(false)
    val liveEvaluating: StateFlow<Boolean> = _liveEvaluating.asStateFlow()

    private var liveEvalJob: kotlinx.coroutines.Job? = null
    private val pendingReviewQueue = ArrayDeque<Triple<Int, Int, Boolean>>()

    private val _reviewProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val reviewProgress: StateFlow<Pair<Int, Int>?> = _reviewProgress.asStateFlow()

    private val _hint = MutableStateFlow<HintDto?>(null)
    val hint: StateFlow<HintDto?> = _hint.asStateFlow()

    private val _posAnalysis = MutableStateFlow<PosAnalysisDto?>(null)
    val posAnalysis: StateFlow<PosAnalysisDto?> = _posAnalysis.asStateFlow()

    private val _threatsHtml = MutableStateFlow<String?>(null)
    val threatsHtml: StateFlow<String?> = _threatsHtml.asStateFlow()

    private val _summary = MutableStateFlow<GameSummaryDto?>(null)
    val summary: StateFlow<GameSummaryDto?> = _summary.asStateFlow()

    private val _askHistory = MutableStateFlow<List<AskChatItem>>(emptyList())
    val askHistory: StateFlow<List<AskChatItem>> = _askHistory.asStateFlow()

    private val _askLoading = MutableStateFlow(false)
    val askLoading: StateFlow<Boolean> = _askLoading.asStateFlow()

    private val _playPanelTab = MutableStateFlow(PlayPanelTab.COACH)
    val playPanelTab: StateFlow<PlayPanelTab> = _playPanelTab.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    // Learning & training states
    private val _lessons = MutableStateFlow<List<LessonSummaryDto>>(emptyList())
    val lessons: StateFlow<List<LessonSummaryDto>> = _lessons.asStateFlow()

    private val _activeLesson = MutableStateFlow<LessonDetailDto?>(null)
    val activeLesson: StateFlow<LessonDetailDto?> = _activeLesson.asStateFlow()

    private val _puzzleThemes = MutableStateFlow<List<PuzzleThemeDto>>(emptyList())
    val puzzleThemes: StateFlow<List<PuzzleThemeDto>> = _puzzleThemes.asStateFlow()

    private val _puzzleTotalCount = MutableStateFlow(186)
    val puzzleTotalCount: StateFlow<Int> = _puzzleTotalCount.asStateFlow()

    private val _activePuzzle = MutableStateFlow<PuzzleDto?>(null)
    val activePuzzle: StateFlow<PuzzleDto?> = _activePuzzle.asStateFlow()

    private val _selectedPuzzleTheme = MutableStateFlow("any")
    val selectedPuzzleTheme: StateFlow<String> = _selectedPuzzleTheme.asStateFlow()

    private val _quizQuestions = MutableStateFlow<List<QuizQuestionDto>>(emptyList())
    val quizQuestions: StateFlow<List<QuizQuestionDto>> = _quizQuestions.asStateFlow()

    private val _progress = MutableStateFlow(ProgressDto())
    val progress: StateFlow<ProgressDto> = _progress.asStateFlow()

    // Tasks 12, 16, 18: Drill deck states
    private val _drills = MutableStateFlow(DrillDeckState())
    val drills: StateFlow<DrillDeckState> = _drills.asStateFlow()

    private val _mistakeDeckSession = MutableStateFlow<ActiveMistakeDeckSession?>(null)
    val mistakeDeckSession: StateFlow<ActiveMistakeDeckSession?> = _mistakeDeckSession.asStateFlow()

    private val _threatDeckQueue = MutableStateFlow<List<ThreatDrillItem>>(emptyList())
    val threatDeckQueue: StateFlow<List<ThreatDrillItem>> = _threatDeckQueue.asStateFlow()

    private val _threatUpdateSchedule = MutableStateFlow(true)
    val threatUpdateSchedule: StateFlow<Boolean> = _threatUpdateSchedule.asStateFlow()

    private val _openingDeckQueue = MutableStateFlow<List<OpeningDrillItem>>(emptyList())
    val openingDeckQueue: StateFlow<List<OpeningDrillItem>> = _openingDeckQueue.asStateFlow()

    private val _openingUpdateSchedule = MutableStateFlow(true)
    val openingUpdateSchedule: StateFlow<Boolean> = _openingUpdateSchedule.asStateFlow()

    // Task 13: Guided review overlay state
    private val _guidedReviewItems = MutableStateFlow<List<GuidedReviewItem>>(emptyList())
    val guidedReviewItems: StateFlow<List<GuidedReviewItem>> = _guidedReviewItems.asStateFlow()

    private val _showGuidedReview = MutableStateFlow(false)
    val showGuidedReview: StateFlow<Boolean> = _showGuidedReview.asStateFlow()

    // Task 15: Single Focus theme & outcome
    private val _activeFocus = MutableStateFlow<FocusInfo?>(null)
    val activeFocus: StateFlow<FocusInfo?> = _activeFocus.asStateFlow()

    private val _focusOutcome = MutableStateFlow<FocusOutcome?>(null)
    val focusOutcome: StateFlow<FocusOutcome?> = _focusOutcome.asStateFlow()

    // Sheets / Dialogs
    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showLicensesDialog = MutableStateFlow(false)
    val showLicensesDialog: StateFlow<Boolean> = _showLicensesDialog.asStateFlow()

    private val _showNewGameSheet = MutableStateFlow(false)
    val showNewGameSheet: StateFlow<Boolean> = _showNewGameSheet.asStateFlow()

    private val _showGamesSheet = MutableStateFlow(false)
    val showGamesSheet: StateFlow<Boolean> = _showGamesSheet.asStateFlow()

    // Computer playback controls (pause/delay apply to CvC only; custom move applies to PvC/CvP/CvC)
    private val _autoPlayEngines = MutableStateFlow(true)
    val autoPlayEngines: StateFlow<Boolean> = _autoPlayEngines.asStateFlow()

    private val _engineDelayMs = MutableStateFlow(450)
    val engineDelayMs: StateFlow<Int> = _engineDelayMs.asStateFlow()

    private val _customMoveForEngine = MutableStateFlow(false)
    val customMoveForEngine: StateFlow<Boolean> = _customMoveForEngine.asStateFlow()

    private fun shouldAutoPlayEngineTurn(snap: SessionSnapshot): Boolean {
        if (!snap.isEngineTurn || snap.gameOver || snap.cursor != snap.totalPlies) return false
        if (_customMoveForEngine.value) return false
        return if (snap.isCvC) _autoPlayEngines.value else true
    }

    private fun lastMoverIsEngine(snap: SessionSnapshot): Boolean {
        if (snap.totalPlies <= 0 || snap.cursor != snap.totalPlies) return false
        val prevSide = 1 - snap.stm
        return if (prevSide == 0) snap.whiteIsEngine else snap.blackIsEngine
    }

    private var pendingCvCDelayJob: Job? = null
    private var autoHintJob: Job? = null
    @Volatile
    private var lastAutoHintKey: String? = null

    @Volatile
    private var reviewInterruptedByPause = false

    @Volatile
    private var reviewSessionId: Int = -1

    init {
        NativeBridge.setReviewProgressListener { cur, total ->
            if (reviewSessionId == _snapshot.value.sessionId) {
                _reviewProgress.value = cur to total
            }
        }
        viewModelScope.launch {
            val saved = settingsStore.settingsFlow.first().normalized()
            _settings.value = saved
            _autoPlayEngines.value = saved.cvcAutoPlay
            _engineDelayMs.value = saved.oppMs
            withContext(stateDispatcher) {
                copyOpeningAssetsIfNeeded(app)
                NativeBridge.nativeInit(app.filesDir.absolutePath)
                NativeBridge.nativeSetSettings(
                    saved.depth, saved.oppElo,
                    saved.liveCoaching, saved.showArrows, saved.explainTerms,
                    saved.multiPv, saved.searchTimeMs, saved.oppMs,
                    saved.threads, saved.hashMb, saved.limitStrength
                )
                NativeBridge.nativeSetLevel(saved.level)

                val (loadedDrills, drillErr) = drillStore.load()
                _drills.value = loadedDrills
                if (drillErr != null) _toast.value = drillErr

                val (recent, badGames) = gameStore.mostRecentGame()
                if (badGames > 0) {
                    _toast.value = "Some saved game files could not be read and were moved aside."
                }

                val snapJson = if (recent != null) {
                    restoreGameJson(recent)
                } else {
                    NativeBridge.nativeNewGame(newUuid(), "Analysis", false, 0, saved.oppElo, false, false)
                }

                val parsed = BridgeParser.parseSnapshot(snapJson)
                if (parsed != null) {
                    applySnapshot(parsed)
                    if (recent == null) persistCurrentGameLocked()
                }
                refreshSavedGamesLocked()
                refreshAllLegalMovesLocked()
            }
            refreshContentLists()
            startEngines()
        }
    }

    private fun copyOpeningAssetsIfNeeded(app: Application) {
        val outDir = File(app.filesDir, "openings")
        if (!outDir.exists()) outDir.mkdirs()
        val files = listOf("a.tsv", "b.tsv", "c.tsv", "d.tsv", "e.tsv")
        for (name in files) {
            val target = File(outDir, name)
            if (target.exists() && target.length() > 0L) continue
            runCatching {
                app.assets.open("openings/$name").use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
        }
    }

    private fun newUuid(): String = UUID.randomUUID().toString()

    private fun safeJsonObject(json: String): JSONObject? = try {
        JSONObject(json)
    } catch (_: Exception) {
        null
    }

    private fun restoreGameJson(rec: SavedGameRecord): String = if (rec.hasControllers) {
        NativeBridge.nativeRestoreGameWithControllers(
            rec.id, rec.title, rec.mode, rec.human, rec.analyseAs,
            rec.startFen, rec.uciMoves.toTypedArray(), rec.result, rec.resigned,
            rec.isVariation, rec.branchPly, rec.assisted, rec.excludedFromProgress,
            rec.whiteName, rec.blackName, rec.eventName, -1,
            rec.whiteIsEngine, rec.blackIsEngine,
            rec.whiteElo, rec.blackElo,
            rec.whiteLimitStrength, rec.blackLimitStrength
        )
    } else {
        NativeBridge.nativeRestoreGame(
            rec.id, rec.title, rec.mode, rec.human, rec.analyseAs,
            rec.startFen, rec.uciMoves.toTypedArray(), rec.result, rec.resigned,
            rec.isVariation, rec.branchPly, rec.assisted, rec.excludedFromProgress,
            rec.whiteName, rec.blackName, rec.eventName, -1
        )
    }

    private fun applySnapshot(snap: SessionSnapshot) {
        _snapshot.value = snap
        updateFocusOutcome(snap)
    }

    private fun isCurrentSession(sessionId: Int): Boolean =
        _snapshot.value.sessionId == sessionId

    private fun persistCurrentGameLocked() {
        runCatching {
            val raw = NativeBridge.nativeExportGame()
            val o = JSONObject(raw)
            if (!o.optBoolean("ok", false)) return
            val rec = SavedGameRecord.fromJson(o)
            gameStore.saveGame(rec)
        }
    }

    private fun refreshSavedGamesLocked() {
        val res = gameStore.listGames()
        _savedGames.value = res.games
    }

    private fun refreshAllLegalMovesLocked() {
        val snap = _snapshot.value
        val seq = BridgeParser.parseLegalMovesSeq(
            NativeBridge.nativeLegalMovesForFenAndMoves(snap.fen, emptyArray())
        )
        _allLegalMoves.value = if (seq.ok) seq.moves else emptyList()
    }

    private fun computeActiveFocus(progress: ProgressDto): FocusInfo? {
        val ranked = listOf(
            "hung_piece" to "Watch for hanging pieces",
            "ignored_threat" to "Spot opponent threats",
            "allowed_mate" to "Check for mate threats",
            "bad_trade" to "Check trades before taking",
        )
        for ((theme, prompt) in ranked) {
            val w = progress.weaknesses.firstOrNull { it.theme == theme && it.count >= 2 }
            if (w != null) {
                return FocusInfo(theme = theme, title = w.title, shortPrompt = prompt, count = w.count)
            }
        }
        return null
    }

    private fun updateFocusOutcome(snap: SessionSnapshot) {
        val focus = _activeFocus.value
        if (focus == null || !snap.moves.any { it.reviewed }) {
            _focusOutcome.value = null
            return
        }
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs
        val broken = snap.moves.filter { m ->
            m.reviewed &&
                isFlaggedCls(m.cls) &&
                m.theme == focus.theme &&
                (userSide < 0 || m.stm == userSide)
        }
        _focusOutcome.value = FocusOutcome(focus = focus, brokenMoves = broken)
    }

    // ---- Navigation / Sheets
    fun selectTab(tab: AppTab) {
        _tab.value = tab
        if (tab == AppTab.LEARN) refreshLessons()
        if (tab == AppTab.PROGRESS) refreshProgress()
        if (tab == AppTab.TRAIN) refreshDrills()
    }

    fun selectTrainSection(section: TrainSection) {
        _trainSection.value = section
    }

    fun selectPlayPanelTab(panelTab: PlayPanelTab) {
        _playPanelTab.value = panelTab
    }

    fun clearToast() { _toast.value = null }
    fun showToast(msg: String) { _toast.value = msg }

    fun openSettingsSheet(open: Boolean) { _showSettingsSheet.value = open }
    fun openLicensesDialog(open: Boolean) { _showLicensesDialog.value = open }
    fun openNewGameSheet(open: Boolean) { _showNewGameSheet.value = open }
    fun openGamesSheet(open: Boolean) {
        if (open) {
            viewModelScope.launch(stateDispatcher) { refreshSavedGamesLocked() }
        }
        _showGamesSheet.value = open
    }

    fun setSafetyNetEnabled(enabled: Boolean) { _safetyNetEnabled.value = enabled }

    // ---- Engine Lifecycle
    fun startEngines() {
        viewModelScope.launch(coachDispatcher) {
            if (!File(stockfishPath).exists()) {
                _engineError.value = "Chess engine is unavailable on this device. Please reinstall the app or tap Retry."
                return@launch
            }
            val res = safeJsonObject(NativeBridge.nativeStartEngines(stockfishPath))
            val ok = res?.optBoolean("ok", false) == true
            _engineName.value = res?.optString("engineName").orEmpty()
            _engineError.value = if (ok) null else res?.optString("error", "Failed to start Stockfish") ?: "Failed to start Stockfish"
            withContext(stateDispatcher) {
                BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let(::applySnapshot)
            }
            if (ok) {
                if (reviewInterruptedByPause) {
                    reviewInterruptedByPause = false
                    runFullReview()
                } else {
                    maybeRequestOpponentMove()
                }
            }
        }
    }

    fun onAppBackgrounded() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        if (_reviewProgress.value != null) {
            reviewInterruptedByPause = true
        }
        viewModelScope.launch(stateDispatcher) {
            persistCurrentGameLocked()
            NativeBridge.nativeSaveProgress()
        }
    }

    fun onAppResumed() {
        viewModelScope.launch(stateDispatcher) {
            val st = safeJsonObject(NativeBridge.nativeEngineStatus()) ?: return@launch
            if (!st.optBoolean("coachReady", false) || !st.optBoolean("oppReady", false)) {
                if (File(stockfishPath).exists()) startEngines()
            } else if (reviewInterruptedByPause) {
                reviewInterruptedByPause = false
                runFullReview()
            } else {
                maybeRequestOpponentMove()
            }
        }
    }

    fun applyAndRestartEngines() {
        viewModelScope.launch {
            val current = settingsStore.current()
            _settings.value = current
            withContext(stateDispatcher) {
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

    // ---- Settings (Task 8, 11, 20)
    fun updateSettings(transform: (CoachSettings) -> CoachSettings) {
        viewModelScope.launch {
            val prev = _settings.value
            settingsStore.update(transform)
            val next = settingsStore.current()
            _settings.value = next
            _engineDelayMs.value = next.oppMs
            withContext(stateDispatcher) {
                NativeBridge.nativeSetSettings(
                    next.depth, next.oppElo,
                    next.liveCoaching, next.showArrows, next.explainTerms,
                    next.multiPv, next.searchTimeMs, next.oppMs,
                    next.threads, next.hashMb, next.limitStrength
                )
                NativeBridge.nativeSetLevel(next.level)
                BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let(::applySnapshot)
            }
            if (!next.autoHint && prev.autoHint) {
                autoHintJob?.cancel()
                autoHintJob = null
                lastAutoHintKey = null
            } else if (next.autoHint && (!prev.autoHint || next.autoHintShowArrow != prev.autoHintShowArrow)) {
                lastAutoHintKey = null
                maybeAutoHint(_snapshot.value)
            }
        }
    }

    fun setLevel(level: Int) {
        updateSettings { it.copy(level = level) }
        val snap = _snapshot.value
        if (snap.moves.any { it.reviewed } && snap.coachReady && _reviewProgress.value == null) {
            runFullReview()
        }
    }

    fun dismissSuggestedLevel(level: Int) {
        updateSettings { it.copy(dismissedSuggestedLevel = level) }
    }

    fun acceptSuggestedLevel(level: Int) {
        updateSettings { it.copy(level = level, dismissedSuggestedLevel = level) }
        refreshProgress()
    }

    // ---- Games CRUD (Tasks 2, 4, 5, 9, 17, 19)
    fun newGame(playMode: Boolean, humanColor: Int, safetyNet: Boolean = _safetyNetEnabled.value) {
        val s = _settings.value
        val wEngine = playMode && humanColor == 1
        val bEngine = playMode && humanColor == 0
        newGameWithControllers(
            whiteIsEngine = wEngine,
            blackIsEngine = bEngine,
            whiteElo = s.oppElo,
            blackElo = s.oppElo,
            whiteLimitStrength = s.limitStrength,
            blackLimitStrength = s.limitStrength,
            safetyNet = safetyNet,
        )
    }

    fun newGameWithControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean = _safetyNetEnabled.value,
    ) {
        val anyEngine = whiteIsEngine || blackIsEngine
        val isCvC = whiteIsEngine && blackIsEngine
        val singleHuman = whiteIsEngine != blackIsEngine
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        _safetyNetEnabled.value = singleHuman && safetyNet
        _showNewGameSheet.value = false
        _tab.value = AppTab.PLAY
        clearOverlays()
        _opponentError.value = null
        _summary.value = null
        _askHistory.value = emptyList()
        _reviewProgress.value = null
        _engineThinking.value = false
        _playPanelTab.value = PlayPanelTab.COACH

        val wElo = whiteElo.coerceIn(800, 3190)
        val bElo = blackElo.coerceIn(800, 3190)
        updateSettings {
            it.copy(
                whiteElo = wElo,
                blackElo = bElo,
                whiteLimitStrength = whiteLimitStrength,
                blackLimitStrength = blackLimitStrength,
                oppElo = if (singleHuman) (if (whiteIsEngine) wElo else bElo) else it.oppElo,
                limitStrength = if (singleHuman) (if (whiteIsEngine) whiteLimitStrength else blackLimitStrength) else it.limitStrength,
            )
        }

        val id = newUuid()
        fun cpuTag(elo: Int, lim: Boolean) = if (lim) "$elo" else "Max"
        val title = when {
            isCvC -> "CPU ${cpuTag(wElo, whiteLimitStrength)} vs CPU ${cpuTag(bElo, blackLimitStrength)}"
            whiteIsEngine -> "Black vs Stockfish (${cpuTag(wElo, whiteLimitStrength)})"
            blackIsEngine -> "White vs Stockfish (${cpuTag(bElo, blackLimitStrength)})"
            else -> "Player vs Player"
        }

        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val snap = BridgeParser.parseSnapshot(
                NativeBridge.nativeNewGameWithControllers(
                    id, title,
                    whiteIsEngine, blackIsEngine,
                    wElo, bElo,
                    whiteLimitStrength, blackLimitStrength,
                    false, isCvC || !singleHuman
                )
            )
            if (snap != null) {
                applySnapshot(snap)
                persistCurrentGameLocked()
                refreshSavedGamesLocked()
                refreshAllLegalMovesLocked()
                if (anyEngine && shouldAutoPlayEngineTurn(snap)) {
                    maybeRequestOpponentMove(manual = false)
                } else {
                    maybeAutoHint(snap)
                }
            }
        }
    }

    fun toggleAutoPlayEngines() {
        val next = !_autoPlayEngines.value
        _autoPlayEngines.value = next
        updateSettings { it.copy(cvcAutoPlay = next) }
        if (!next) {
            pendingCvCDelayJob?.cancel()
            pendingCvCDelayJob = null
        } else {
            val snap = _snapshot.value
            if (snap.isCvC && shouldAutoPlayEngineTurn(snap) && !_engineThinking.value) {
                maybeRequestOpponentMove(manual = false)
            }
        }
    }

    fun toggleCustomMoveForEngine() {
        val snap = _snapshot.value
        if (_customMoveForEngine.value) {
            _customMoveForEngine.value = false
            _selectedSq.value = -1
            _legalFromSelected.value = emptyList()
            if (shouldAutoPlayEngineTurn(snap)) {
                maybeRequestOpponentMove(manual = false)
            }
            return
        }
        if (!snap.hasEngineSide || snap.gameOver || snap.cursor != snap.totalPlies) return
        val canUndoPrevCpu = !snap.isEngineTurn && lastMoverIsEngine(snap)
        if (!snap.isEngineTurn && !canUndoPrevCpu) return

        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        clearOverlays()
        _opponentError.value = null
        _engineThinking.value = false
        _customMoveForEngine.value = true
        NativeBridge.nativeCancelActiveWork()

        if (canUndoPrevCpu) {
            viewModelScope.launch(stateDispatcher) {
                BridgeParser.parseSnapshot(NativeBridge.nativeUndo())?.let { undone ->
                    applySnapshot(undone)
                    persistCurrentGameLocked()
                    refreshSavedGamesLocked()
                    refreshAllLegalMovesLocked()
                    val sideName = if (undone.stm == 0) "White" else "Black"
                    _toast.value = "Custom move: play for $sideName"
                } ?: run {
                    _customMoveForEngine.value = false
                }
            }
        } else {
            viewModelScope.launch(stateDispatcher) {
                refreshAllLegalMovesLocked()
                val sideName = if (snap.stm == 0) "White" else "Black"
                _toast.value = "Custom move: play for $sideName"
            }
        }
    }

    fun setEngineDelayMs(delayMs: Int) {
        val clamped = delayMs.coerceIn(100, 15000)
        _engineDelayMs.value = clamped
        updateSettings { it.copy(oppMs = clamped, cvcDelayMs = clamped) }
    }

    fun cycleEngineDelayMs() {
        val list = CoachSettings.allowedCvcDelays
        val next = list.firstOrNull { it > _engineDelayMs.value } ?: list.first()
        setEngineDelayMs(next)
    }

    fun updateActiveControllers(
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean = _safetyNetEnabled.value,
    ) {
        val isCvC = whiteIsEngine && blackIsEngine
        val singleHuman = whiteIsEngine != blackIsEngine
        val wElo = whiteElo.coerceIn(800, 3190)
        val bElo = blackElo.coerceIn(800, 3190)

        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        _safetyNetEnabled.value = singleHuman && safetyNet
        _opponentError.value = null
        _engineThinking.value = false
        clearOverlays()
        updateSettings {
            it.copy(
                whiteElo = wElo,
                blackElo = bElo,
                whiteLimitStrength = whiteLimitStrength,
                blackLimitStrength = blackLimitStrength,
                oppElo = if (singleHuman) (if (whiteIsEngine) wElo else bElo) else it.oppElo,
                limitStrength = if (singleHuman) (if (whiteIsEngine) whiteLimitStrength else blackLimitStrength) else it.limitStrength,
            )
        }

        val modeLabel = when {
            isCvC -> "CPU vs CPU"
            whiteIsEngine -> "Black vs CPU"
            blackIsEngine -> "White vs CPU"
            else -> "Player vs Player"
        }

        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val snap = BridgeParser.parseSnapshot(
                NativeBridge.nativeConfigureControllers(
                    whiteIsEngine, blackIsEngine,
                    wElo, bElo,
                    whiteLimitStrength, blackLimitStrength,
                )
            )
            if (snap != null) {
                applySnapshot(snap)
                persistCurrentGameLocked()
                refreshSavedGamesLocked()
                refreshAllLegalMovesLocked()
                _toast.value = "Mode: $modeLabel"
                if (shouldAutoPlayEngineTurn(snap)) {
                    maybeRequestOpponentMove(manual = false)
                }
            }
        }
    }

    fun triggerManualEngineMove() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        _opponentError.value = null
        maybeRequestOpponentMove(manual = true)
    }

    fun openSavedGame(id: String) {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        _showGamesSheet.value = false
        _tab.value = AppTab.PLAY
        clearOverlays()
        _opponentError.value = null
        _summary.value = null
        _askHistory.value = emptyList()
        _reviewProgress.value = null
        _engineThinking.value = false
        _playPanelTab.value = PlayPanelTab.COACH

        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val (rec, err) = gameStore.loadGame(id)
            if (err != null) _toast.value = err
            if (rec == null) {
                refreshSavedGamesLocked()
                return@launch
            }
            val snapJson = restoreGameJson(rec)
            val snap = BridgeParser.parseSnapshot(snapJson)
            if (snap != null) {
                applySnapshot(snap)
                refreshAllLegalMovesLocked()
                if (shouldAutoPlayEngineTurn(snap)) {
                    maybeRequestOpponentMove(manual = false)
                }
            }
        }
    }

    fun deleteSavedGame(id: String) {
        viewModelScope.launch(stateDispatcher) {
            val deletingActive = (_snapshot.value.gameId == id)
            if (deletingActive) {
                NativeBridge.nativeCancelActiveWork()
            }
            gameStore.deleteGame(id)
            val list = gameStore.listGames().games
            _savedGames.value = list
            if (deletingActive) {
                clearOverlays()
                _summary.value = null
                _askHistory.value = emptyList()
                _reviewProgress.value = null
                _engineThinking.value = false
                _opponentError.value = null
                val next = list.firstOrNull()
                val snapJson = if (next != null) {
                    restoreGameJson(next)
                } else {
                    NativeBridge.nativeNewGame(newUuid(), "Analysis", false, 0, _settings.value.oppElo, false, false)
                }
                BridgeParser.parseSnapshot(snapJson)?.let {
                    applySnapshot(it)
                    if (next == null) {
                        persistCurrentGameLocked()
                        refreshSavedGamesLocked()
                    }
                    refreshAllLegalMovesLocked()
                }
            }
        }
    }

    // Task 17: Play from here (from reviewed position, excluded from progress)
    fun playFromHere() {
        val snap = _snapshot.value
        val userColor = when {
            snap.mode == "play" -> snap.human
            snap.analyseAs == 0 || snap.analyseAs == 1 -> snap.analyseAs
            else -> snap.stm
        }
        val fen = snap.fen
        val elo = _settings.value.oppElo
        val baseTitle = snap.gameTitle.removeSuffix(" (variation)")
        val title = "$baseTitle · from move ${((snap.cursor) / 2) + 1}"
        val id = newUuid()

        clearOverlays()
        _opponentError.value = null
        _summary.value = null
        _askHistory.value = emptyList()
        _reviewProgress.value = null
        _engineThinking.value = false
        _safetyNetEnabled.value = false
        _playPanelTab.value = PlayPanelTab.COACH

        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val res = NativeBridge.nativeStartFromPosition(id, title, fen, userColor, elo, false, true)
            val parsed = BridgeParser.parseSnapshot(res)
            if (parsed != null) {
                applySnapshot(parsed)
                persistCurrentGameLocked()
                refreshSavedGamesLocked()
                refreshAllLegalMovesLocked()
                if (shouldAutoPlayEngineTurn(parsed)) {
                    maybeRequestOpponentMove(manual = false)
                }
            } else {
                _toast.value = "Could not start from this position."
            }
        }
    }

    fun dismissCoachOverlay() {
        _hint.value = null
        _posAnalysis.value = null
        _threatsHtml.value = null
    }

    private fun clearOverlays() {
        autoHintJob?.cancel()
        autoHintJob = null
        lastAutoHintKey = null
        _selectedSq.value = -1
        _legalFromSelected.value = emptyList()
        _pendingPromo.value = null
        _pendingConfirmMove.value = null
        _pendingSafetyWarning.value = null
        _hint.value = null
        _posAnalysis.value = null
        _threatsHtml.value = null
    }

    // ---- Instant legality checks for unified ChessBoardCanvas (Task 6)
    fun canStartDragOnBoard(sq: Int): Boolean {
        val snap = _snapshot.value
        if (snap.previewing || _pendingConfirmMove.value != null || _pendingSafetyWarning.value != null) return false
        val customOverride = _customMoveForEngine.value && snap.isEngineTurn && !snap.gameOver && snap.cursor == snap.totalPlies
        if (snap.isCvC && !customOverride) return false
        val pc = snap.board.getOrNull(sq) ?: return false
        if (pc == '.') return false
        if (customOverride) return isPieceColor(pc, snap.stm)
        return if (snap.hasEngineSide) {
            !snap.gameOver &&
                snap.cursor == snap.totalPlies &&
                !snap.isEngineTurn &&
                isPieceColor(pc, snap.stm) &&
                !_engineThinking.value
        } else {
            isPieceColor(pc, snap.stm)
        }
    }

    fun isMoveLegalOnBoard(from: Int, to: Int): Boolean {
        val snap = _snapshot.value
        if (snap.previewing || _pendingConfirmMove.value != null || _pendingSafetyWarning.value != null) return false
        val customOverride = _customMoveForEngine.value && snap.isEngineTurn && !snap.gameOver && snap.cursor == snap.totalPlies
        if (snap.isCvC && !customOverride) return false
        if (snap.hasEngineSide && !customOverride) {
            if (snap.gameOver || snap.cursor != snap.totalPlies || snap.isEngineTurn || _engineThinking.value) {
                return false
            }
        }
        return _allLegalMoves.value.any { it.from == from && it.to == to }
    }

    fun onSquareTap(sq: Int) {
        val snap = _snapshot.value
        if (snap.previewing || _pendingConfirmMove.value != null || _pendingSafetyWarning.value != null) return
        val curSel = _selectedSq.value
        if (curSel >= 0 && sq != curSel) {
            val matching = _allLegalMoves.value.filter { it.from == curSel && it.to == sq }
            if (matching.isNotEmpty()) {
                if (matching.size > 1) {
                    _pendingPromo.value = curSel to sq
                } else {
                    handleLegalUserMove(curSel, sq, null, matching.first().uci)
                }
                return
            }
        }
        val pc = snap.board.getOrNull(sq) ?: '.'
        if (pc == '.') {
            _selectedSq.value = -1
            _legalFromSelected.value = emptyList()
            return
        }
        if (!canStartDragOnBoard(sq)) {
            if (curSel < 0) {
                _selectedSq.value = -1
                _legalFromSelected.value = emptyList()
            }
            return
        }
        _selectedSq.value = sq
        _legalFromSelected.value = _allLegalMoves.value.filter { it.from == sq }
    }

    fun onDragMove(from: Int, to: Int) {
        val snap = _snapshot.value
        if (snap.previewing || _pendingConfirmMove.value != null || _pendingSafetyWarning.value != null) return
        val matching = _allLegalMoves.value.filter { it.from == from && it.to == to }
        if (matching.isEmpty()) return
        if (matching.size > 1) {
            _pendingPromo.value = from to to
        } else {
            handleLegalUserMove(from, to, null, matching.first().uci)
        }
    }

    fun submitPromotion(promoChar: Char) {
        val pair = _pendingPromo.value ?: return
        _pendingPromo.value = null
        val uci = sqToUci(pair.first) + sqToUci(pair.second) + promoChar.lowercaseChar()
        handleLegalUserMove(pair.first, pair.second, promoChar.lowercaseChar(), uci)
    }

    fun cancelPromotion() {
        _pendingPromo.value = null
    }

    // Task 19 & 20 flow:
    // Promotion picker -> Confirm move (Play mode only) -> Safety net (Play mode only) -> Apply move!
    private fun handleLegalUserMove(from: Int, to: Int, promoChar: Char?, uci: String) {
        val snap = _snapshot.value
        _selectedSq.value = -1
        _legalFromSelected.value = emptyList()
        val customOverride = _customMoveForEngine.value && snap.isEngineTurn
        if (!customOverride && snap.whiteIsEngine != snap.blackIsEngine && _settings.value.confirmMove) {
            _pendingConfirmMove.value = PendingConfirmMove(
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
        val pm = _pendingConfirmMove.value ?: return
        _pendingConfirmMove.value = null
        checkSafetyOrSubmit(pm.prevFen, pm.uci)
    }

    fun cancelPendingMove() {
        _pendingConfirmMove.value = null
    }

    private fun checkSafetyOrSubmit(prevFen: String, uci: String) {
        val snap = _snapshot.value
        val customOverride = _customMoveForEngine.value && snap.isEngineTurn
        if (!customOverride && snap.whiteIsEngine != snap.blackIsEngine && _safetyNetEnabled.value) {
            viewModelScope.launch(stateDispatcher) {
                val res = safeJsonObject(NativeBridge.nativeCheckSafetyNet(prevFen, uci))
                if (res?.optBoolean("ok", false) == true && res.optBoolean("warn", false)) {
                    _pendingSafetyWarning.value = PendingSafetyWarning(uci = uci, prevFen = prevFen)
                } else {
                    applyUserMoveOnStateThread(uci, markAssisted = false)
                }
            }
            return
        }
        viewModelScope.launch(stateDispatcher) {
            applyUserMoveOnStateThread(uci, markAssisted = false)
        }
    }

    fun takeBackSafetyMove() {
        _pendingSafetyWarning.value = null
    }

    fun playThroughSafetyWarning() {
        val w = _pendingSafetyWarning.value ?: return
        _pendingSafetyWarning.value = null
        viewModelScope.launch(stateDispatcher) {
            applyUserMoveOnStateThread(w.uci, markAssisted = true)
        }
    }

    private fun applyUserMoveOnStateThread(uci: String, markAssisted: Boolean) {
        _hint.value = null
        _posAnalysis.value = null
        _threatsHtml.value = null
        _opponentError.value = null

        val prevInVariation = _snapshot.value.inVariation
        val isCustomEngineMove = _customMoveForEngine.value && _snapshot.value.isEngineTurn
        val raw = NativeBridge.nativeApplyUciMove(uci, !isCustomEngineMove)
        if (isCustomEngineMove) _customMoveForEngine.value = false

        val parsed = BridgeParser.parseSnapshot(raw) ?: return
        val finalSnap = if (markAssisted && !parsed.assisted) {
            val updatedJson = NativeBridge.nativeSetGameMeta(parsed.gameId, parsed.gameTitle, true, true)
            BridgeParser.parseSnapshot(updatedJson) ?: parsed
        } else parsed

        applySnapshot(finalSnap)
        persistCurrentGameLocked()
        refreshSavedGamesLocked()
        refreshAllLegalMovesLocked()

        if (!prevInVariation && finalSnap.inVariation) {
            _toast.value = "Started variation — original game is safe"
        }

        val ply = (finalSnap.cursor - 1).coerceAtLeast(0)
        val sid = finalSnap.sessionId
        if (!finalSnap.inVariation && finalSnap.gameOver && finalSnap.totalPlies >= 4 && finalSnap.coachReady) {
            runFullReview()
        } else {
            if (finalSnap.cursor > 0 && finalSnap.coachReady) {
                reviewPlyOnce(sid, ply, force = !finalSnap.inVariation)
            }
            if (!finalSnap.inVariation && shouldAutoPlayEngineTurn(finalSnap)) {
                maybeRequestOpponentMove(manual = false, delayBeforeMoveMs = 0L)
            } else {
                maybeAutoHint(finalSnap)
            }
        }
    }

    /**
     * Queues a single-shot engine search & move review for [ply] on coachDispatcher.
     * Drains sequentially so an opponent reply arriving immediately does not cancel
     * the human move's review. Never loops continuously.
     */
    private fun reviewPlyOnce(sid: Int, ply: Int, force: Boolean = false) {
        val snap = _snapshot.value
        if (!snap.coachReady || ply !in 0 until snap.totalPlies) return
        if (reviewSessionId == sid) return
        if (!force && snap.moves.getOrNull(ply)?.reviewed == true) return
        synchronized(pendingReviewQueue) {
            pendingReviewQueue.removeAll { it.first != sid }
            val existing = pendingReviewQueue.indexOfFirst { it.first == sid && it.second == ply }
            if (existing >= 0) {
                if (force) {
                    val prev = pendingReviewQueue.elementAt(existing)
                    if (!prev.third) {
                        pendingReviewQueue.removeAt(existing)
                        pendingReviewQueue.addLast(Triple(sid, ply, true))
                    }
                }
            } else {
                pendingReviewQueue.addLast(Triple(sid, ply, force))
            }
            if (liveEvalJob?.isActive == true) return
            liveEvalJob = viewModelScope.launch(coachDispatcher) {
                _liveEvaluating.value = true
                try {
                    while (true) {
                        val next = synchronized(pendingReviewQueue) {
                            if (pendingReviewQueue.isEmpty()) {
                                liveEvalJob = null
                                null
                            } else pendingReviewQueue.removeFirst()
                        } ?: break
                        val (qSid, qPly, qForce) = next
                        if (!isCurrentSession(qSid) || reviewSessionId == qSid) continue
                        val curSnap = _snapshot.value
                        if (qPly !in 0 until curSnap.totalPlies) continue
                        if (!qForce && curSnap.moves.getOrNull(qPly)?.reviewed == true) continue
                        val reviewedJson = NativeBridge.nativeReviewPly(qSid, qPly)
                        val rs = BridgeParser.parseSnapshot(reviewedJson)
                        if (rs != null && isCurrentSession(qSid)) {
                            applySnapshot(rs)
                            withContext(stateDispatcher) { persistCurrentGameLocked() }
                        }
                    }
                } finally {
                    synchronized(pendingReviewQueue) {
                        if (liveEvalJob === coroutineContext[kotlinx.coroutines.Job]) {
                            liveEvalJob = null
                        }
                    }
                    _liveEvaluating.value = false
                }
            }
        }
    }

    // Stockfish auto-move: always auto-plays in PvC/CvP; respects pause/delay in CvC only
    fun maybeRequestOpponentMove(manual: Boolean = false, delayBeforeMoveMs: Long = 0L) {
        val snap = _snapshot.value
        if (!snap.isEngineTurn || snap.gameOver || snap.cursor != snap.totalPlies) return
        if (!snap.oppReady || _engineThinking.value) return
        if (!manual && !shouldAutoPlayEngineTurn(snap)) return
        val sid = snap.sessionId
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null

        if (delayBeforeMoveMs > 0L && !manual) {
            pendingCvCDelayJob = viewModelScope.launch {
                kotlinx.coroutines.delay(delayBeforeMoveMs)
                pendingCvCDelayJob = null
                val latest = _snapshot.value
                if (isCurrentSession(sid) && shouldAutoPlayEngineTurn(latest) && !_engineThinking.value) {
                    launchOpponentMove(sid)
                }
            }
            return
        }
        launchOpponentMove(sid)
    }

    private fun launchOpponentMove(sid: Int) {
        val snap = _snapshot.value
        if (!snap.isEngineTurn || !snap.oppReady || _engineThinking.value || !isCurrentSession(sid)) return
        _opponentError.value = null
        _engineThinking.value = true
        viewModelScope.launch(oppDispatcher) {
            val json = NativeBridge.nativeRequestOpponentMove(sid)
            _engineThinking.value = false
            val o = safeJsonObject(json) ?: run {
                if (isCurrentSession(sid)) _opponentError.value = "Engine didn't reply"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                val updated = BridgeParser.parseSnapshot(json)
                if (updated != null && isCurrentSession(sid) && !_customMoveForEngine.value) {
                    withContext(stateDispatcher) {
                        applySnapshot(updated)
                        persistCurrentGameLocked()
                        refreshSavedGamesLocked()
                        refreshAllLegalMovesLocked()
                    }
                    if (updated.gameOver && updated.totalPlies >= 4 && updated.coachReady) {
                        runFullReview()
                    } else {
                        if (updated.totalPlies > 0 && updated.coachReady) {
                            reviewPlyOnce(sid, updated.totalPlies - 1, force = true)
                        }
                        if (shouldAutoPlayEngineTurn(updated)) {
                            maybeRequestOpponentMove(manual = false, delayBeforeMoveMs = 0L)
                        } else {
                            maybeAutoHint(updated)
                        }
                    }
                }
            } else if (!o.optBoolean("cancelled", false) && !o.optBoolean("skipped", false)) {
                if (isCurrentSession(sid)) {
                    _opponentError.value = "Engine didn't reply"
                }
            }
        }
    }

    fun retryOpponentMove() {
        _opponentError.value = null
        maybeRequestOpponentMove(manual = true)
    }

    // Task 9: Resign
    fun resign() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val snap = BridgeParser.parseSnapshot(NativeBridge.nativeResign()) ?: return@launch
            clearOverlays()
            _opponentError.value = null
            _engineThinking.value = false
            applySnapshot(snap)
            persistCurrentGameLocked()
            refreshSavedGamesLocked()
            refreshAllLegalMovesLocked()
            if (snap.totalPlies >= 4 && snap.coachReady) {
                runFullReview()
            }
        }
    }

    // Task 7, 12, 16, 18: Full review + populate mistake, threat, and opening repair decks
    fun runFullReview() {
        val snap = _snapshot.value
        if (snap.totalPlies == 0) {
            _toast.value = "Play some moves or load a PGN first."
            return
        }
        if (!snap.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val excluded = snap.excludedFromProgress || snap.assisted
        clearOverlays()
        synchronized(pendingReviewQueue) { pendingReviewQueue.clear() }
        reviewSessionId = sid
        _reviewProgress.value = 0 to snap.totalPlies
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeRunFullReview(sid)
            if (reviewSessionId == sid) {
                reviewSessionId = -1
                _reviewProgress.value = null
            }
            val o = safeJsonObject(json) ?: run {
                if (isCurrentSession(sid)) _toast.value = "Review error: invalid engine response"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                val reviewed = BridgeParser.parseSnapshot(json)
                if (reviewed != null && isCurrentSession(sid)) {
                    withContext(stateDispatcher) {
                        applySnapshot(reviewed)
                        val sum = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
                        _summary.value = sum
                        // Show dedicated Summary tab after full review completes
                        _playPanelTab.value = PlayPanelTab.SUMMARY
                        refreshAllLegalMovesLocked()
                        if (!excluded) {
                            harvestPostReviewDrillsLocked(reviewed)
                        }
                    }
                    refreshProgress()
                }
            } else if (!o.optBoolean("cancelled", false)) {
                _toast.value = "Review error: ${o.optString("error")}"
            }
        }
    }

    private fun harvestPostReviewDrillsLocked(snap: SessionSnapshot) {
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs

        // 1. Mistake deck (Task 12)
        val rawMistakes = safeJsonObject(NativeBridge.nativeGetMistakePuzzles())?.optJSONArray("puzzles")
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
        _drills.value = updated
    }

    // ---- Hint / Best moves / Threats / Ask / Navigation
    fun requestHint() {
        val snap = _snapshot.value
        if (!snap.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val expectedFen = snap.fen
        _posAnalysis.value = null
        _threatsHtml.value = null
        _playPanelTab.value = PlayPanelTab.COACH
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeGetHint(sid)
            val o = safeJsonObject(json) ?: return@launch
            if (!o.optBoolean("ok", false) || !isCurrentSession(sid) || _snapshot.value.fen != expectedFen) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let(::applySnapshot) }
            _hint.value = HintDto(
                level = o.optInt("level"),
                highlightSq = o.optInt("highlightSq", -1),
                san = o.optString("san"),
                evalText = o.optString("evalText"),
                reason = o.optString("reason"),
                line = o.optString("line"),
            )
        }
    }

    private fun maybeAutoHint(snap: SessionSnapshot) {
        val st = _settings.value
        if (!st.autoHint || !snap.coachReady) return
        if (snap.gameOver || snap.inVariation || snap.previewing) return
        if (snap.isCvC || snap.isEngineTurn || snap.cursor != snap.totalPlies) return
        if (_engineThinking.value || _reviewProgress.value != null) return
        if (!(snap.whiteIsEngine != snap.blackIsEngine || snap.mode == "free")) return

        val key = "${snap.sessionId}:${snap.fen}:${st.autoHintShowArrow}"
        if (lastAutoHintKey == key) return
        lastAutoHintKey = key
        val sid = snap.sessionId
        val wantArrow = st.autoHintShowArrow

        autoHintJob?.cancel()
        autoHintJob = viewModelScope.launch(coachDispatcher) {
            if (!_settings.value.autoHint) return@launch
            var o = safeJsonObject(NativeBridge.nativeGetHint(sid)) ?: return@launch
            if (!o.optBoolean("ok", false) || !isCurrentSession(sid) || !_settings.value.autoHint) return@launch
            if (wantArrow && o.optInt("level", 1) < 2) {
                val second = safeJsonObject(NativeBridge.nativeGetHint(sid))
                if (second != null && second.optBoolean("ok", false) && isCurrentSession(sid) && _settings.value.autoHint) {
                    o = second
                }
            }
            val latest = _snapshot.value
            if (
                !isCurrentSession(sid) ||
                !_settings.value.autoHint ||
                latest.fen != snap.fen ||
                latest.previewing ||
                latest.gameOver ||
                _posAnalysis.value != null ||
                _threatsHtml.value != null
            ) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let(::applySnapshot) }
            _hint.value = HintDto(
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
        val snap = _snapshot.value
        if (!snap.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val expectedFen = snap.fen
        _hint.value = null
        _threatsHtml.value = null
        _playPanelTab.value = PlayPanelTab.COACH
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeAnalyzePosition(sid)
            val o = safeJsonObject(json) ?: return@launch
            if (!o.optBoolean("ok", false) || !isCurrentSession(sid) || _snapshot.value.fen != expectedFen) return@launch
            val updatedSnap = o.optJSONObject("snapshot")?.toString() ?: NativeBridge.nativeSnapshot()
            BridgeParser.parseSnapshot(updatedSnap)?.let(::applySnapshot)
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
            _posAnalysis.value = PosAnalysisDto(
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
        val snap = _snapshot.value
        if (!snap.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        val sid = snap.sessionId
        val expectedFen = snap.fen
        _hint.value = null
        _posAnalysis.value = null
        _playPanelTab.value = PlayPanelTab.COACH
        _threatsHtml.value = "Calculating threats with Stockfish…"
        viewModelScope.launch(coachDispatcher) {
            val o = safeJsonObject(NativeBridge.nativeGetThreats()) ?: run {
                if (isCurrentSession(sid) && _snapshot.value.fen == expectedFen) _threatsHtml.value = null
                return@launch
            }
            if (!o.optBoolean("ok", false) || !isCurrentSession(sid) || _snapshot.value.fen != expectedFen || _threatsHtml.value == null) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let(::applySnapshot) }
            _threatsHtml.value = o.optString("html")
        }
    }

    fun showSummaryInCoach() {
        _playPanelTab.value = PlayPanelTab.SUMMARY
        viewModelScope.launch(stateDispatcher) {
            _summary.value = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
        }
    }

    fun askAboutMove(prompt: String) {
        _playPanelTab.value = PlayPanelTab.ASK
        askCoach(prompt)
    }

    fun askCoach(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val sid = _snapshot.value.sessionId
        _askHistory.update { it + AskChatItem(isUser = true, text = trimmed) }
        _askLoading.value = true
        viewModelScope.launch(stateDispatcher) {
            val needsEng = NativeBridge.nativeAskNeedsEngine(trimmed)
            val json = if (needsEng) {
                withContext(coachDispatcher) { NativeBridge.nativeAskCoach(sid, trimmed) }
            } else {
                NativeBridge.nativeAskCoach(sid, trimmed)
            }
            val o = safeJsonObject(json) ?: run {
                _askLoading.value = false
                return@launch
            }
            if (o.optBoolean("cancelled", false) || !isCurrentSession(sid)) {
                _askLoading.value = false
                return@launch
            }
            o.optJSONObject("snapshot")?.let {
                BridgeParser.parseSnapshot(it.toString())?.let(::applySnapshot)
            }
            val ans: AskAnswerDto = BridgeParser.parseAskAnswer(json)
            _askLoading.value = false
            _askHistory.update {
                it + AskChatItem(
                    isUser = false,
                    text = ans.html,
                    action = ans.action,
                    arg = ans.arg,
                    title = ans.title,
                    badgeColor = ans.badgeColor,
                    evalTag = ans.evalTag,
                    evalBefore = ans.evalBefore,
                    evalAfter = ans.evalAfter,
                    evalBeforePlain = ans.evalBeforePlain,
                    evalAfterPlain = ans.evalAfterPlain,
                    wpBefore = ans.wpBefore,
                    wpAfter = ans.wpAfter,
                    summary = ans.summary,
                    sections = ans.sections,
                    steps = ans.steps,
                    alts = ans.alts,
                    previewFen = ans.previewFen,
                    previewUcis = ans.previewUcis,
                    followUps = ans.followUps,
                )
            }
        }
    }

    fun undo() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        _opponentError.value = null
        _reviewProgress.value = null
        _engineThinking.value = false
        synchronized(pendingReviewQueue) { pendingReviewQueue.clear() }
        liveEvalJob?.cancel()
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeUndo())?.let { snap ->
                applySnapshot(snap)
                persistCurrentGameLocked()
                refreshSavedGamesLocked()
                refreshAllLegalMovesLocked()
                if (snap.statusNote.isNotEmpty()) _toast.value = snap.statusNote
                if (snap.cursor > 0) reviewPlyOnce(snap.sessionId, snap.cursor - 1)
                if (!snap.inVariation && shouldAutoPlayEngineTurn(snap)) {
                    maybeRequestOpponentMove(manual = false)
                } else {
                    maybeAutoHint(snap)
                }
            }
        }
    }

    fun goTo(ply: Int) {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeGoTo(ply))?.let {
                applySnapshot(it)
                refreshAllLegalMovesLocked()
                if (it.cursor > 0) reviewPlyOnce(it.sessionId, it.cursor - 1)
                maybeAutoHint(it)
            }
        }
    }

    fun goToNode(nodeId: Int) {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeGoToNode(nodeId))?.let {
                applySnapshot(it)
                refreshAllLegalMovesLocked()
                if (it.cursor > 0) reviewPlyOnce(it.sessionId, it.cursor - 1)
                maybeAutoHint(it)
            }
        }
    }

    fun returnToGame() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeReturnToGame())?.let {
                applySnapshot(it)
                refreshAllLegalMovesLocked()
                if (it.cursor > 0) reviewPlyOnce(it.sessionId, it.cursor - 1)
                maybeAutoHint(it)
            }
        }
    }

    fun deleteVariation() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeDeleteVariation())?.let {
                applySnapshot(it)
                refreshAllLegalMovesLocked()
                if (it.statusNote.isNotEmpty()) _toast.value = it.statusNote
                if (it.cursor > 0) reviewPlyOnce(it.sessionId, it.cursor - 1)
                maybeAutoHint(it)
            }
        }
    }

    fun stepBack() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepBack())?.let {
                applySnapshot(it)
                refreshAllLegalMovesLocked()
                if (it.cursor > 0) reviewPlyOnce(it.sessionId, it.cursor - 1)
            }
        }
    }

    fun stepFwd() {
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        _customMoveForEngine.value = false
        clearOverlays()
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepFwd())?.let {
                applySnapshot(it)
                refreshAllLegalMovesLocked()
                if (it.cursor > 0) reviewPlyOnce(it.sessionId, it.cursor - 1)
                maybeAutoHint(it)
            }
        }
    }

    fun flipBoard() {
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeFlip())?.let(::applySnapshot)
        }
    }

    fun toggleBestArrow() {
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeToggleBestArrow())?.let(::applySnapshot)
        }
    }

    fun startPreview(kind: String, ply: Int, altIndex: Int = 0, stepIdx: Int = 0) {
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStartPreview(kind, ply, altIndex, stepIdx))?.let(::applySnapshot)
        }
    }

    fun startPreviewLine(fen: String, ucis: List<String>, stepIdx: Int = 0) {
        if (ucis.isEmpty()) return
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(
                NativeBridge.nativeStartPreviewLine(fen, ucis.toTypedArray(), stepIdx)
            )?.let(::applySnapshot)
        }
    }

    fun stepPreview(delta: Int) {
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepPreview(delta))?.let(::applySnapshot)
        }
    }

    fun endPreview() {
        viewModelScope.launch(stateDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeEndPreview())?.let(::applySnapshot)
        }
    }

    // ---- PGN / FEN (Task 10)
    fun loadPgn(text: String, asSide: Int, isShareIntent: Boolean = false) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            _toast.value = "That isn't a PGN"
            return
        }
        if (com.chesscoach.app.ui.components.looksLikeFen(trimmed)) {
            loadFen(trimmed)
            return
        }
        val newId = newUuid()
        _customMoveForEngine.value = false
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val json = NativeBridge.nativeLoadPgn(newId, "", trimmed, asSide)
            val o = safeJsonObject(json) ?: run {
                _toast.value = "That isn't a PGN"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                clearOverlays()
                _opponentError.value = null
                _summary.value = null
                _askHistory.value = emptyList()
                _playPanelTab.value = PlayPanelTab.COACH
                _tab.value = AppTab.PLAY
                _showNewGameSheet.value = false
                BridgeParser.parseSnapshot(json)?.let { snap ->
                    applySnapshot(snap)
                    persistCurrentGameLocked()
                    refreshSavedGamesLocked()
                    refreshAllLegalMovesLocked()
                    if (snap.totalPlies > 0) {
                        val fullMoves = (snap.totalPlies + 1) / 2
                        _toast.value = "Imported $fullMoves moves · jumped to end"
                        if (snap.coachReady) runFullReview()
                    } else {
                        _toast.value = "Position loaded"
                        if (snap.coachReady) analyzePosition()
                    }
                }
            } else {
                _toast.value = if (isShareIntent) "That isn't a PGN" else o.optString("error", "That isn't a PGN")
            }
        }
    }

    fun loadFen(fen: String) {
        val newId = newUuid()
        _customMoveForEngine.value = false
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val json = NativeBridge.nativeLoadFen(newId, "Custom position", fen.trim())
            val o = safeJsonObject(json) ?: run {
                _toast.value = "Invalid FEN"
                return@launch
            }
            if (o.optBoolean("ok", false)) {
                clearOverlays()
                _opponentError.value = null
                _summary.value = null
                _askHistory.value = emptyList()
                _playPanelTab.value = PlayPanelTab.COACH
                _tab.value = AppTab.PLAY
                _showNewGameSheet.value = false
                BridgeParser.parseSnapshot(json)?.let { snap ->
                    applySnapshot(snap)
                    persistCurrentGameLocked()
                    refreshSavedGamesLocked()
                    refreshAllLegalMovesLocked()
                    if (snap.coachReady) analyzePosition()
                }
            } else {
                _toast.value = o.optString("error", "Invalid FEN")
            }
        }
    }

    fun loadPgnAndContinue(
        text: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int = _settings.value.whiteElo,
        blackElo: Int = _settings.value.blackElo,
        whiteLimitStrength: Boolean = _settings.value.whiteLimitStrength,
        blackLimitStrength: Boolean = _settings.value.blackLimitStrength,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            _toast.value = "That isn't a PGN"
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
        val newId = newUuid()
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val json = NativeBridge.nativeLoadPgn(newId, "", trimmed, -1)
            val o = safeJsonObject(json) ?: run {
                _toast.value = "That isn't a PGN"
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
                clearOverlays()
                _opponentError.value = null
                _summary.value = null
                _askHistory.value = emptyList()
                _playPanelTab.value = PlayPanelTab.COACH
                _tab.value = AppTab.PLAY
                _showNewGameSheet.value = false
                if (finalSnap != null) {
                    applySnapshot(finalSnap)
                    persistCurrentGameLocked()
                    refreshSavedGamesLocked()
                    refreshAllLegalMovesLocked()
                    val fullMoves = (finalSnap.totalPlies + 1) / 2
                    _toast.value = if (finalSnap.gameOver) {
                        "Loaded $fullMoves moves · game is already finished"
                    } else {
                        "Loaded $fullMoves moves · continuing as $modeLabel"
                    }
                    if (shouldAutoPlayEngineTurn(finalSnap)) {
                        maybeRequestOpponentMove(manual = false)
                    }
                }
            } else {
                _toast.value = o.optString("error", "That isn't a PGN")
            }
        }
    }

    fun loadFenAndContinue(
        fen: String,
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int = _settings.value.whiteElo,
        blackElo: Int = _settings.value.blackElo,
        whiteLimitStrength: Boolean = _settings.value.whiteLimitStrength,
        blackLimitStrength: Boolean = _settings.value.blackLimitStrength,
    ) {
        val trimmed = fen.trim()
        if (trimmed.isEmpty()) {
            _toast.value = "Invalid FEN"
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
        val newId = newUuid()
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            val json = NativeBridge.nativeLoadFen(newId, "Custom position", trimmed)
            val o = safeJsonObject(json) ?: run {
                _toast.value = "Invalid FEN"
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
                clearOverlays()
                _opponentError.value = null
                _summary.value = null
                _askHistory.value = emptyList()
                _playPanelTab.value = PlayPanelTab.COACH
                _tab.value = AppTab.PLAY
                _showNewGameSheet.value = false
                if (finalSnap != null) {
                    applySnapshot(finalSnap)
                    persistCurrentGameLocked()
                    refreshSavedGamesLocked()
                    refreshAllLegalMovesLocked()
                    _toast.value = if (finalSnap.gameOver) {
                        "Position loaded · game is already finished"
                    } else {
                        "Position loaded · continuing as $modeLabel"
                    }
                    if (shouldAutoPlayEngineTurn(finalSnap)) {
                        maybeRequestOpponentMove(manual = false)
                    }
                }
            } else {
                _toast.value = o.optString("error", "Invalid FEN")
            }
        }
    }

    suspend fun validateImport(text: String): ImportValidationDto = withContext(stateDispatcher) {
        BridgeParser.parseImportValidation(NativeBridge.nativeValidateImport(text))
    }

    suspend fun exportPgnText(annotated: Boolean): Result<String> = withContext(stateDispatcher) {
        val o = safeJsonObject(NativeBridge.nativeExportPgn(annotated))
            ?: return@withContext Result.failure(Exception("Could not export PGN"))
        if (o.optBoolean("ok", false)) Result.success(o.optString("pgn"))
        else Result.failure(Exception(o.optString("error", "Could not export PGN")))
    }

    // ---- Backup & Restore (Task 14)
    fun exportBackupZip(uri: Uri) {
        viewModelScope.launch(stateDispatcher) {
            persistCurrentGameLocked()
            NativeBridge.nativeSaveProgress()
            when (val res = backupManager.exportZip(uri)) {
                is BackupResult.Success -> _toast.value = res.message
                is BackupResult.Failure -> _toast.value = res.error
            }
        }
    }

    fun importBackupZip(uri: Uri) {
        NativeBridge.nativeCancelActiveWork()
        viewModelScope.launch(stateDispatcher) {
            when (val res = backupManager.importZip(uri)) {
                is BackupResult.Success -> {
                    NativeBridge.nativeReloadProgress()
                    val nextSettings = settingsStore.current()
                    _settings.value = nextSettings
                    _engineDelayMs.value = nextSettings.oppMs
                    NativeBridge.nativeSetSettings(
                        nextSettings.depth, nextSettings.oppElo,
                        nextSettings.liveCoaching, nextSettings.showArrows, nextSettings.explainTerms,
                        nextSettings.multiPv, nextSettings.searchTimeMs, nextSettings.oppMs,
                        nextSettings.threads, nextSettings.hashMb, nextSettings.limitStrength
                    )
                    NativeBridge.nativeSetLevel(nextSettings.level)
                    val (d, _) = drillStore.load()
                    _drills.value = d
                    refreshSavedGamesLocked()
                    val recent = _savedGames.value.firstOrNull()
                    val snapJson = if (recent != null) {
                        restoreGameJson(recent)
                    } else {
                        NativeBridge.nativeNewGame(newUuid(), "Analysis", false, 0, nextSettings.oppElo, false, false)
                    }
                    BridgeParser.parseSnapshot(snapJson)?.let {
                        applySnapshot(it)
                        refreshAllLegalMovesLocked()
                    }
                    refreshContentLists()
                    _toast.value = res.message
                }
                is BackupResult.Failure -> _toast.value = res.error
            }
        }
    }

    // ---- Drill helpers (Tasks 6, 12, 13, 16, 18)
    suspend fun getLegalMovesForFenAndMoves(startFen: String, uciMoves: List<String>): LegalMovesSeqDto =
        withContext(stateDispatcher) {
            BridgeParser.parseLegalMovesSeq(
                NativeBridge.nativeLegalMovesForFenAndMoves(startFen, uciMoves.toTypedArray())
            )
        }

    suspend fun getThreatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto? =
        withContext(stateDispatcher) {
            BridgeParser.parseThreatsAgainst(NativeBridge.nativeGetThreatsAgainst(fen, victimColor))
        }

    fun refreshDrills() {
        viewModelScope.launch(stateDispatcher) {
            val (d, _) = drillStore.load()
            _drills.value = d
        }
    }

    fun startDueMistakeDrills() {
        val due = _drills.value.dueMistakes()
        if (due.isEmpty()) {
            _toast.value = "No mistake reviews due right now."
            return
        }
        _mistakeDeckSession.value = ActiveMistakeDeckSession(queue = due, index = 0, updateSchedule = true, fromCurrentGame = false)
        _trainSection.value = TrainSection.MISTAKES
        _tab.value = AppTab.TRAIN
    }

    fun practiseAllActiveMistakes() {
        val items = _drills.value.activeMistakes()
        if (items.isEmpty()) {
            _toast.value = "No mistakes saved yet. Run Review game first."
            return
        }
        _mistakeDeckSession.value = ActiveMistakeDeckSession(queue = items, index = 0, updateSchedule = false, fromCurrentGame = false)
        _trainSection.value = TrainSection.MISTAKES
        _tab.value = AppTab.TRAIN
    }

    fun practiseGameMistakes() {
        val gameId = _snapshot.value.gameId
        val items = _drills.value.mistakes.filter { it.gameId == gameId }
        if (items.isEmpty()) {
            _toast.value = "No mistakes saved from this game."
            return
        }
        _mistakeDeckSession.value = ActiveMistakeDeckSession(queue = items, index = 0, updateSchedule = false, fromCurrentGame = true)
        _trainSection.value = TrainSection.MISTAKES
        _tab.value = AppTab.TRAIN
    }

    // NEVER calls nativeRecordPuzzleResult — deck drills never touch puzzle rating or streak!
    fun recordMistakeDeckOutcome(item: MistakeDrillItem, solved: Boolean) {
        val session = _mistakeDeckSession.value ?: return
        viewModelScope.launch(stateDispatcher) {
            val next = drillStore.recordMistakeOutcome(item.id, solved, session.updateSchedule)
            _drills.value = next
        }
    }

    fun advanceMistakeDeck() {
        _mistakeDeckSession.update { cur ->
            if (cur == null) null
            else if (cur.index + 1 < cur.queue.size) cur.copy(index = cur.index + 1)
            else null
        }
    }

    fun startThreatDrills(dueOnly: Boolean) {
        val list = if (dueOnly) _drills.value.dueThreats() else _drills.value.activeThreats()
        if (list.isEmpty()) return
        _threatUpdateSchedule.value = dueOnly
        _threatDeckQueue.value = list
        _trainSection.value = TrainSection.THREATS
        _tab.value = AppTab.TRAIN
    }

    fun recordThreatDeckOutcome(item: ThreatDrillItem, solved: Boolean) {
        val updateSched = _threatUpdateSchedule.value
        viewModelScope.launch(stateDispatcher) {
            _drills.value = drillStore.recordThreatOutcome(item.id, solved, updateSched)
        }
    }

    fun advanceThreatDeck() {
        _threatDeckQueue.update { it.drop(1) }
    }

    fun startOpeningDrills(dueOnly: Boolean) {
        val list = if (dueOnly) _drills.value.dueOpenings() else _drills.value.activeOpenings()
        if (list.isEmpty()) return
        _openingUpdateSchedule.value = dueOnly
        _openingDeckQueue.value = list
        _trainSection.value = TrainSection.OPENINGS
        _tab.value = AppTab.TRAIN
    }

    fun recordOpeningDeckOutcome(item: OpeningDrillItem, solved: Boolean) {
        val updateSched = _openingUpdateSchedule.value
        viewModelScope.launch(stateDispatcher) {
            _drills.value = drillStore.recordOpeningOutcome(item.id, solved, updateSched)
        }
    }

    fun advanceOpeningDeck() {
        _openingDeckQueue.update { it.drop(1) }
    }

    // Task 13: Guided review — up to 3 largest-drop flagged moves, in game order
    fun startGuidedReview() {
        val snap = _snapshot.value
        val userSide = if (snap.mode == "play") snap.human else snap.analyseAs
        val flagged = snap.moves.filter { m ->
            m.reviewed &&
                isFlaggedCls(m.cls) &&
                m.beforeFen.isNotBlank() &&
                m.bestUci.isNotBlank() &&
                (userSide < 0 || m.stm == userSide)
        }
        if (flagged.isEmpty()) {
            _toast.value = "No key mistakes found in this game."
            return
        }
        val top3 = flagged.sortedByDescending { it.drop }.take(3).sortedBy { it.ply }
        val mistakeByFen = _drills.value.mistakes.associateBy { it.fen }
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
        _guidedReviewItems.value = items
        _showGuidedReview.value = true
    }

    fun closeGuidedReview() {
        _showGuidedReview.value = false
    }

    // ---- Learn / Puzzles / Quiz / Progress (on cc-state so never blocked by Stockfish!)
    private fun refreshContentLists() {
        refreshLessons()
        refreshPuzzleThemes()
        refreshProgress()
        refreshDrills()
    }

    fun refreshLessons() {
        viewModelScope.launch(stateDispatcher) {
            _lessons.value = BridgeParser.parseLessons(NativeBridge.nativeGetLessons())
        }
    }

    fun openLesson(id: String) {
        viewModelScope.launch(stateDispatcher) {
            val detail = BridgeParser.parseLessonDetail(NativeBridge.nativeGetLessonDetail(id))
            if (detail != null) {
                _activeLesson.value = detail
                _tab.value = AppTab.LEARN
            }
        }
    }

    fun closeLesson() { _activeLesson.value = null }

    fun completeLesson(id: String) {
        viewModelScope.launch(stateDispatcher) {
            NativeBridge.nativeCompleteLesson(id)
            _lessons.value = BridgeParser.parseLessons(NativeBridge.nativeGetLessons())
            refreshProgress()
        }
    }

    private fun refreshPuzzleThemes() {
        viewModelScope.launch(stateDispatcher) {
            val (total, themes) = BridgeParser.parsePuzzleThemes(NativeBridge.nativeGetPuzzleThemes())
            _puzzleTotalCount.value = total
            _puzzleThemes.value = themes
        }
    }

    fun startPuzzleTheme(theme: String, switchToTab: Boolean = true) {
        _selectedPuzzleTheme.value = theme
        if (switchToTab) {
            _trainSection.value = TrainSection.PUZZLES
            _tab.value = AppTab.TRAIN
        }
        loadNextPuzzle(theme, "")
    }

    fun loadNextPuzzle(theme: String = _selectedPuzzleTheme.value, excludeId: String = _activePuzzle.value?.id ?: "") {
        viewModelScope.launch(stateDispatcher) {
            val json = NativeBridge.nativePickPuzzle(theme, excludeId)
            val o = safeJsonObject(json) ?: run {
                _toast.value = "No puzzle found"
                return@launch
            }
            val pz = o.optJSONObject("puzzle")
            if (o.optBoolean("ok", false) && pz != null) {
                _activePuzzle.value = BridgeParser.parsePuzzle(pz)
            } else {
                _toast.value = o.optString("error", "No puzzle found")
            }
        }
    }

    fun recordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) {
        viewModelScope.launch(stateDispatcher) {
            NativeBridge.nativeRecordPuzzleResult(puzzle.id, puzzle.themes.toTypedArray(), solved, puzzle.rating, hintsUsed)
            refreshProgress()
        }
    }

    fun startQuiz(kind: String, count: Int = 6, switchToTab: Boolean = true) {
        if (switchToTab) {
            _trainSection.value = TrainSection.QUIZ
            _tab.value = AppTab.TRAIN
        }
        viewModelScope.launch(stateDispatcher) {
            _quizQuestions.value = BridgeParser.parseQuiz(NativeBridge.nativeGenerateQuiz(kind, count))
        }
    }

    fun recordQuizResult(kind: String, score: Int, total: Int) {
        viewModelScope.launch(stateDispatcher) {
            NativeBridge.nativeRecordQuizResult(kind, score, total)
            refreshProgress()
        }
    }

    fun refreshProgress() {
        viewModelScope.launch(stateDispatcher) {
            val prog = BridgeParser.parseProgress(NativeBridge.nativeGetProgress())
            _progress.value = prog
            _activeFocus.value = computeActiveFocus(prog)
            updateFocusOutcome(_snapshot.value)
        }
    }

    fun handleActionLink(action: String, arg: String) {
        when (action) {
            "lesson" -> if (arg.isNotEmpty()) openLesson(arg) else selectTab(AppTab.LEARN)
            "puzzles" -> startPuzzleTheme(arg.ifEmpty { "any" })
            "quiz" -> startQuiz(arg.ifEmpty { "mixed" })
            "review" -> {
                selectTab(AppTab.PLAY)
                selectPlayPanelTab(PlayPanelTab.COACH)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pendingCvCDelayJob?.cancel()
        pendingCvCDelayJob = null
        NativeBridge.setReviewProgressListener(null)
        NativeBridge.nativeCancelActiveWork()
        NativeBridge.nativeStopEngines()
        stateExecutor.shutdownNow()
        coachExecutor.shutdownNow()
        oppExecutor.shutdownNow()
    }
}
