package com.chesscoach.app.ui.progress

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.nativebridge.ProgressDto
import com.chesscoach.app.state.ProgressController
import com.chesscoach.app.state.SettingsLibraryController
import com.chesscoach.app.state.TrainController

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
    progressController: ProgressController,
    settingsController: SettingsLibraryController,
    trainController: TrainController,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
): Pair<ProgressUiState, ProgressActions> {
    val progress by progressController.progress.collectAsState()
    val settings by settingsController.settings.collectAsState()

    val state = ProgressUiState(
        progress = progress,
        currentLevel = settings.level,
        dismissedSuggestedLevel = settings.dismissedSuggestedLevel,
    )

    val actions = remember(settingsController, trainController, onBack, onOpenSettings) {
        object : ProgressActions {
            override fun onBack() = onBack()
            override fun onOpenSettings() = onOpenSettings()
            override fun onAcceptSuggestedLevel(level: Int) = settingsController.acceptSuggestedLevel(level)
            override fun onDismissSuggestedLevel(level: Int) = settingsController.dismissSuggestedLevel(level)
            override fun onHandleActionLink(action: String, arg: String) = settingsController.handleActionLink(action, arg)
            override fun onStartPuzzleTheme(themeId: String) = trainController.startPuzzleTheme(themeId)
        }
    }

    return state to actions
}
