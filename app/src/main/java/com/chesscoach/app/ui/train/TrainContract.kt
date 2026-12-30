package com.chesscoach.app.ui.train

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.data.MistakeDrillItem
import com.chesscoach.app.data.OpeningDrillItem
import com.chesscoach.app.data.ThreatDrillItem
import com.chesscoach.app.nativebridge.LegalMovesSeqDto
import com.chesscoach.app.nativebridge.PuzzleDto
import com.chesscoach.app.nativebridge.PuzzleThemeDto
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.state.ActiveMistakeDeckSession
import com.chesscoach.app.state.LearnController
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
        }
    }

    return state to actions
}
