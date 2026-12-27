package com.chesscoach.app.ui.learn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto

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
 * Thin lifecycle-aware adapter binding [ChessCoachViewModel] to pure
 * [LearnUiState] + [LearnActions] contracts.
 */
@Composable
fun rememberLearnBinding(
    vm: ChessCoachViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
): Pair<LearnUiState, LearnActions> {
    val lessons by vm.lessons.collectAsState()
    val activeLesson by vm.activeLesson.collectAsState()
    val completedCount = remember(lessons) { lessons.count { it.done } }

    val state = LearnUiState(
        lessons = lessons,
        activeLesson = activeLesson,
        completedCount = completedCount,
    )

    val actions = remember(vm, onBack, onOpenSettings) {
        object : LearnActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onOpenLesson(lessonId: String) = vm.openLesson(lessonId)
            override fun onCloseLesson() = vm.closeLesson()
            override fun onCompleteLesson(lessonId: String) = vm.completeLesson(lessonId)
            override fun onStartPracticePuzzles(theme: String) {
                vm.startPuzzleTheme(theme.ifEmpty { "any" })
            }
            override fun onStartLessonQuiz(theme: String, count: Int) {
                vm.startQuiz(theme.ifEmpty { "mixed" }, count)
            }
        }
    }

    return state to actions
}
