package com.chesscoach.app.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.ProgressDto

data class ProgressUiState(
    val progress: ProgressDto,
    val currentLevel: Int,
    val dismissedSuggestedLevel: Int,
) {
    val showLevelSuggestion: Boolean
        get() = progress.suggestedLevel > currentLevel &&
            progress.suggestedLevel != dismissedSuggestedLevel
}

interface ProgressActions {
    fun onBack()
    fun onOpenSettings()
    fun onAcceptSuggestedLevel(level: Int)
    fun onDismissSuggestedLevel(level: Int)
    fun onHandleActionLink(action: String, arg: String)
    fun onStartPuzzleTheme(themeId: String)
}

@Composable
fun rememberProgressBinding(
    vm: ChessCoachViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
): Pair<ProgressUiState, ProgressActions> {
    val progress by vm.progress.collectAsState()
    val settings by vm.settings.collectAsState()

    val state = ProgressUiState(
        progress = progress,
        currentLevel = settings.level,
        dismissedSuggestedLevel = settings.dismissedSuggestedLevel,
    )

    val actions = remember(vm, onBack, onOpenSettings) {
        object : ProgressActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onAcceptSuggestedLevel(level: Int) = vm.acceptSuggestedLevel(level)
            override fun onDismissSuggestedLevel(level: Int) = vm.dismissSuggestedLevel(level)
            override fun onHandleActionLink(action: String, arg: String) = vm.handleActionLink(action, arg)
            override fun onStartPuzzleTheme(themeId: String) = vm.startPuzzleTheme(themeId)
        }
    }

    return state to actions
}
