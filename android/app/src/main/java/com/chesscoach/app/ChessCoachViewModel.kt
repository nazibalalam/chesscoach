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
    QUIZ("Quiz"),
    ASK("Ask"),
}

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

    private val _settings = MutableStateFlow(CoachSettings())
    val settings: StateFlow<CoachSettings> = _settings.asStateFlow()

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

    private val _askHistory = MutableStateFlow<List<AskChatItem>>(emptyList())
    val askHistory: StateFlow<List<AskChatItem>> = _askHistory.asStateFlow()

    private val _askLoading = MutableStateFlow(false)
    val askLoading: StateFlow<Boolean> = _askLoading.asStateFlow()

    private val _progress = MutableStateFlow(ProgressDto())
    val progress: StateFlow<ProgressDto> = _progress.asStateFlow()

    private val _showProgressSheet = MutableStateFlow(false)
    val showProgressSheet: StateFlow<Boolean> = _showProgressSheet.asStateFlow()

    private val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    private val _showLicensesDialog = MutableStateFlow(false)
    val showLicensesDialog: StateFlow<Boolean> = _showLicensesDialog.asStateFlow()

    @Volatile
    private var reviewInterruptedByPause = false

    init {
        NativeBridge.setReviewProgressListener { cur, total ->
            _reviewProgress.value = cur to total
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
                BridgeParser.parseSnapshot(snapJson)?.let { _snapshot.value = it }
            }
            refreshContentLists()
            startEngines()
        }
    }

    fun selectTab(tab: AppTab) {
        _tab.value = tab
        if (tab == AppTab.LEARN) refreshLessons()
    }

    fun clearToast() { _toast.value = null }
    fun openProgressSheet(open: Boolean) {
        if (open) refreshProgress()
        _showProgressSheet.value = open
    }
    fun openSettingsSheet(open: Boolean) { _showSettingsSheet.value = open }
    fun openLicensesDialog(open: Boolean) { _showLicensesDialog.value = open }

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
            BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let { _snapshot.value = it }
            if (ok && reviewInterruptedByPause) {
                reviewInterruptedByPause = false
                runFullReview()
            }
        }
    }

    fun onAppBackgrounded() {
        if (_reviewProgress.value != null) {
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
                BridgeParser.parseSnapshot(NativeBridge.nativeSnapshot())?.let { _snapshot.value = it }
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
        clearOverlays()
        val elo = _settings.value.oppElo
        viewModelScope.launch(coachDispatcher) {
            NativeBridge.nativeCancelActiveWork()
            _reviewProgress.value = null
            _engineThinking.value = false
            val snap = BridgeParser.parseSnapshot(NativeBridge.nativeNewGame(playMode, humanColor, elo))
            snap?.let { _snapshot.value = it }
            if (playMode && humanColor == 1) requestOpponentMove()
        }
    }

    private fun clearOverlays() {
        _selectedSq.value = -1
        _legalFromSelected.value = emptyList()
        _pendingPromo.value = null
        _hint.value = null
        _posAnalysis.value = null
        _threatsHtml.value = null
        _summary.value = null
    }

    fun onSquareTap(sq: Int) {
        val snap = _snapshot.value
        if (snap.previewing) return
        val curSel = _selectedSq.value
        if (curSel >= 0 && sq != curSel) {
            val matching = _legalFromSelected.value.filter { it.to == sq }
            if (matching.isNotEmpty()) {
                if (matching.size > 1) {
                    _pendingPromo.value = curSel to sq
                } else {
                    submitUserMove(matching.first().uci)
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
        val pieceColor = if (pc.isUpperCase()) 0 else 1
        val canMove = if (snap.mode == "play") {
            !snap.gameOver && pieceColor == snap.human && snap.cursor == snap.totalPlies && snap.stm == pieceColor && !_engineThinking.value
        } else {
            pieceColor == snap.stm
        }
        if (!canMove) {
            _selectedSq.value = -1
            _legalFromSelected.value = emptyList()
            return
        }
        _selectedSq.value = sq
        viewModelScope.launch(coachDispatcher) {
            _legalFromSelected.value = BridgeParser.parseLegalMoves(NativeBridge.nativeLegalMovesFrom(sq))
        }
    }

    fun onDragMove(from: Int, to: Int) {
        viewModelScope.launch(coachDispatcher) {
            val legal = BridgeParser.parseLegalMoves(NativeBridge.nativeLegalMovesFrom(from))
            val matching = legal.filter { it.to == to }
            if (matching.isEmpty()) return@launch
            if (matching.size > 1) {
                _pendingPromo.value = from to to
            } else {
                submitUserMove(matching.first().uci)
            }
        }
    }

    fun submitPromotion(promoChar: Char) {
        val pair = _pendingPromo.value ?: return
        _pendingPromo.value = null
        val uci = com.chesscoach.app.ui.components.sqToUci(pair.first) +
            com.chesscoach.app.ui.components.sqToUci(pair.second) + promoChar
        submitUserMove(uci)
    }

    fun cancelPromotion() {
        _pendingPromo.value = null
    }

    private fun submitUserMove(uci: String) {
        clearOverlays()
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeApplyUciMove(uci, true)
            val snap = BridgeParser.parseSnapshot(json) ?: return@launch
            _snapshot.value = snap
            val ply = snap.totalPlies - 1
            if (snap.liveCoaching && snap.coachReady && ply >= 0) {
                val reviewedJson = NativeBridge.nativeReviewPly(ply)
                BridgeParser.parseSnapshot(reviewedJson)?.let { _snapshot.value = it }
            }
            if (snap.gameOver && snap.totalPlies >= 4 && snap.coachReady) {
                runFullReview()
            } else if (snap.mode == "play" && !snap.gameOver && snap.stm != snap.human) {
                requestOpponentMove()
            }
        }
    }

    private fun requestOpponentMove() {
        if (!_snapshot.value.oppReady) return
        _engineThinking.value = true
        viewModelScope.launch(oppDispatcher) {
            val json = NativeBridge.nativeRequestOpponentMove()
            _engineThinking.value = false
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { _snapshot.value = it }
            } else if (!o.optBoolean("cancelled", false) && !o.optBoolean("skipped", false)) {
                _toast.value = "Opponent error: ${o.optString("error")}"
            }
        }
    }

    fun runFullReview() {
        if (_snapshot.value.totalPlies == 0) {
            _toast.value = "Play some moves or load a PGN first."
            return
        }
        if (!_snapshot.value.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        clearOverlays()
        _reviewProgress.value = 0 to _snapshot.value.totalPlies
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeRunFullReview()
            _reviewProgress.value = null
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { _snapshot.value = it }
                showSummary()
                refreshProgress()
            } else if (!o.optBoolean("cancelled", false)) {
                _toast.value = "Review error: ${o.optString("error")}"
            }
        }
    }

    fun requestHint() {
        if (!_snapshot.value.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        _posAnalysis.value = null
        _threatsHtml.value = null
        _summary.value = null
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeGetHint()
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let { s -> _snapshot.value = s } }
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
        if (!_snapshot.value.coachReady) {
            _toast.value = "Stockfish is not running yet."
            return
        }
        _hint.value = null
        _threatsHtml.value = null
        _summary.value = null
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeAnalyzePosition()
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let { s -> _snapshot.value = s } }
            val linesArr = o.optJSONArray("lines")
            val lines = if (linesArr != null) {
                List(linesArr.length()) { i ->
                    linesArr.getJSONObject(i).let {
                        com.chesscoach.app.nativebridge.PosAnalysisLineDto(
                            it.optString("san"), it.optString("uci"), it.optString("evalText"),
                            it.optString("pvText"), it.optString("idea")
                        )
                    }
                }
            } else emptyList()
            val pw = o.optJSONArray("pressureWhite")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
            val pb = o.optJSONArray("pressureBlack")?.let { a -> List(a.length()) { a.optString(it) } } ?: emptyList()
            _posAnalysis.value = PosAnalysisDto(o.optString("evalText"), o.optString("words"), o.optInt("sideToMove"), pw, pb, lines)
        }
    }

    fun showThreats() {
        _hint.value = null
        _posAnalysis.value = null
        _summary.value = null
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeGetThreats()
            val o = JSONObject(json)
            if (!o.optBoolean("ok", false)) return@launch
            o.optJSONObject("snapshot")?.let { BridgeParser.parseSnapshot(it.toString())?.let { s -> _snapshot.value = s } }
            _threatsHtml.value = o.optString("html")
        }
    }

    fun showSummary() {
        _hint.value = null
        _posAnalysis.value = null
        _threatsHtml.value = null
        viewModelScope.launch(coachDispatcher) {
            _summary.value = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
        }
    }

    fun undo() {
        clearOverlays()
        viewModelScope.launch(coachDispatcher) {
            _reviewProgress.value = null
            _engineThinking.value = false
            BridgeParser.parseSnapshot(NativeBridge.nativeUndo())?.let { _snapshot.value = it }
        }
    }

    fun goTo(ply: Int) {
        clearOverlays()
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeGoTo(ply))?.let { _snapshot.value = it }
        }
    }

    fun stepBack() {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepBack())?.let { _snapshot.value = it }
        }
    }

    fun stepFwd() {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepFwd())?.let { _snapshot.value = it }
        }
    }

    fun flipBoard() {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeFlip())?.let { _snapshot.value = it }
        }
    }

    fun toggleBestArrow() {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeToggleBestArrow())?.let { _snapshot.value = it }
        }
    }

    fun startPreview(kind: String, ply: Int, altIndex: Int = 0) {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStartPreview(kind, ply, altIndex))?.let { _snapshot.value = it }
        }
    }

    fun stepPreview(delta: Int) {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeStepPreview(delta))?.let { _snapshot.value = it }
        }
    }

    fun endPreview() {
        viewModelScope.launch(coachDispatcher) {
            BridgeParser.parseSnapshot(NativeBridge.nativeEndPreview())?.let { _snapshot.value = it }
        }
    }

    fun loadPgn(text: String, asSide: Int) {
        clearOverlays()
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeLoadPgn(text, asSide)
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { _snapshot.value = it }
                if (_snapshot.value.coachReady) runFullReview()
            } else {
                _toast.value = o.optString("error", "Could not read PGN")
            }
        }
    }

    fun loadFen(fen: String) {
        clearOverlays()
        viewModelScope.launch(coachDispatcher) {
            val json = NativeBridge.nativeLoadFen(fen)
            val o = JSONObject(json)
            if (o.optBoolean("ok", false)) {
                BridgeParser.parseSnapshot(json)?.let { _snapshot.value = it }
                if (_snapshot.value.coachReady) analyzePosition()
            } else {
                _toast.value = o.optString("error", "Invalid FEN")
            }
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
        if (switchToTab) _tab.value = AppTab.TRAIN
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
        if (switchToTab) _tab.value = AppTab.QUIZ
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
        if (question.isBlank()) return
        _askHistory.value = _askHistory.value + AskChatItem(isUser = true, text = question.trim())
        _askLoading.value = true
        viewModelScope.launch(coachDispatcher) {
            val ans: AskAnswerDto = BridgeParser.parseAskAnswer(NativeBridge.nativeAskCoach(question.trim()))
            _askLoading.value = false
            _askHistory.value = _askHistory.value + AskChatItem(isUser = false, text = ans.html, action = ans.action, arg = ans.arg)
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
            "review" -> { selectTab(AppTab.PLAY); _showProgressSheet.value = false }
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
