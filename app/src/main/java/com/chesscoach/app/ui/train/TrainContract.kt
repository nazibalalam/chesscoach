package com.chesscoach.app.ui.train

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.ActiveMistakeDeckSession
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.TrainSection
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ThreatsAgainstDto

data class TrainTabItem(
    val section: TrainSection,
    val label: String,
    val badgeCount: Int = 0,
)

data class TrainUiState(
    val section: TrainSection,
    val tabs: List<TrainTabItem>,
    // Puzzles
    val puzzleThemes: List<PuzzleThemeDto>,
    val puzzleTotalCount: Int,
    val selectedPuzzleTheme: String,
    val activePuzzle: PuzzleDto?,
    val puzzleRating: Int,
    val puzzleStreak: Int,
    // Quiz
    val quizQuestions: List<QuizQuestionDto>,
    // Mistake deck
    val mistakeSession: ActiveMistakeDeckSession?,
    val mistakeDueCount: Int,
    val mistakeActiveCount: Int,
    // Threat deck
    val threatQueue: List<ThreatDrillItem>,
    val threatUpdateSchedule: Boolean,
    val threatDueCount: Int,
    val threatActiveCount: Int,
    // Opening repair deck
    val openingQueue: List<OpeningDrillItem>,
    val openingUpdateSchedule: Boolean,
    val openingDueCount: Int,
    val openingActiveCount: Int,
)

interface TrainActions {
    fun onBack()
    fun onOpenSettings()
    fun onSelectSection(section: TrainSection)
    // Shared engine helpers
    suspend fun getLegalMovesForFenAndMoves(fen: String, moves: List<String>): LegalMovesSeqDto
    suspend fun getThreatsAgainst(fen: String, victimColor: Int): ThreatsAgainstDto?
    // Puzzles
    fun onSelectPuzzleTheme(themeId: String)
    fun onNextPuzzle()
    fun onRecordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int)
    // Quiz
    fun onStartQuiz(kind: String, count: Int)
    fun onRecordQuizResult(kind: String, score: Int, total: Int)
    fun onOpenLesson(lessonId: String)
    // Mistakes
    fun onStartDueMistakes()
    fun onPractiseAllMistakes()
    fun onRecordMistakeOutcome(item: MistakeDrillItem, solved: Boolean)
    fun onAdvanceMistakeDeck()
    // Threats
    fun onStartThreatDrills(dueOnly: Boolean)
    fun onRecordThreatOutcome(item: ThreatDrillItem, solved: Boolean)
    fun onAdvanceThreatDeck()
    // Openings
    fun onStartOpeningDrills(dueOnly: Boolean)
    fun onRecordOpeningOutcome(item: OpeningDrillItem, solved: Boolean)
    fun onAdvanceOpeningDeck()
}

/**
 * Thin lifecycle-aware adapter binding [ChessCoachViewModel] to pure
 * [TrainUiState] + [TrainActions] contracts.
 */
@Composable
fun rememberTrainBinding(
    vm: ChessCoachViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
): Pair<TrainUiState, TrainActions> {
    val section by vm.trainSection.collectAsState()
    val drills by vm.drills.collectAsState()
    val puzzleThemes by vm.puzzleThemes.collectAsState()
    val puzzleTotalCount by vm.puzzleTotalCount.collectAsState()
    val selectedPuzzleTheme by vm.selectedPuzzleTheme.collectAsState()
    val activePuzzle by vm.activePuzzle.collectAsState()
    val progress by vm.progress.collectAsState()
    val quizQuestions by vm.quizQuestions.collectAsState()
    val mistakeSession by vm.mistakeDeckSession.collectAsState()
    val threatQueue by vm.threatDeckQueue.collectAsState()
    val threatUpdateSchedule by vm.threatUpdateSchedule.collectAsState()
    val openingQueue by vm.openingDeckQueue.collectAsState()
    val openingUpdateSchedule by vm.openingUpdateSchedule.collectAsState()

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
            vm.selectTrainSection(TrainSection.PUZZLES)
        }
    }

    val tabs = remember(mistakeDue, hasThreats, threatDue, hasOpenings, openingDue) {
        buildList {
            add(TrainTabItem(TrainSection.PUZZLES, "Puzzles"))
            add(TrainTabItem(TrainSection.QUIZ, "Quiz"))
            add(TrainTabItem(TrainSection.MISTAKES, "Mistakes", mistakeDue))
            if (hasThreats) add(TrainTabItem(TrainSection.THREATS, "Threats", threatDue))
            if (hasOpenings) add(TrainTabItem(TrainSection.OPENINGS, "Openings", openingDue))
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
    )

    val actions = remember(vm, onBack, onOpenSettings) {
        object : TrainActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onSelectSection(section: TrainSection) = vm.selectTrainSection(section)
            override suspend fun getLegalMovesForFenAndMoves(fen: String, moves: List<String>) =
                vm.getLegalMovesForFenAndMoves(fen, moves)
            override suspend fun getThreatsAgainst(fen: String, victimColor: Int) =
                vm.getThreatsAgainst(fen, victimColor)
            override fun onSelectPuzzleTheme(themeId: String) =
                vm.startPuzzleTheme(themeId, switchToTab = false)
            override fun onNextPuzzle() = vm.loadNextPuzzle()
            override fun onRecordPuzzleResult(puzzle: PuzzleDto, solved: Boolean, hintsUsed: Int) =
                vm.recordPuzzleResult(puzzle, solved = solved, hintsUsed = hintsUsed)
            override fun onStartQuiz(kind: String, count: Int) =
                vm.startQuiz(kind, count, switchToTab = false)
            override fun onRecordQuizResult(kind: String, score: Int, total: Int) =
                vm.recordQuizResult(kind, score, total)
            override fun onOpenLesson(lessonId: String) = vm.openLesson(lessonId)
            override fun onStartDueMistakes() = vm.startDueMistakeDrills()
            override fun onPractiseAllMistakes() = vm.practiseAllActiveMistakes()
            override fun onRecordMistakeOutcome(item: MistakeDrillItem, solved: Boolean) =
                vm.recordMistakeDeckOutcome(item, solved)
            override fun onAdvanceMistakeDeck() = vm.advanceMistakeDeck()
            override fun onStartThreatDrills(dueOnly: Boolean) = vm.startThreatDrills(dueOnly)
            override fun onRecordThreatOutcome(item: ThreatDrillItem, solved: Boolean) =
                vm.recordThreatDeckOutcome(item, solved)
            override fun onAdvanceThreatDeck() = vm.advanceThreatDeck()
            override fun onStartOpeningDrills(dueOnly: Boolean) = vm.startOpeningDrills(dueOnly)
            override fun onRecordOpeningOutcome(item: OpeningDrillItem, solved: Boolean) =
                vm.recordOpeningDeckOutcome(item, solved)
            override fun onAdvanceOpeningDeck() = vm.advanceOpeningDeck()
        }
    }

    return state to actions
}
