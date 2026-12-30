package com.chesscoach.app.ui.learn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto
import com.chesscoach.app.state.LearnController
import com.chesscoach.app.state.TrainController

data class LearnUiState(
    val lessons: List<LessonSummaryDto>,
    val activeLesson: LessonDetailDto?,
    val completedCount: Int,
)

interface LearnActions {
    fun onBack()
    fun onOpenSettings()
    fun onOpenLesson(lessonId: String)
    fun onCloseLesson()
    fun onCompleteLesson(lessonId: String)
    fun onStartPracticePuzzles(theme: String)
    fun onStartLessonQuiz(theme: String, count: Int)
}

/**
 * Lifecycle-aware adapter binding Learn directly to [LearnController] and [TrainController].
 */
@Composable
fun rememberLearnBinding(
    learn: LearnController,
    train: TrainController,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
): Pair<LearnUiState, LearnActions> {
    val lessons by learn.lessons.collectAsState()
    val activeLesson by learn.activeLesson.collectAsState()
    val completedCount = remember(lessons) { lessons.count { it.done } }

    val state = LearnUiState(
        lessons = lessons,
        activeLesson = activeLesson,
        completedCount = completedCount,
    )

    val actions = remember(learn, train, onBack, onOpenSettings) {
        object : LearnActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onOpenLesson(lessonId: String) = learn.openLesson(lessonId)
            override fun onCloseLesson() = learn.closeLesson()
            override fun onCompleteLesson(lessonId: String) = learn.completeLesson(lessonId)
            override fun onStartPracticePuzzles(theme: String) {
                train.startPuzzleTheme(theme.ifEmpty { "any" })
            }
            override fun onStartLessonQuiz(theme: String, count: Int) {
                train.startQuiz(theme.ifEmpty { "mixed" }, count)
            }
        }
    }

    return state to actions
}
