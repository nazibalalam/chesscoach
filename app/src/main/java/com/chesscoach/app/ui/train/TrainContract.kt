package com.chesscoach.app.ui.train

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.BookBranchDto
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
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
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.state.ActiveMistakeDeckSession
import com.chesscoach.app.state.LearnController
import com.chesscoach.app.state.OpeningPunishUiState
import com.chesscoach.app.state.OpeningSparStyle
import com.chesscoach.app.state.OpeningTrainerMode
import com.chesscoach.app.state.ProgressController
import com.chesscoach.app.state.TrainController
import com.chesscoach.app.state.TrainSection

data class TrainTabItem(
    val section: TrainSection,
    val label: String,
    val badgeCount: Int = 0,
)

data class TrainUiState(
    val section: TrainSection,
    val tabs: List<TrainTabItem>,
    val puzzleThemes: List<PuzzleThemeDto>,
    val puzzleTotalCount: Int,
    val selectedPuzzleTheme: String,
    val activePuzzle: PuzzleDto?,
    val puzzleRating: Int,
    val puzzleStreak: Int,
    val quizQuestions: List<QuizQuestionDto>,
    val mistakeSession: ActiveMistakeDeckSession?,
    val mistakeDueCount: Int,
    val mistakeActiveCount: Int,
    val threatQueue: List<ThreatDrillItem>,
    val threatUpdateSchedule: Boolean,
    val threatDueCount: Int,
    val threatActiveCount: Int,
    val openingQueue: List<OpeningDrillItem>,
    val openingUpdateSchedule: Boolean,
    val openingDueCount: Int,
    val openingActiveCount: Int,
    val openingHub: OpeningHubDto,
    val openingMode: OpeningTrainerMode,
    val activeOpeningFamily: OpeningFamilyDto?,
    val openingSparStyle: OpeningSparStyle,
    val openingBlunderCheck: Boolean,
    val openingTraps: List<OpeningTrapDto>,
    val openingQuizzes: List<OpeningQuizDto>,
    val openingConcepts: List<OpeningConceptDto>,
    val openingPunishState: OpeningPunishUiState,
)

interface TrainActions {
    fun onBack()
    fun onOpenSettings()
    fun onSelectSection(section: TrainSection)
    suspend fun getLegalMovesForFenAndMoves(fen: String, moves: List<String>): LegalMovesSeqDto
    suspend fun getThreatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto?
    fun onSelectPuzzleTheme(themeId: String)
    fun onNextPuzzle()
    fun onRecordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int)
    fun onStartQuiz(kind: String, count: Int)
    fun onRecordQuizResult(kind: String, score: Int, total: Int)
    fun onOpenLesson(lessonId: String)
    fun onStartDueMistakes()
    fun onPractiseAllMistakes()
    fun onRecordMistakeOutcome(item: MistakeDrillItem, solved: Boolean)
    fun onAdvanceMistakeDeck()
    fun onStartThreatDrills(dueOnly: Boolean)
    fun onRecordThreatOutcome(item: ThreatDrillItem, solved: Boolean)
    fun onAdvanceThreatDeck()
    fun onStartOpeningDrills(dueOnly: Boolean)
    fun onRecordOpeningOutcome(item: OpeningDrillItem, solved: Boolean)
    fun onAdvanceOpeningDeck()

    // Pure C++17 Interactive Opening Trainer
    fun onOpenOpeningHub()
    fun onOpenOpeningFamily(family: OpeningFamilyDto, style: OpeningSparStyle)
    fun onOpenNextOpeningFamily(currentId: String)
    fun onSetOpeningSparStyle(style: OpeningSparStyle)
    fun onSetOpeningBlunderCheck(enabled: Boolean)
    fun onStartOpeningTraps(familyId: String)
    fun onStartOpeningQuizzes(familyId: String)
    fun onStartOpeningConcepts(familyId: String)
    suspend fun inspectOpeningPosition(fen: String, familyId: String, expectedUci: String): OpeningPositionDto
    suspend fun pickOpeningSparringReply(
        fen: String,
        familyId: String,
        preferredUci: String,
        preferSurprise: Boolean,
    ): BookBranchDto?
    suspend fun evaluateOpeningMove(
        prevFen: String,
        userUci: String,
        familyId: String,
        expectedUci: String,
    ): OpeningMoveEvalDto
    fun onRecordOpeningRun(familyId: String, accuracyPct: Int, blundersInRun: Int, cleanRun: Boolean)
    fun onRecordOpeningTrapResult(trapId: String, solved: Boolean)
    fun onRecordOpeningQuizResult(correct: Boolean)
    fun onRecordOpeningConceptResult(correct: Boolean)
    fun onResetOpeningProgress()
    fun onCancelOpeningPunish()
    fun onAnalyzeOpeningPunish(prevFen: String, playedUci: String)
}

/**
 * Lifecycle-aware adapter binding Train directly to [TrainController], [ProgressController], and [LearnController].
 */
@Composable
fun rememberTrainBinding(
    train: TrainController,
    progressController: ProgressController,
    learn: LearnController,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
): Pair<TrainUiState, TrainActions> {
    val section by train.section.collectAsState()
    val drills by train.drills.collectAsState()
    val puzzleThemes by train.puzzleThemes.collectAsState()
    val puzzleTotalCount by train.puzzleTotalCount.collectAsState()
    val selectedPuzzleTheme by train.selectedPuzzleTheme.collectAsState()
    val activePuzzle by train.activePuzzle.collectAsState()
    val progress by progressController.progress.collectAsState()
    val quizQuestions by train.quizQuestions.collectAsState()
    val mistakeSession by train.mistakeDeckSession.collectAsState()
    val threatQueue by train.threatDeckQueue.collectAsState()
    val threatUpdateSchedule by train.threatUpdateSchedule.collectAsState()
    val openingQueue by train.openingDeckQueue.collectAsState()
    val openingUpdateSchedule by train.openingUpdateSchedule.collectAsState()
    val openingHub by train.openingHub.collectAsState()
    val openingMode by train.openingMode.collectAsState()
    val activeOpeningFamily by train.activeOpeningFamily.collectAsState()
    val openingSparStyle by train.openingSparStyle.collectAsState()
    val openingBlunderCheck by train.openingBlunderCheck.collectAsState()
    val openingTraps by train.openingTraps.collectAsState()
    val openingQuizzes by train.openingQuizzes.collectAsState()
    val openingConcepts by train.openingConcepts.collectAsState()
    val openingPunishState by train.openingPunishState.collectAsState()

    val mistakeDue = remember(drills) { drills.dueMistakes().size }
    val mistakeActive = remember(drills) { drills.activeMistakes().size }
    val threatDue = remember(drills) { drills.dueThreats().size }
    val threatActive = remember(drills) { drills.activeThreats().size }
    val openingDue = remember(drills) { drills.dueOpenings().size }
    val openingActive = remember(drills) { drills.activeOpenings().size }

    val hasThreats = threatActive > 0
    val hasOpenings = openingActive > 0

    LaunchedEffect(hasThreats, hasOpenings, section) {
        if ((section == TrainSection.THREATS && !hasThreats) ||
            (section == TrainSection.OPENINGS && !hasOpenings)
        ) {
            train.selectSection(TrainSection.PUZZLES)
        }
    }

    val tabs = remember(mistakeDue, openingHub.dueCount, hasThreats, threatDue, hasOpenings, openingDue) {
        buildList {
            add(TrainTabItem(TrainSection.PUZZLES, "Puzzles"))
            add(TrainTabItem(TrainSection.REPERTOIRE, "Openings", openingHub.dueCount))
            add(TrainTabItem(TrainSection.QUIZ, "Quiz"))
            add(TrainTabItem(TrainSection.MISTAKES, "Mistakes", mistakeDue))
            if (hasThreats) add(TrainTabItem(TrainSection.THREATS, "Threats", threatDue))
            if (hasOpenings) add(TrainTabItem(TrainSection.OPENINGS, "Repair", openingDue))
        }
    }

    val state = TrainUiState(
        section = section,
        tabs = tabs,
        puzzleThemes = puzzleThemes,
        puzzleTotalCount = puzzleTotalCount,
        selectedPuzzleTheme = selectedPuzzleTheme,
        activePuzzle = activePuzzle,
        puzzleRating = progress.puzzleRating,
        puzzleStreak = progress.streak,
        quizQuestions = quizQuestions,
        mistakeSession = mistakeSession,
        mistakeDueCount = mistakeDue,
        mistakeActiveCount = mistakeActive,
        threatQueue = threatQueue,
        threatUpdateSchedule = threatUpdateSchedule,
        threatDueCount = threatDue,
        threatActiveCount = threatActive,
        openingQueue = openingQueue,
        openingUpdateSchedule = openingUpdateSchedule,
        openingDueCount = openingDue,
        openingActiveCount = openingActive,
        openingHub = openingHub,
        openingMode = openingMode,
        activeOpeningFamily = activeOpeningFamily,
        openingSparStyle = openingSparStyle,
        openingBlunderCheck = openingBlunderCheck,
        openingTraps = openingTraps,
        openingQuizzes = openingQuizzes,
        openingConcepts = openingConcepts,
        openingPunishState = openingPunishState,
    )

    val actions = remember(train, learn, onBack, onOpenSettings) {
        object : TrainActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onSelectSection(section: TrainSection) = train.selectSection(section)
            override suspend fun getLegalMovesForFenAndMoves(fen: String, moves: List<String>) =
                train.getLegalMovesForFenAndMoves(fen, moves)
            override suspend fun getThreatsAgainst(fen: String, victimColor: Int) =
                train.getThreatsAgainst(fen, victimColor)
            override fun onSelectPuzzleTheme(themeId: String) =
                train.startPuzzleTheme(themeId, switchToTab = false)
            override fun onNextPuzzle() = train.loadNextPuzzle()
            override fun onRecordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) =
                train.recordPuzzleResult(puzzle, solved = solved, hintsUsed = hintsUsed)
            override fun onStartQuiz(kind: String, count: Int) =
                train.startQuiz(kind, count, switchToTab = false)
            override fun onRecordQuizResult(kind: String, score: Int, total: Int) =
                train.recordQuizResult(kind, score, total)
            override fun onOpenLesson(lessonId: String) = learn.openLesson(lessonId)
            override fun onStartDueMistakes() = train.startDueMistakeDrills()
            override fun onPractiseAllMistakes() = train.practiseAllActiveMistakes()
            override fun onRecordMistakeOutcome(item: MistakeDrillItem, solved: Boolean) =
                train.recordMistakeDeckOutcome(item, solved)
            override fun onAdvanceMistakeDeck() = train.advanceMistakeDeck()
            override fun onStartThreatDrills(dueOnly: Boolean) = train.startThreatDrills(dueOnly)
            override fun onRecordThreatOutcome(item: ThreatDrillItem, solved: Boolean) =
                train.recordThreatDeckOutcome(item, solved)
            override fun onAdvanceThreatDeck() = train.advanceThreatDeck()
            override fun onStartOpeningDrills(dueOnly: Boolean) = train.startOpeningDrills(dueOnly)
            override fun onRecordOpeningOutcome(item: OpeningDrillItem, solved: Boolean) =
                train.recordOpeningDeckOutcome(item, solved)
            override fun onAdvanceOpeningDeck() = train.advanceOpeningDeck()
            override fun onOpenOpeningHub() = train.openOpeningHub()
            override fun onOpenOpeningFamily(family: OpeningFamilyDto, style: OpeningSparStyle) =
                train.openOpeningFamily(family, style)
            override fun onOpenNextOpeningFamily(currentId: String) =
                train.openNextOpeningFamily(currentId)
            override fun onSetOpeningSparStyle(style: OpeningSparStyle) =
                train.setOpeningSparStyle(style)
            override fun onSetOpeningBlunderCheck(enabled: Boolean) =
                train.setOpeningBlunderCheck(enabled)
            override fun onStartOpeningTraps(familyId: String) =
                train.startOpeningTraps(familyId)
            override fun onStartOpeningQuizzes(familyId: String) =
                train.startOpeningQuizzes(familyId)
            override fun onStartOpeningConcepts(familyId: String) =
                train.startOpeningConcepts(familyId)
            override suspend fun inspectOpeningPosition(fen: String, familyId: String, expectedUci: String) =
                train.inspectOpeningPosition(fen, familyId, expectedUci)
            override suspend fun pickOpeningSparringReply(
                fen: String,
                familyId: String,
                preferredUci: String,
                preferSurprise: Boolean,
            ) = train.pickOpeningSparringReply(fen, familyId, preferredUci, preferSurprise)
            override suspend fun evaluateOpeningMove(
                prevFen: String,
                userUci: String,
                familyId: String,
                expectedUci: String,
            ) = train.evaluateOpeningMove(prevFen, userUci, familyId, expectedUci)
            override fun onRecordOpeningRun(familyId: String, accuracyPct: Int, blundersInRun: Int, cleanRun: Boolean) =
                train.recordOpeningRun(familyId, accuracyPct, blundersInRun, cleanRun)
            override fun onRecordOpeningTrapResult(trapId: String, solved: Boolean) =
                train.recordOpeningTrapResult(trapId, solved)
            override fun onRecordOpeningQuizResult(correct: Boolean) =
                train.recordOpeningQuizResult(correct)
            override fun onRecordOpeningConceptResult(correct: Boolean) =
                train.recordOpeningConceptResult(correct)
            override fun onResetOpeningProgress() = train.resetOpeningProgress()
            override fun onCancelOpeningPunish() = train.cancelOpeningPunish()
            override fun onAnalyzeOpeningPunish(prevFen: String, playedUci: String) =
                train.analyzeOpeningPunish(prevFen, playedUci)
        }
    }

    return state to actions
}
