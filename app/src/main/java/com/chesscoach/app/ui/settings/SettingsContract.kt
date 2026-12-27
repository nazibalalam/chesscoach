package com.chesscoach.app.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.data.CoachSettings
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
    vm: ChessCoachViewModel,
    onBack: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
): Pair<SettingsUiState, SettingsActions> {
    val settings by vm.settings.collectAsState()
    val engineName by vm.engineName.collectAsState()
    val snap by vm.snapshot.collectAsState()

    val state = SettingsUiState(
        settings = settings,
        engineName = engineName,
        engineReady = snap.coachReady && snap.oppReady,
    )

    val actions = remember(vm, onBack, onExportBackup, onImportBackup) {
        object : SettingsActions {
            override fun onBack() = onBack()
            override fun onSetLevel(level: Int) = vm.setLevel(level)
            override fun onUpdateSettings(transform: (CoachSettings) -> CoachSettings) =
                vm.updateSettings(transform)
            override fun onSelectTheme(themeId: String, defaultAccentId: String) {
                vm.updateSettings { s ->
                    s.copy(themePreset = themeId, accentId = defaultAccentId)
                }
            }
            override fun onSelectAccent(accentId: String) {
                vm.updateSettings { s -> s.copy(accentId = accentId) }
            }
            override fun onSelectBoard(boardId: String) {
                vm.updateSettings { s -> s.copy(boardPaletteId = boardId) }
            }
            override fun onRestartEngine() {
                vm.applyAndRestartEngines()
                vm.showToast("Stockfish settings applied")
            }
            override fun onExportBackup() = onExportBackup()
            override fun onImportBackup() = onImportBackup()
            override fun onOpenLicenses() = vm.openLicensesDialog(true)
        }
    }

    return state to actions
}
