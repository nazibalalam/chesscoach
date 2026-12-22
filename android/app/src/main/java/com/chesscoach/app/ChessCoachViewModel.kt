package com.chesscoach.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.SettingsStore
import com.chesscoach.app.nativebridge.AskAnswerDto
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.BridgeParser
import com.chesscoach.app.nativebridge.GameSummaryDto
import com.chesscoach.app.nativebridge.HintDto
import com.chesscoach.app.nativebridge.LegalMoveDto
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
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

enum class AppTab(val label: String) {
    PLAY("Play"),
    LEARN("Learn"),
    TRAIN("Train"),
}

enum class PlayPanelTab(val label: String) {
    COACH("Coach"),
    MOVES("Moves"),
    ASK("Ask"),
    SUMMARY("Summary"),
}

enum class TrainSection(val label: String) {
    PUZZLES("Puzzles"),
    QUIZ("Quiz"),
}

data class GameTabState(
    val id: String,
    val label: String,
    val snapshot: SessionSnapshot = SessionSnapshot(tabId = id),
    val selectedSq: Int = -1,
    val legalFromSelected: List<LegalMoveDto> = emptyList(),
    val pendingPromo: Pair<Int, Int>? = null,
    val engineThinking: Boolean = false,
    val reviewProgress: Pair<Int, Int>? = null,
    val hint: HintDto? = null,
    val posAnalysis: PosAnalysisDto? = null,
    val threatsHtml: String? = null,
    val summary: GameSummaryDto? = null,
    val askHistory: List<AskChatItem> = emptyList(),
    val askLoading: Boolean = false,
    val panelTab: PlayPanelTab = PlayPanelTab.COACH,
)

class ChessCoachViewModel(app: Application) : AndroidViewModel(app) {
    private val settingsStore = SettingsStore(app)
    private val coachExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-coach") }
    private val oppExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-opponent") }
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

    // Multi-game tab state
    private var nextTabCounter = 2
    private val _gameTabs = MutableStateFlow(listOf(GameTabState(id = "tab-1", label = "Game 1")))
    val gameTabs: StateFlow<List<GameTabState>> = _gameTabs.asStateFlow()

    private val _activeTabId = MutableStateFlow("tab-1")
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    // Active tab mirrored flows for simple Compose binding
    private val _snapshot = MutableStateFlow(SessionSnapshot())
    val snapshot: StateFlow<SessionSnapshot> = _snapshot.asStateFlow()

    private val _selectedSq = MutableStateFlow(-1)
    val selectedSq: StateFlow<Int> = _selectedSq.asStateFlow()

    private val _legalFromSelected = MutableStateFlow<List<LegalMoveDto>>(emptyList())
    val legalFromSelected: StateFlow<List<LegalMoveDto>> = _legalFromSelected.asStateFlow()

    private val _pendingPromo = MutableStateFlow<Pair<Int, Int>?>(null)
    val pendingPromo: StateFlow<Pair<Int, Int>?> = _pendingPromo.asStateFlow()

    private val _engineError = MutableStateFlow<String?>(null)
    val engineError: StateFlow<String?> = _engineError.asStateFlow()

    private val _engineName = MutableStateFlow("")
    val engineName: StateFlow<String> = _engineName.asStateFlow()

    private val _engineThinking = MutableStateFlow(false)
    val engineThinking: StateFlow<Boolean> = _engineThinking.asStateFlow()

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

    // Learning states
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

    private val _mistakeQueue = MutableStateFlow<List<PuzzleDto>>(emptyList())
    val mistakeQueue: StateFlow<List<PuzzleDto>> = _mistakeQueue.asStateFlow()

    private val _selectedPuzzleTheme = MutableStateFlow("any")
    val selectedPuzzleTheme: StateFlow<String> = _selectedPuzzleTheme.asStateFlow()

    private val _quizQuestions = MutableStateFlow<List<QuizQuestionDto>>(emptyList())
    val quizQuestions: StateFlow<List<QuizQuestionDto>> = _quizQuestions.asStateFlow()

    private val _progress = MutableStateFlow(ProgressDto())
    val progress: StateFlow<ProgressDto> = _progress.asStateFlow()

    private val _showProgressSheet = MutableStateFlow(false)
    val showProgressSheet: StateFlow<Boolean> = _showProgressSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showLicensesDialog = MutableStateFlow(false)
    val showLicensesDialog: StateFlow<Boolean> = _showLicensesDialog.asStateFlow()

    @Volatile
    private var reviewTabId: String? = null

    @Volatile
    private var reviewInterruptedByPause = false

    init {
        NativeBridge.setReviewProgressListener { cur, total ->
            val targetId = reviewTabId ?: _activeTabId.value
            updateTabState(targetId) { it.copy(reviewProgress = cur to total) }
        }
        viewModelScope.launch {
            val saved = settingsStore.settingsFlow.first()
            _settings.value = saved
            withContext(coachDispatcher) {
                NativeBridge.nativeInit(app.filesDir.absolutePath)
                NativeBridge.nativeSetSettings(
                    saved.depth, saved.threads, saved.hashMb, saved.oppMs, saved.oppElo,
                    saved.liveCoaching, saved.showArrows, saved.explainTerms
                )
                NativeBridge.nativeSetLevel(saved.level)
                val snapJson = NativeBridge.nativeNewGame(false, 0, saved.oppElo)
                BridgeParser.parseSnapshot(snapJson)?.let { snap ->
                    applySnapshotForTab(snap.tabId.ifEmpty { "tab-1" }, snap)
                }
            }
            refreshContentLists()
            startEngines()
        }
    }

    private fun deriveTabLabel(snap: SessionSnapshot, fallback: String): String {
        val w = snap.whiteName.trim().takeIf { it.isNotEmpty() && it != "?" }
        val b = snap.blackName.trim().takeIf { it.isNotEmpty() && it != "?" }
        return when {
            w != null && b != null -> "${w.substringBefore(',').take(10)} vs ${b.substringBefore(',').take(10)}"
            snap.openingName.isNotBlank() -> snap.openingName.take(22)
            snap.mode == "play" -> if (snap.human == 0) "White · ${snap.oppElo}" else "Black · ${snap.oppElo}"
            else -> fallback
        }
    }

    private fun updateTabState(tabId: String, transform: (GameTabState) -> GameTabState) {
        val nextList = _gameTabs.value.map { t ->
            if (t.id == tabId) transform(t) else t
        }
        _gameTabs.value = nextList
        if (tabId == _activeTabId.value) {
            nextList.firstOrNull { it.id == tabId }?.let(::mirrorActiveTab)
        }
    }

    private fun mirrorActiveTab(state: GameTabState) {
        _snapshot.value = state.snapshot
        _selectedSq.value = state.selectedSq
        _legalFromSelected.value = state.legalFromSelected
        _pendingPromo.value = state.pendingPromo
        _engineThinking.value = state.engineThinking
        _reviewProgress.value = state.reviewProgress
        _hint.value = state.hint
        _posAnalysis.value = state.posAnalysis
        _threatsHtml.value = state.threatsHtml
        _summary.value = state.summary
        _askHistory.value = state.askHistory
        _askLoading.value = state.askLoading
        _playPanelTab.value = state.panelTab
    }

    private fun applySnapshotForTab(tabId: String, snap: SessionSnapshot) {
        updateTabState(tabId) { cur ->
            val label = deriveTabLabel(snap, cur.label)
            cur.copy(snapshot = snap, label = label)
        }
    }

    fun selectTab(tab: AppTab) {
        _tab.value = tab
        if (tab == AppTab.LEARN) refreshLessons()
    }

    fun selectTrainSection(section: TrainSection) {
        _trainSection.value = section
    }

    fun selectPlayPanelTab(panelTab: PlayPanelTab) {
        val tid = _activeTabId.value
        updateTabState(tid) { it.copy(panelTab = panelTab) }
    }

    fun clearToast() { _toast.value = null }

    fun openProgressSheet(open: Boolean) {
        if (open) refreshProgress()
        _showProgressSheet.value = open
    }

    fun openSettingsSheet(open: Boolean) { _showSettingsSheet.value = open }
    fun openLicensesDialog(open: Boolean) { _showLicensesDialog.value = open }

    // ---- Multi-game tab operations
    fun createNewTab(playMode: Boolean, humanColor: Int, switchToPlay: Boolean = true) {
        if (_gameTabs.value.size >= 6) {
            _toast.value = "Up to 6 game tabs can be open at once. Close one first."
            return
        }
        val id = "tab-${nextTabCounter++}"
        val fallbackLabel = when {
            playMode && humanColor == 0 -> "White · ${_settings.value.oppElo}"
            playMode && humanColor == 1 -> "Black · ${_settings.value.oppElo}"
            else -> "Board ${_gameTabs.value.size + 1}"
        }
        val newTab = GameTabState(id = id, label = fallbackLabel)
        _gameTabs.value = _gameTabs.value + newTab
        _activeTabId.value = id
        mirrorActiveTab(newTab)
        if (switchToPlay) _tab.value = AppTab.PLAY

        val elo = _settings.value.oppElo
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeCreateTab(id, playMode, humanColor, elo)
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { applySnapshotForTab(id, it) }
                if (playMode && humanColor == 1) requestOpponentMove(id)
            } else {
                _toast.value = o.optString("error", "Could not create tab")
            }
        }
    }

    fun switchGameTab(tabId: String) {
        if (tabId == _activeTabId.value) return
        val target = _gameTabs.value.firstOrNull { it.id == tabId } ?: return
        _activeTabId.value = tabId
        mirrorActiveTab(target)
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeSwitchTab(tabId))?.let {
                applySnapshotForTab(tabId, it)
            }
        }
    }

    fun closeGameTab(tabId: String) {
        val tabs = _gameTabs.value
        if (tabs.size <= 1) {
            _toast.value = "Keep at least one game tab open."
            return
        }
        val idx = tabs.indexOfFirst { it.id == tabId }
        if (idx < 0) return
        val remaining = tabs.filterNot { it.id == tabId }
        val nextActive = if (_activeTabId.value == tabId) {
            remaining[idx.coerceAtMost(remaining.lastIndex)]
        } else {
            remaining.firstOrNull { it.id == _activeTabId.value } ?: remaining.first()
        }
        _gameTabs.value = remaining
        _activeTabId.value = nextActive.id
        mirrorActiveTab(nextActive)
        if (reviewTabId == tabId) reviewTabId = null
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeCloseTab(tabId)
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { snap ->
                    applySnapshotForTab(snap.tabId.ifEmpty { nextActive.id }, snap)
                }
            }
        }
    }

    fun startEngines() {
        val st = _settings.value
        viewModelScope.launch(coachDispatcher) {
            if (!File(stockfishPath).exists()) {
                _engineError.value = "Bundled libstockfish.so not found in native library directory. See android/README.md to build and package Stockfish for arm64-v8a."
                return@launch
            }
            val res = JSONObject(NativeBridge.nativeStartEngines(stockfishPath, st.threads, st.hashMb))
            val ok = res.optBoolean("ok", false)
            _engineName.value = res.optString("engineName")
            _engineError.value = if (ok) null else res.optString("error", "Failed to start Stockfish")
            BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let {
                applySnapshotForTab(_activeTabId.value, it)
            }
            if (ok && reviewInterruptedByPause) {
                reviewInterruptedByPause = false
                runFullReview()
            }
        }
    }

    fun onAppBackgrounded() {
        if (_gameTabs.value.any { it.reviewProgress != null }) {
            reviewInterruptedByPause = true
        }
        viewModelScope.launch(coachDispatcher) {
            NativeBridge.nativeSaveProgress()
        }
    }

    fun onAppResumed() {
        viewModelScope.launch(coachDispatcher) {
            val st = JSONObject(NativeBridge.nativeEngineStatus())
            if (!st.optBoolean("coachReady", false) || !st.optBoolean("oppReady", false)) {
                if (File(stockfishPath).exists()) startEngines()
            } else if (reviewInterruptedByPause) {
                reviewInterruptedByPause = false
                runFullReview()
            }
        }
    }

    fun updateSettings(transform: (CoachSettings) -> CoachSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
            val next = settingsStore.settingsFlow.first()
            _settings.value = next
            withContext(coachDispatcher) {
                NativeBridge.nativeSetSettings(
                    next.depth, next.threads, next.hashMb, next.oppMs, next.oppElo,
                    next.liveCoaching, next.showArrows, next.explainTerms
                )
                NativeBridge.nativeSetLevel(next.level)
                BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let {
                    applySnapshotForTab(_activeTabId.value, it)
                }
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

    fun newGame(playMode: Boolean, humanColor: Int) {
        val tid = _activeTabId.value
        clearOverlays(tid)
        val elo = _settings.value.oppElo
        viewModelScope.launch(coachDispatcher) {
            NativeBridge.nativeCancelActiveWork()
            updateTabState(tid) { it.copy(reviewProgress = null, engineThinking = false, panelTab = PlayPanelTab.COACH) }
            val snap = BridgeParser.parseSnapshot(NativeBridge.nativeNewGame(playMode, humanColor, elo))
            snap?.let { applySnapshotForTab(tid, it) }
            if (playMode && humanColor == 1) requestOpponentMove(tid)
        }
    }

    private fun clearOverlays(tabId: String = _activeTabId.value) {
        updateTabState(tabId) {
            it.copy(
                selectedSq = -1,
                legalFromSelected = emptyList(),
                pendingPromo = null,
                hint = null,
                posAnalysis = null,
                threatsHtml = null,
            )
        }
    }

    fun onSquareTap(sq: Int) {
        val tid = _activeTabId.value
        val snap = _snapshot.value
        if (snap.previewing) return
        val curSel = _selectedSq.value
        if (curSel >= 0 && sq != curSel) {
            val matching = _legalFromSelected.value.filter { it.to == sq }
            if (matching.isNotEmpty()) {
                if (matching.size > 1) {
                    updateTabState(tid) { it.copy(pendingPromo = curSel to sq) }
                } else {
                    submitUserMove(tid, matching.first().uci)
                }
                return
            }
        }
        val pc = snap.board.getOrNull(sq) ?: '.'
        if (pc == '.') {
            updateTabState(tid) { it.copy(selectedSq = -1, legalFromSelected = emptyList()) }
            return
        }
        val pieceColor = if (pc.isUpperCase()) 0 else 1
        val canMove = if (snap.mode == "play") {
            !snap.gameOver && pieceColor == snap.human && snap.cursor == snap.totalPlies && snap.stm == pieceColor && !_engineThinking.value
        } else {
            pieceColor == snap.stm
        }
        if (!canMove) {
            updateTabState(tid) { it.copy(selectedSq = -1, legalFromSelected = emptyList()) }
            return
        }
        updateTabState(tid) { it.copy(selectedSq = sq) }
        viewModelScope.launch(coachDispatcher) {
            val legal = BridgeParser.parseLegalMoves(NativeBridge.nativeLegalMovesFrom(sq))
            updateTabState(tid) { it.copy(legalFromSelected = legal) }
        }
    }

    fun onDragMove(from: Int, to: Int) {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            val legal = BridgeParser.parseLegalMoves(NativeBridge.nativeLegalMovesFrom(from))
            val matching = legal.filter { it.to == to }
            if (matching.isEmpty()) return@launch
            if (matching.size > 1) {
                updateTabState(tid) { it.copy(pendingPromo = from to to) }
            } else {
                submitUserMove(tid, matching.first().uci)
            }
        }
    }

    fun submitPromotion(promoChar: Char) {
        val tid = _activeTabId.value
        val pair = _pendingPromo.value ?: return
        updateTabState(tid) { it.copy(pendingPromo = null) }
        val uci = com.chesscoach.app.ui.components.sqToUci(pair.first) +
            com.chesscoach.app.ui.components.sqToUci(pair.second) + promoChar
        submitUserMove(tid, uci)
    }

    fun cancelPromotion() {
        updateTabState(_activeTabId.value) { it.copy(pendingPromo = null) }
    }

    private fun submitUserMove(tid: String, uci: String) {
        clearOverlays(tid)
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeApplyUciMove(uci, true)
            val snap = BridgeParser.parseSnapshot(json) ?: return@launch
            applySnapshotForTab(tid, snap)
            val ply = snap.totalPlies - 1
            if (snap.liveCoaching && snap.coachReady && ply >= 0) {
                val reviewedJson = NativeBridge.nativeReviewPly(ply)
                BridgeParser.parseSnapshot(reviewedJson)?.let { applySnapshotForTab(tid, it) }
            }
            if (snap.gameOver && snap.totalPlies >= 4 && snap.coachReady) {
                runFullReview()
            } else if (snap.mode == "play" && !snap.gameOver && snap.stm != snap.human) {
                requestOpponentMove(tid)
            }
        }
    }

    private fun requestOpponentMove(tid: String) {
        val snap = _gameTabs.value.firstOrNull { it.id == tid }?.snapshot ?: return
        if (!snap.oppReady) return
        updateTabState(tid) { it.copy(engineThinking = true) }
        viewModelScope.launch(oppDispatcher) {
            val json = NativeBridge.nativeRequestOpponentMove()
            updateTabState(tid) { it.copy(engineThinking = false) }
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { applySnapshotForTab(tid, it) }
            } else if (!o.optBoolean("cancelled", false) && !o.optBoolean("skipped", false)) {
                _toast.value = "Opponent error: ${o.optString("error")}"
            }
        }
    }

    fun runFullReview() {
        val tid = _activeTabId.value
        val snap = _snapshot.value
        if (snap.totalPlies == 0) {
            _toast.value = "Play some moves or load a PGN first."
            return
        }
        if (!snap.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        clearOverlays(tid)
        reviewTabId = tid
        updateTabState(tid) { it.copy(reviewProgress = 0 to snap.totalPlies) }
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeRunFullReview()
            updateTabState(tid) { it.copy(reviewProgress = null) }
            if (reviewTabId == tid) reviewTabId = null
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { applySnapshotForTab(tid, it) }
                val sum = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
                updateTabState(tid) { it.copy(summary = sum, panelTab = PlayPanelTab.SUMMARY) }
                refreshProgress()
            } else if (!o.optBoolean("cancelled", false)) {
                _toast.value = "Review error: ${o.optString("error")}"
            }
        }
    }

    fun requestHint() {
        val tid = _activeTabId.value
        if (!_snapshot.value.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        updateTabState(tid) { it.copy(posAnalysis = null, threatsHtml = null, panelTab = PlayPanelTab.COACH) }
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeGetHint()
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let { s -> applySnapshotForTab(tid, s) } }
            val h = HintDto(
                level = o.optInt("level"),
                highlightSq = o.optInt("highlightSq", -1),
                san = o.optString("san"),
                evalText = o.optString("evalText"),
                reason = o.optString("reason"),
                line = o.optString("line"),
            )
            updateTabState(tid) { it.copy(hint = h) }
        }
    }

    fun analyzePosition() {
        val tid = _activeTabId.value
        if (!_snapshot.value.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        updateTabState(tid) { it.copy(hint = null, threatsHtml = null, panelTab = PlayPanelTab.COACH) }
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeAnalyzePosition()
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let { s -> applySnapshotForTab(tid, s) } }
            val linesArr = o.optJSONArray("lines")
            val lines = if (linesArr != null) {
                List(linesArr.length()) { i ->
                    linesArr.getJSONObject(i).let {
                        PosAnalysisLineDto(
                            it.optString("san"), it.optString("uci"), it.optString("evalText"),
                            it.optString("pvText"), it.optString("idea")
                        )
                    }
                }
            } else emptyList()
            val pw = o.optJSONArray("pressureWhite")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
            val pb = o.optJSONArray("pressureBlack")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
            val pa = PosAnalysisDto(o.optString("evalText"), o.optString("words"), o.optInt("sideToMove"), pw, pb, lines)
            updateTabState(tid) { it.copy(posAnalysis = pa) }
        }
    }

    fun showThreats() {
        val tid = _activeTabId.value
        updateTabState(tid) { it.copy(hint = null, posAnalysis = null, panelTab = PlayPanelTab.COACH) }
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeGetThreats()
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let { s -> applySnapshotForTab(tid, s) } }
            updateTabState(tid) { it.copy(threatsHtml = o.optString("html")) }
        }
    }

    fun showSummary() {
        val tid = _activeTabId.value
        updateTabState(tid) { it.copy(panelTab = PlayPanelTab.SUMMARY) }
        viewModelScope.launch(coachDispatcher) {
            val sum = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
            updateTabState(tid) { it.copy(summary = sum) }
        }
    }

    fun askAboutMove(prompt: String) {
        val tid = _activeTabId.value
        updateTabState(tid) { it.copy(panelTab = PlayPanelTab.ASK) }
        askCoach(prompt)
    }

    fun undo() {
        val tid = _activeTabId.value
        clearOverlays(tid)
        viewModelScope.launch(coachDispatcher) {
            updateTabState(tid) { it.copy(reviewProgress = null, engineThinking = false) }
            BridgeParser.parseSnapshot(NativeBridge.nativeUndo())?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun goTo(ply: Int) {
        val tid = _activeTabId.value
        clearOverlays(tid)
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeGoTo(ply))?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun stepBack() {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepBack())?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun stepFwd() {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepFwd())?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun flipBoard() {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeFlip())?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun toggleBestArrow() {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeToggleBestArrow())?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun startPreview(kind: String, ply: Int, altIndex: Int = 0) {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStartPreview(kind, ply, altIndex))?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun stepPreview(delta: Int) {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepPreview(delta))?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun endPreview() {
        val tid = _activeTabId.value
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeEndPreview())?.let { applySnapshotForTab(tid, it) }
        }
    }

    fun loadPgn(text: String, asSide: Int, openInNewTab: Boolean = false) {
        if (openInNewTab && _gameTabs.value.size < 6) {
            val id = "tab-${nextTabCounter++}"
            val newTab = GameTabState(id = id, label = "PGN Game", panelTab = PlayPanelTab.COACH)
            _gameTabs.value = _gameTabs.value + newTab
            _activeTabId.value = id
            mirrorActiveTab(newTab)
            _tab.value = AppTab.PLAY
            val elo = _settings.value.oppElo
            viewModelScope.launch(coachDispatcher) {
                NativeBridge.nativeCreateTab(id, false, 0, elo)
                loadPgnIntoTab(id, text, asSide)
            }
        } else {
            val tid = _activeTabId.value
            clearOverlays(tid)
            viewModelScope.launch(coachDispatcher) {
                loadPgnIntoTab(tid, text, asSide)
            }
        }
    }

    private suspend fun loadPgnIntoTab(tid: String, text: String, asSide: Int) {
        val json = NativeBridge.nativeLoadPgn(text, asSide)
        val o = JSONObject(json)
        if (o.optBoolean("ok", false)) {
            BridgeParser.parseSnapshot(json)?.let { applySnapshotForTab(tid, it) }
            updateTabState(tid) { it.copy(summary = null, panelTab = PlayPanelTab.COACH) }
            if (_gameTabs.value.firstOrNull { it.id == tid }?.snapshot?.coachReady == true) {
                runFullReview()
            }
        } else {
            _toast.value = o.optString("error", "Could not read PGN")
        }
    }

    fun loadFen(fen: String, openInNewTab: Boolean = false) {
        if (openInNewTab && _gameTabs.value.size < 6) {
            val id = "tab-${nextTabCounter++}"
            val newTab = GameTabState(id = id, label = "Position", panelTab = PlayPanelTab.COACH)
            _gameTabs.value = _gameTabs.value + newTab
            _activeTabId.value = id
            mirrorActiveTab(newTab)
            _tab.value = AppTab.PLAY
            val elo = _settings.value.oppElo
            viewModelScope.launch(coachDispatcher) {
                NativeBridge.nativeCreateTab(id, false, 0, elo)
                loadFenIntoTab(id, fen)
            }
        } else {
            val tid = _activeTabId.value
            clearOverlays(tid)
            viewModelScope.launch(coachDispatcher) {
                loadFenIntoTab(tid, fen)
            }
        }
    }

    private suspend fun loadFenIntoTab(tid: String, fen: String) {
        val json = NativeBridge.nativeLoadFen(fen)
        val o = JSONObject(json)
        if (o.optBoolean("ok", false)) {
            BridgeParser.parseSnapshot(json)?.let { applySnapshotForTab(tid, it) }
            if (_gameTabs.value.firstOrNull { it.id == tid }?.snapshot?.coachReady == true) {
                analyzePosition()
            }
        } else {
            _toast.value = o.optString("error", "Invalid FEN")
        }
    }

    suspend fun exportPgnText(annotated: Boolean): Result<String> = withContext(coachDispatcher) {
        val o = JSONObject(NativeBridge.nativeExportPgn(annotated))
        if (o.optBoolean("ok", false)) Result.success(o.optString("pgn"))
        else Result.failure(Exception(o.optString("error", "Could not export PGN")))
    }

    // ---- Learn / Train / Quiz / Ask / Progress
    private fun refreshContentLists() {
        refreshLessons()
        refreshPuzzleThemes()
        refreshProgress()
    }

    fun refreshLessons() {
        viewModelScope.launch(coachDispatcher) {
            _lessons.value = BridgeParser.parseLessons(NativeBridge.nativeGetLessons())
        }
    }

    fun openLesson(id: String) {
        viewModelScope.launch(coachDispatcher) {
            val detail = BridgeParser.parseLessonDetail(NativeBridge.nativeGetLessonDetail(id))
            if (detail != null) {
                _activeLesson.value = detail
                _tab.value = AppTab.LEARN
            }
        }
    }

    fun closeLesson() { _activeLesson.value = null }

    fun completeLesson(id: String) {
        viewModelScope.launch(coachDispatcher) {
            NativeBridge.nativeCompleteLesson(id)
            _lessons.value = BridgeParser.parseLessons(NativeBridge.nativeGetLessons())
            refreshProgress()
        }
    }

    private fun refreshPuzzleThemes() {
        viewModelScope.launch(coachDispatcher) {
            val (total, themes) = BridgeParser.parsePuzzleThemes(NativeBridge.nativeGetPuzzleThemes())
            _puzzleTotalCount.value = total
            _puzzleThemes.value = themes
        }
    }

    fun startPuzzleTheme(theme: String, switchToTab: Boolean = true) {
        _selectedPuzzleTheme.value = theme
        _mistakeQueue.value = emptyList()
        if (switchToTab) {
            _trainSection.value = TrainSection.PUZZLES
            _tab.value = AppTab.TRAIN
        }
        loadNextPuzzle(theme, "")
    }

    fun loadNextPuzzle(theme: String = _selectedPuzzleTheme.value, excludeId: String = _activePuzzle.value?.id ?: "") {
        val q = _mistakeQueue.value
        if (q.isNotEmpty()) {
            _activePuzzle.value = q.first()
            _mistakeQueue.value = q.drop(1)
            return
        }
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativePickPuzzle(theme, excludeId)
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                _activePuzzle.value = BridgeParser.parsePuzzle(o.getJSONObject("puzzle"))
            } else {
                _toast.value = o.optString("error", "No puzzle found")
            }
        }
    }

    fun retryMistakes() {
        viewModelScope.launch(coachDispatcher) {
            val list = JSONObject(NativeBridge.nativeGetMistakePuzzles()).optJSONArray("puzzles")?.let { arr ->
                List(arr.length()) { BridgeParser.parsePuzzle(arr.getJSONObject(it)) }
            } ?: emptyList()
            if (list.isEmpty()) {
                _toast.value = "No mistakes to retry yet. Run Review game first."
            } else {
                _activePuzzle.value = list.first()
                _mistakeQueue.value = list.drop(1)
                _trainSection.value = TrainSection.PUZZLES
                _tab.value = AppTab.TRAIN
            }
        }
    }

    fun recordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) {
        viewModelScope.launch(coachDispatcher) {
            NativeBridge.nativeRecordPuzzleResult(puzzle.id, puzzle.themes.toTypedArray(), solved, puzzle.rating, hintsUsed)
            refreshProgress()
        }
    }

    fun startQuiz(kind: String, count: Int = 6, switchToTab: Boolean = true) {
        if (switchToTab) {
            _trainSection.value = TrainSection.QUIZ
            _tab.value = AppTab.TRAIN
        }
        viewModelScope.launch(coachDispatcher) {
            _quizQuestions.value = BridgeParser.parseQuiz(NativeBridge.nativeGenerateQuiz(kind, count))
        }
    }

    fun recordQuizResult(kind: String, score: Int, total: Int) {
        viewModelScope.launch(coachDispatcher) {
            NativeBridge.nativeRecordQuizResult(kind, score, total)
            refreshProgress()
        }
    }

    fun askCoach(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val tid = _activeTabId.value
        updateTabState(tid) {
            it.copy(
                askHistory = it.askHistory + AskChatItem(isUser = true, text = trimmed),
                askLoading = true
            )
        }
        viewModelScope.launch(coachDispatcher) {
            val ans: AskAnswerDto = BridgeParser.parseAskAnswer(NativeBridge.nativeAskCoach(trimmed))
            updateTabState(tid) {
                it.copy(
                    askLoading = false,
                    askHistory = it.askHistory + AskChatItem(isUser = false, text = ans.html, action = ans.action, arg = ans.arg)
                )
            }
        }
    }

    fun refreshProgress() {
        viewModelScope.launch(coachDispatcher) {
            _progress.value = BridgeParser.parseProgress(NativeBridge.nativeGetProgress())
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
                _showProgressSheet.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        NativeBridge.setReviewProgressListener(null)
        NativeBridge.nativeCancelActiveWork()
        NativeBridge.nativeStopEngines()
        coachExecutor.shutdownNow()
        oppExecutor.shutdownNow()
    }
}
