package com.chesscoach.app.state

import com.chesscoach.app.ActiveMistakeDeckSession
import com.chesscoach.app.AppTab
import com.chesscoach.app.PendingConfirmMove
import com.chesscoach.app.PendingSafetyWarning
import com.chesscoach.app.PlayPanelTab
import com.chesscoach.app.TrainSection
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.DrillDeckState
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.BridgeParser
import com.chesscoach.app.nativebridge.FocusInfo
import com.chesscoach.app.nativebridge.FocusOutcome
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
import com.chesscoach.app.nativebridge.SessionSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject

/**
 * Shared reactive state container owned by [com.chesscoach.app.ChessCoachViewModel].
 * Every domain controller reads/mutates only its own flows plus the authoritative snapshot guard.
 */
class SessionStateHolder(
    private val gameStore: GameStore,
) {
    val _tab = MutableStateFlow(AppTab.PLAY)
    val tab: StateFlow<AppTab> = _tab.asStateFlow()

    val _trainSection = MutableStateFlow(TrainSection.PUZZLES)
    val trainSection: StateFlow<TrainSection> = _trainSection.asStateFlow()

    val _settings = MutableStateFlow(CoachSettings())
    val settings: StateFlow<CoachSettings> = _settings.asStateFlow()

    val _savedGames = MutableStateFlow<List<SavedGameRecord>>(emptyList())
    val savedGames: StateFlow<List<SavedGameRecord>> = _savedGames.asStateFlow()

    val _snapshot = MutableStateFlow(SessionSnapshot())
    val snapshot: StateFlow<SessionSnapshot> = _snapshot.asStateFlow()

    val _allLegalMoves = MutableStateFlow<List<LegalMoveDto>>(emptyList())

    val _selectedSq = MutableStateFlow(-1)
    val selectedSq: StateFlow<Int> = _selectedSq.asStateFlow()

    val _legalFromSelected = MutableStateFlow<List<LegalMoveDto>>(emptyList())
    val legalFromSelected: StateFlow<List<LegalMoveDto>> = _legalFromSelected.asStateFlow()

    val _pendingPromo = MutableStateFlow<Pair<Int, Int>?>(null)
    val pendingPromo: StateFlow<Pair<Int, Int>?> = _pendingPromo.asStateFlow()

    val _safetyNetEnabled = MutableStateFlow(false)
    val safetyNetEnabled: StateFlow<Boolean> = _safetyNetEnabled.asStateFlow()

    val _pendingConfirmMove = MutableStateFlow<PendingConfirmMove?>(null)
    val pendingConfirmMove: StateFlow<PendingConfirmMove?> = _pendingConfirmMove.asStateFlow()

    val _pendingSafetyWarning = MutableStateFlow<PendingSafetyWarning?>(null)
    val pendingSafetyWarning: StateFlow<PendingSafetyWarning?> = _pendingSafetyWarning.asStateFlow()

    val _engineError = MutableStateFlow<String?>(null)
    val engineError: StateFlow<String?> = _engineError.asStateFlow()

    val _opponentError = MutableStateFlow<String?>(null)
    val opponentError: StateFlow<String?> = _opponentError.asStateFlow()

    val _engineName = MutableStateFlow("")
    val engineName: StateFlow<String> = _engineName.asStateFlow()

    val _engineThinking = MutableStateFlow(false)
    val engineThinking: StateFlow<Boolean> = _engineThinking.asStateFlow()

    val _liveEvaluating = MutableStateFlow(false)
    val liveEvaluating: StateFlow<Boolean> = _liveEvaluating.asStateFlow()

    var liveEvalJob: Job? = null
    val pendingReviewQueue = ArrayDeque<Triple<Int, Int, Boolean>>()

    val _reviewProgress = MutableStateFlow<Pair<Int, Int>?>(null)
    val reviewProgress: StateFlow<Pair<Int, Int>?> = _reviewProgress.asStateFlow()

    val _hint = MutableStateFlow<HintDto?>(null)
    val hint: StateFlow<HintDto?> = _hint.asStateFlow()

    val _posAnalysis = MutableStateFlow<PosAnalysisDto?>(null)
    val posAnalysis: StateFlow<PosAnalysisDto?> = _posAnalysis.asStateFlow()

    val _threatsHtml = MutableStateFlow<String?>(null)
    val threatsHtml: StateFlow<String?> = _threatsHtml.asStateFlow()

    val _summary = MutableStateFlow<GameSummaryDto?>(null)
    val summary: StateFlow<GameSummaryDto?> = _summary.asStateFlow()

    val _askHistory = MutableStateFlow<List<AskChatItem>>(emptyList())
    val askHistory: StateFlow<List<AskChatItem>> = _askHistory.asStateFlow()

    val _askLoading = MutableStateFlow(false)
    val askLoading: StateFlow<Boolean> = _askLoading.asStateFlow()

    val _playPanelTab = MutableStateFlow(PlayPanelTab.COACH)
    val playPanelTab: StateFlow<PlayPanelTab> = _playPanelTab.asStateFlow()

    val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    val _lessons = MutableStateFlow<List<LessonSummaryDto>>(emptyList())
    val lessons: StateFlow<List<LessonSummaryDto>> = _lessons.asStateFlow()

    val _activeLesson = MutableStateFlow<LessonDetailDto?>(null)
    val activeLesson: StateFlow<LessonDetailDto?> = _activeLesson.asStateFlow()

    val _puzzleThemes = MutableStateFlow<List<PuzzleThemeDto>>(emptyList())
    val puzzleThemes: StateFlow<List<PuzzleThemeDto>> = _puzzleThemes.asStateFlow()

    val _puzzleTotalCount = MutableStateFlow(186)
    val puzzleTotalCount: StateFlow<Int> = _puzzleTotalCount.asStateFlow()

    val _activePuzzle = MutableStateFlow<PuzzleDto?>(null)
    val activePuzzle: StateFlow<PuzzleDto?> = _activePuzzle.asStateFlow()

    val _selectedPuzzleTheme = MutableStateFlow("any")
    val selectedPuzzleTheme: StateFlow<String> = _selectedPuzzleTheme.asStateFlow()

    val _quizQuestions = MutableStateFlow<List<QuizQuestionDto>>(emptyList())
    val quizQuestions: StateFlow<List<QuizQuestionDto>> = _quizQuestions.asStateFlow()

    val _progress = MutableStateFlow(ProgressDto())
    val progress: StateFlow<ProgressDto> = _progress.asStateFlow()

    val _drills = MutableStateFlow(DrillDeckState())
    val drills: StateFlow<DrillDeckState> = _drills.asStateFlow()

    val _mistakeDeckSession = MutableStateFlow<ActiveMistakeDeckSession?>(null)
    val mistakeDeckSession: StateFlow<ActiveMistakeDeckSession?> = _mistakeDeckSession.asStateFlow()

    val _threatDeckQueue = MutableStateFlow<List<ThreatDrillItem>>(emptyList())
    val threatDeckQueue: StateFlow<List<ThreatDrillItem>> = _threatDeckQueue.asStateFlow()

    val _threatUpdateSchedule = MutableStateFlow(true)
    val threatUpdateSchedule: StateFlow<Boolean> = _threatUpdateSchedule.asStateFlow()

    val _openingDeckQueue = MutableStateFlow<List<OpeningDrillItem>>(emptyList())
    val openingDeckQueue: StateFlow<List<OpeningDrillItem>> = _openingDeckQueue.asStateFlow()

    val _openingUpdateSchedule = MutableStateFlow(true)
    val openingUpdateSchedule: StateFlow<Boolean> = _openingUpdateSchedule.asStateFlow()

    val _guidedReviewItems = MutableStateFlow<List<GuidedReviewItem>>(emptyList())
    val guidedReviewItems: StateFlow<List<GuidedReviewItem>> = _guidedReviewItems.asStateFlow()

    val _showGuidedReview = MutableStateFlow(false)
    val showGuidedReview: StateFlow<Boolean> = _showGuidedReview.asStateFlow()

    val _activeFocus = MutableStateFlow<FocusInfo?>(null)
    val activeFocus: StateFlow<FocusInfo?> = _activeFocus.asStateFlow()

    val _focusOutcome = MutableStateFlow<FocusOutcome?>(null)
    val focusOutcome: StateFlow<FocusOutcome?> = _focusOutcome.asStateFlow()

    val _showSettingsSheet = MutableStateFlow(false)
    val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

    val _showLicensesDialog = MutableStateFlow(false)
    val showLicensesDialog: StateFlow<Boolean> = _showLicensesDialog.asStateFlow()

    val _showNewGameSheet = MutableStateFlow(false)
    val showNewGameSheet: StateFlow<Boolean> = _showNewGameSheet.asStateFlow()

    val _showGamesSheet = MutableStateFlow(false)
    val showGamesSheet: StateFlow<Boolean> = _showGamesSheet.asStateFlow()

    val _autoPlayEngines = MutableStateFlow(true)
    val autoPlayEngines: StateFlow<Boolean> = _autoPlayEngines.asStateFlow()

    val _engineDelayMs = MutableStateFlow(450)
    val engineDelayMs: StateFlow<Int> = _engineDelayMs.asStateFlow()

    val _customMoveForEngine = MutableStateFlow(false)
    val customMoveForEngine: StateFlow<Boolean> = _customMoveForEngine.asStateFlow()

    var pendingCvCDelayJob: Job? = null
    var autoHintJob: Job? = null

    @Volatile
    var lastAutoHintKey: String? = null

    @Volatile
    var reviewInterruptedByPause = false

    @Volatile
    var reviewSessionId: Int = -1

    fun shouldAutoPlayEngineTurn(snap: SessionSnapshot): Boolean {
        if (!snap.isEngineTurn || snap.gameOver || snap.cursor != snap.totalPlies) return false
        if (_customMoveForEngine.value) return false
        return if (snap.isCvC) _autoPlayEngines.value else true
    }

    fun lastMoverIsEngine(snap: SessionSnapshot): Boolean {
        if (snap.totalPlies <= 0 || snap.cursor != snap.totalPlies) return false
        val prevSide = 1 - snap.stm
        return if (prevSide == 0) snap.whiteIsEngine else snap.blackIsEngine
    }

    fun applySnapshot(snap: SessionSnapshot) {
        _snapshot.value = snap
        _summary.value = BridgeParser.parseSummary(NativeBridge.nativeGetSummary())
    }

    fun isCurrentSession(sessionId: Int): Boolean =
        sessionId == _snapshot.value.sessionId

    fun persistCurrentGameLocked() {
        try {
            val raw = NativeBridge.nativeExportGame()
            val o = JSONObject(raw)
            if (!o.optBoolean("ok", false)) return
            val rec = SavedGameRecord.fromJson(o)
            if (rec.id.isNotBlank()) gameStore.saveGame(rec)
        } catch (_: Exception) {
        }
    }

    fun refreshSavedGamesLocked() {
        val res = gameStore.listGames()
        _savedGames.value = res.games
    }

    fun refreshAllLegalMovesLocked() {
        val snap = _snapshot.value
        val seq = BridgeParser.parseLegalMovesSeq(
            NativeBridge.nativeLegalMovesForFenAndMoves(snap.fen, emptyArray())
        )
        _allLegalMoves.value = seq.moves
    }

    fun clearOverlays() {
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
}
