package com.chesscoach.app.state

import com.chesscoach.app.data.BranchReviewCache
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.data.DrillDeckState
import com.chesscoach.app.data.GameStore
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ReviewCacheStore
import com.chesscoach.app.data.ReviewFingerprint
import com.chesscoach.app.data.SavedGameRecord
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
import com.chesscoach.app.nativebridge.OpeningConceptDto
import com.chesscoach.app.nativebridge.OpeningFamilyDto
import com.chesscoach.app.nativebridge.OpeningHubDto
import com.chesscoach.app.nativebridge.OpeningQuizDto
import com.chesscoach.app.nativebridge.OpeningTrapDto
import com.chesscoach.app.nativebridge.PosAnalysisDto
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ReviewBridge
import com.chesscoach.app.nativebridge.ReviewCacheCodec
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest

/**
 * Shared reactive state container owned by [com.chesscoach.app.ChessCoachViewModel].
 * Talks exclusively through typed `nativebridge` gateways (zero JSON / raw JNI).
 */
class SessionStateHolder(
    private val gameStore: GameStore,
    val reviewCacheStore: ReviewCacheStore,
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

    val _reviewSettingsMismatch = MutableStateFlow<String?>(null)
    val reviewSettingsMismatch: StateFlow<String?> = _reviewSettingsMismatch.asStateFlow()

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

    val _openingHub = MutableStateFlow(OpeningHubDto())
    val openingHub: StateFlow<OpeningHubDto> = _openingHub.asStateFlow()

    val _openingMode = MutableStateFlow(OpeningTrainerMode.HUB)
    val openingMode: StateFlow<OpeningTrainerMode> = _openingMode.asStateFlow()

    val _activeOpeningFamily = MutableStateFlow<OpeningFamilyDto?>(null)
    val activeOpeningFamily: StateFlow<OpeningFamilyDto?> = _activeOpeningFamily.asStateFlow()

    val _openingSparStyle = MutableStateFlow(OpeningSparStyle.SPAR)
    val openingSparStyle: StateFlow<OpeningSparStyle> = _openingSparStyle.asStateFlow()

    val _openingBlunderCheck = MutableStateFlow(true)
    val openingBlunderCheck: StateFlow<Boolean> = _openingBlunderCheck.asStateFlow()

    val _openingTraps = MutableStateFlow<List<OpeningTrapDto>>(emptyList())
    val openingTraps: StateFlow<List<OpeningTrapDto>> = _openingTraps.asStateFlow()

    val _openingQuizzes = MutableStateFlow<List<OpeningQuizDto>>(emptyList())
    val openingQuizzes: StateFlow<List<OpeningQuizDto>> = _openingQuizzes.asStateFlow()

    val _openingConcepts = MutableStateFlow<List<OpeningConceptDto>>(emptyList())
    val openingConcepts: StateFlow<List<OpeningConceptDto>> = _openingConcepts.asStateFlow()

    val _openingPunishState = MutableStateFlow<OpeningPunishUiState>(OpeningPunishUiState.Idle)
    val openingPunishState: StateFlow<OpeningPunishUiState> = _openingPunishState.asStateFlow()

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

    // In-memory overlay for the active game's saved review branch ("main" or "var:<hash>").
    private val reviewCacheLock = Any()
    private var activeCachedGameId: String? = null
    private var activeCachedBranch: BranchReviewCache? = null
    private var decodedCachedReviews: Map<Int, ReviewDto> = emptyMap()
    private var cachedSummary: GameSummaryDto? = null
    private val dismissedMismatchKeys = mutableSetOf<String>()

    fun currentFingerprint(): ReviewFingerprint {
        val st = _settings.value
        return ReviewFingerprint(
            depth = st.depth,
            searchTimeMs = st.searchTimeMs,
            multiPv = st.multiPv,
            level = st.level,
        )
    }

    fun branchKeyFor(snap: SessionSnapshot): String =
        if (!snap.inVariation) ReviewCacheStore.MAIN_BRANCH_KEY
        else "var:${lineHashFor(snap)}"

    fun lineHashFor(snap: SessionSnapshot): String {
        val raw = buildString {
            append(snap.startFen)
            append('|')
            for (i in snap.moves.indices) {
                if (i > 0) append(',')
                append(snap.moves[i].uci)
            }
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return buildString(16) {
            for (i in 0 until 8) {
                append(((digest[i].toInt() and 0xFF) or 0x100).toString(16).substring(1))
            }
        }
    }

    fun activeBranchCache(): BranchReviewCache? = synchronized(reviewCacheLock) { activeCachedBranch }

    fun activeDecodedCachedReviews(): Map<Int, ReviewDto> = synchronized(reviewCacheLock) { decodedCachedReviews }

    fun isStatsAlreadyRecorded(gameId: String, branchKey: String, lineHash: String): Boolean {
        val saved = reviewCacheStore.loadGameReviews(gameId)?.branches?.get(branchKey) ?: return false
        return saved.lineHash == lineHash && saved.statsRecorded
    }

    fun clearActiveReviewCache() {
        synchronized(reviewCacheLock) {
            activeCachedGameId = null
            activeCachedBranch = null
            decodedCachedReviews = emptyMap()
            cachedSummary = null
        }
        _reviewSettingsMismatch.value = null
    }

    /**
     * Loads any saved review matching the active game + branch ("main" or variation).
     * Never mixes a main-line review into a variation branch or vice versa.
     */
    fun hydrateSavedReviewForCurrentBranch(snap: SessionSnapshot) {
        val branchKey = branchKeyFor(snap)
        val lineHash = lineHashFor(snap)
        val branch = if (snap.totalPlies > 0) {
            reviewCacheStore.loadGameReviews(snap.gameId)?.branches?.get(branchKey)
                ?.takeIf { it.lineHash == lineHash && it.reviewsByPlyJson.isNotEmpty() }
        } else {
            null
        }
        if (branch == null) {
            clearActiveReviewCache()
            applySnapshot(snap)
            return
        }
        val decodedReviews = buildMap {
            for ((ply, json) in branch.reviewsByPlyJson) {
                ReviewCacheCodec.decodeReview(json)?.let { put(ply, it) }
            }
        }
        val decodedSummary = branch.summaryJson?.let(ReviewCacheCodec::decodeSummary)
        synchronized(reviewCacheLock) {
            activeCachedGameId = snap.gameId
            activeCachedBranch = branch
            decodedCachedReviews = decodedReviews
            cachedSummary = decodedSummary
        }
        refreshReviewMismatchForCurrentSettings()
        applySnapshot(snap)
    }

    /** Stores a branch review snapshot and updates the active in-memory overlay immediately. */
    fun saveAndActivateBranchReview(
        gameId: String,
        branch: BranchReviewCache,
        decodedReviews: Map<Int, ReviewDto>,
        summary: GameSummaryDto?,
    ) {
        reviewCacheStore.saveBranch(gameId, branch)
        synchronized(reviewCacheLock) {
            if (_snapshot.value.gameId == gameId && branchKeyFor(_snapshot.value) == branch.branchKey) {
                activeCachedGameId = gameId
                activeCachedBranch = branch
                decodedCachedReviews = decodedReviews
                cachedSummary = summary
            }
        }
        refreshReviewMismatchForCurrentSettings()
    }

    fun dismissReviewMismatch() {
        val key = synchronized(reviewCacheLock) {
            val branch = activeCachedBranch ?: return
            val gid = activeCachedGameId ?: return
            "$gid|${branch.branchKey}|${branch.fingerprint}|${currentFingerprint()}"
        }
        synchronized(reviewCacheLock) { dismissedMismatchKeys += key }
        _reviewSettingsMismatch.value = null
    }

    fun clearReviewMismatch() {
        _reviewSettingsMismatch.value = null
    }

    fun refreshReviewMismatchForCurrentSettings() {
        val current = currentFingerprint()
        val label = synchronized(reviewCacheLock) {
            val branch = activeCachedBranch ?: return@synchronized null
            val gid = activeCachedGameId ?: return@synchronized null
            if (branch.reviewsByPlyJson.isEmpty()) return@synchronized null
            val key = "$gid|${branch.branchKey}|${branch.fingerprint}|$current"
            if (key in dismissedMismatchKeys) return@synchronized null
            branch.fingerprint.diffLabel(current)
        }
        _reviewSettingsMismatch.value = label
    }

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
        val merged = mergeCachedOverlay(snap)
        _snapshot.value = merged
        val liveSummary = ReviewBridge.getSummary()
        val streamingActive = reviewSessionId == snap.sessionId
        val resolvedSummary = synchronized(reviewCacheLock) {
            val matchesCache = activeCachedGameId == snap.gameId &&
                activeCachedBranch?.branchKey == branchKeyFor(snap) &&
                activeCachedBranch?.lineHash == lineHashFor(snap)
            when {
                streamingActive -> liveSummary
                matchesCache && cachedSummary != null && (!liveSummary.hasAnyReview || !snap.allReviewed) -> cachedSummary
                else -> liveSummary
            }
        }
        _summary.value = resolvedSummary
    }

    private fun mergeCachedOverlay(snap: SessionSnapshot): SessionSnapshot {
        val (branch, cachedReviews) = synchronized(reviewCacheLock) {
            val matches = activeCachedGameId == snap.gameId &&
                activeCachedBranch?.branchKey == branchKeyFor(snap) &&
                activeCachedBranch?.lineHash == lineHashFor(snap)
            if (matches) activeCachedBranch to decodedCachedReviews else null to emptyMap()
        }
        if (branch == null || cachedReviews.isEmpty()) return snap
        val mergedMoves = snap.moves.mapIndexed { idx, move ->
            val cr = cachedReviews[idx]
            if (move.reviewed || cr == null) {
                move
            } else {
                move.copy(
                    reviewed = true,
                    cls = cr.cls,
                    symbol = cr.symbol,
                    color = cr.color,
                    theme = cr.theme,
                    drop = cr.drop,
                    bestSan = cr.bestSan,
                    bestUci = cr.bestUci,
                    leftBook = cr.leftBook,
                    theoryMoves = cr.theoryMoves,
                    beforeFen = cr.beforeFen,
                )
            }
        }
        val mergedAllReviewed = mergedMoves.isNotEmpty() && mergedMoves.all { it.reviewed }
        val mergedReview = snap.review ?: if (snap.cursor > 0) cachedReviews[snap.cursor - 1] else null
        val mergedGraph = if (branch.evalGraph.isNotEmpty()) {
            val size = maxOf(snap.evalGraph.size, branch.evalGraph.size)
            List(size) { i -> snap.evalGraph.getOrNull(i) ?: branch.evalGraph.getOrNull(i) }
        } else {
            snap.evalGraph
        }
        return snap.copy(
            moves = mergedMoves,
            allReviewed = mergedAllReviewed,
            review = mergedReview,
            evalGraph = mergedGraph,
        )
    }

    fun isCurrentSession(sessionId: Int): Boolean =
        sessionId == _snapshot.value.sessionId

    fun persistCurrentGameLocked() {
        val export = GameBridge.exportGame() ?: return
        if (export.id.isNotBlank()) {
            gameStore.saveGame(export.toSavedGameRecord())
        }
    }

    fun refreshSavedGamesLocked() {
        _savedGames.value = gameStore.listGames().games
    }

    fun refreshAllLegalMovesLocked() {
        val snap = _snapshot.value
        val seq = GameBridge.legalMovesSeq(snap.fen, emptyList())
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
