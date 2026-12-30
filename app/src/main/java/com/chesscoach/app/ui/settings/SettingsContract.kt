package com.chesscoach.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.state.EngineLifecycleController
import com.chesscoach.app.state.GameLifecycleController
import com.chesscoach.app.state.SettingsLibraryController
import com.chesscoach.app.ui.theme.ThemeRegistry

data class SettingsUiState(
    val settings: CoachSettings,
    val engineName: String,
    val engineReady: Boolean,
) {
    val activeThemeId: String get() = ThemeRegistry.resolveId(settings.themePreset)
}

interface SettingsActions {
    fun onBack()
    fun onSetLevel(level: Int)
    fun onUpdateSettings(transform: (CoachSettings) -> CoachSettings)
    fun onSelectTheme(themeId: String, defaultAccentId: String)
    fun onSelectAccent(accentId: String)
    fun onSelectBoard(boardId: String)
    fun onRestartEngine()
    fun onExportBackup()
    fun onImportBackup()
    fun onOpenLicenses()
}

@Composable
fun rememberSettingsBinding(
    settingsController: SettingsLibraryController,
    engineController: EngineLifecycleController,
    gameController: GameLifecycleController,
    onBack: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onOpenLicenses: () -> Unit,
    onShowToast: (String) -> Unit,
): Pair<SettingsUiState, SettingsActions> {
    val settings by settingsController.settings.collectAsState()
    val engineName by engineController.engineName.collectAsState()
    val snap by gameController.snapshot.collectAsState()

    val state = SettingsUiState(
        settings = settings,
        engineName = engineName,
        engineReady = snap.coachReady && snap.oppReady,
    )

    val actions = remember(
        settingsController, engineController,
        onBack, onExportBackup, onImportBackup, onOpenLicenses, onShowToast,
    ) {
        object : SettingsActions {
            override fun onBack() = onBack()
            override fun onSetLevel(level: Int) = settingsController.setLevel(level)
            override fun onUpdateSettings(transform: (CoachSettings) -> CoachSettings) =
                settingsController.updateSettings(transform)
            override fun onSelectTheme(themeId: String, defaultAccentId: String) {
                settingsController.updateSettings { s ->
                    s.copy(themePreset = themeId, accentId = defaultAccentId)
                }
            }
            override fun onSelectAccent(accentId: String) {
                settingsController.updateSettings { s -> s.copy(accentId = accentId) }
            }
            override fun onSelectBoard(boardId: String) {
                settingsController.updateSettings { s -> s.copy(boardPaletteId = boardId) }
            }
            override fun onRestartEngine() {
                engineController.applyAndRestartEngines()
                onShowToast("Stockfish settings applied")
            }
            override fun onExportBackup() = onExportBackup()
            override fun onImportBackup() = onImportBackup()
            override fun onOpenLicenses() = onOpenLicenses()
        }
    }

    return state to actions
}
