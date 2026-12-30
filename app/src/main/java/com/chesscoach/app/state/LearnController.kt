package com.chesscoach.app.state

import com.chesscoach.app.nativebridge.LearnBridge
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.nativebridge.LessonSummaryDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Manages curriculum lessons list, active lesson reader, and lesson completion. */
class LearnController(
    private val scope: CoroutineScope,
    private val runtime: EngineRuntime,
    private val state: SessionStateHolder,
    private val progress: ProgressController,
) {
    val lessons: StateFlow<List<LessonSummaryDto>> = state.lessons
    val activeLesson: StateFlow<LessonDetailDto?> = state.activeLesson

    fun refreshLessons() {
        scope.launch(runtime.stateDispatcher) {
            state._lessons.value = LearnBridge.lessons()
        }
    }

    fun openLesson(id: String) {
        scope.launch(runtime.stateDispatcher) {
            val detail = LearnBridge.lessonDetail(id)
            if (detail != null) {
                state._activeLesson.value = detail
                state._tab.value = AppTab.LEARN
            }
        }
    }

    fun closeLesson() {
        state._activeLesson.value = null
    }

    fun completeLesson(id: String) {
        scope.launch(runtime.stateDispatcher) {
            LearnBridge.completeLesson(id)
            state._lessons.value = LearnBridge.lessons()
            progress.refreshProgress()
        }
    }
}
