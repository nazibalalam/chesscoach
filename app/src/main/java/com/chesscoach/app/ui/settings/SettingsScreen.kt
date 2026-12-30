package com.chesscoach.app.ui.settings

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.components.ArrowPreferences
import com.chesscoach.app.ui.components.MotionPreferences
import com.chesscoach.app.ui.components.PieceSet
import com.chesscoach.app.ui.components.SoundPreferences
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.ThemeRegistry

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val st = state.settings
    val currentAccent = AccentOption.fromId(st.accentId)
    val currentBoard = BoardPalette.fromId(st.boardPaletteId)
    val currentPieceSet = PieceSet.fromId(st.pieceSet)
    val arrowPrefs = ArrowPreferences(
        masterEnabled = st.showArrows,
        showSuggestions = st.showSuggestionArrows,
        showHints = st.showHintArrows,
        showThreats = st.showThreatArrows,
        showMistakes = st.showMistakeArrows,
        showBook = st.showBookArrows,
        showPreviews = st.showPreviewArrows,
        autoHint = st.autoHint,
        opacityScale = (st.arrowOpacity / 100f).coerceIn(0.5f, 1f),
    )
    val motionPrefs = MotionPreferences(
        moveAnimationsEnabled = st.moveAnimationsEnabled,
        ambientAnimationsEnabled = st.ambientAnimationsEnabled,
    )
    val soundPrefs = SoundPreferences(
        soundEnabled = st.soundEnabled,
        hapticsEnabled = st.hapticsEnabled,
    )
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dynamicPreviewScheme = remember(context, systemDark) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }
    val allThemeSpecs = remember(systemDark, dynamicPreviewScheme) {
        ThemeRegistry.allIds.map { id ->
            val base = ThemeRegistry.build(
                rawId = id,
                accent = AccentOption.EMERALD,
                systemDark = systemDark,
                dynamicScheme = dynamicPreviewScheme,
            )
            ThemeRegistry.build(
                rawId = id,
                accent = AccentOption.fromId(base.defaultAccentId),
                systemDark = systemDark,
                dynamicScheme = dynamicPreviewScheme,
            )
        }
    }

    var engineExpanded by remember { mutableStateOf(false) }
    var appearanceExpanded by remember { mutableStateOf(false) }
    var arrowsExpanded by remember { mutableStateOf(false) }
    var motionExpanded by remember { mutableStateOf(false) }
    var soundExpanded by remember { mutableStateOf(false) }
    var dataExpanded by remember { mutableStateOf(false) }
    var showImportConfirm by remember { mutableStateOf(false) }
    val strengthLabel = if (st.limitStrength) "${st.oppElo} Elo" else "Full SF"

    StudioScaffold(
        topBar = {
            StudioTopBar(
                title = "Settings",
                subtitle = "${levelLabel(st.level)} · $strengthLabel · ${currentPieceSet.label}",
                onBack = actions::onBack,
                backTestTag = "settings_back_button",
            )
        },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            ) {
                item(key = "coaching") {
                    CoachingSettingsCard(
                        settings = st,
                        onSetLevel = actions::onSetLevel,
                        onUpdateSettings = actions::onUpdateSettings,
                    )
                }
                item(key = "stockfish_engine") {
                    EngineSettingsCard(
                        settings = st,
                        engineReady = state.engineReady,
                        engineName = state.engineName,
                        strengthLabel = strengthLabel,
                        expanded = engineExpanded,
                        onToggle = { engineExpanded = !engineExpanded },
                        onUpdateSettings = actions::onUpdateSettings,
                        onRestartEngine = actions::onRestartEngine,
                    )
                }
                item(key = "appearance") {
                    AppearanceSettingsCard(
                        activeThemeId = state.activeThemeId,
                        currentAccent = currentAccent,
                        currentBoard = currentBoard,
                        currentPieceSet = currentPieceSet,
                        allThemeSpecs = allThemeSpecs,
                        expanded = appearanceExpanded,
                        onToggle = { appearanceExpanded = !appearanceExpanded },
                        onSelectTheme = actions::onSelectTheme,
                        onSelectAccent = actions::onSelectAccent,
                        onSelectBoard = actions::onSelectBoard,
                        onUpdateSettings = actions::onUpdateSettings,
                    )
                }
                item(key = "coaching_arrows") {
                    BoardArrowSettingsCard(
                        settings = st,
                        arrowPrefs = arrowPrefs,
                        expanded = arrowsExpanded,
                        onToggle = { arrowsExpanded = !arrowsExpanded },
                        onUpdateSettings = actions::onUpdateSettings,
                    )
                }
                item(key = "motion_animations") {
                    MotionSettingsCard(
                        settings = st,
                        motionPrefs = motionPrefs,
                        expanded = motionExpanded,
                        onToggle = { motionExpanded = !motionExpanded },
                        onUpdateSettings = actions::onUpdateSettings,
                    )
                }
                item(key = "sound_haptics") {
                    SoundSettingsCard(
                        settings = st,
                        soundPrefs = soundPrefs,
                        expanded = soundExpanded,
                        onToggle = { soundExpanded = !soundExpanded },
                        onUpdateSettings = actions::onUpdateSettings,
                    )
                }
                item(key = "data") {
                    DataBackupSettingsCard(
                        expanded = dataExpanded,
                        onToggle = { dataExpanded = !dataExpanded },
                        onExportBackup = actions::onExportBackup,
                        onRequestImport = { showImportConfirm = true },
                    )
                }
                item(key = "about") {
                    AboutSettingsCard(onOpenLicenses = actions::onOpenLicenses)
                }
                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                }
            }
        }
    }

    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            containerColor = c.surfaceRaised,
            shape = RoundedCornerShape(spec.shapes.lg),
            title = { Text("Import backup?", style = MaterialTheme.typography.titleMedium, color = c.textPrimary) },
            text = {
                Text(
                    "Importing a valid backup replaces your saved games, progress, drill decks, and settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                TextButton(onClick = { showImportConfirm = false; actions.onImportBackup() }) {
                    Text("Choose file", color = c.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            },
        )
    }
}
