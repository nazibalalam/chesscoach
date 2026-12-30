package com.chesscoach.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.components.BoardSoundPlayer
import com.chesscoach.app.ui.components.MotionPreferences
import com.chesscoach.app.ui.components.SoundPreferences
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.theme.StudioMetrics

@Composable
internal fun MotionSettingsCard(
    settings: CoachSettings,
    motionPrefs: MotionPreferences,
    expanded: Boolean,
    onToggle: () -> Unit,
    onUpdateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    CollapsibleSettingsCard(
        title = "Motion & Animations",
        summary = motionPrefs.summaryLabel(),
        icon = Icons.Outlined.Animation,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "settings_motion_header",
    ) {
        SettingsToggleRow(
            title = "Move & eval bar animations",
            subtitle = "Piece slides, castling glide, capture fade, and eval bar motion",
            checked = settings.moveAnimationsEnabled,
            onChange = { onUpdateSettings { s -> s.copy(moveAnimationsEnabled = it) } },
            testTag = "settings_toggle_move_animations",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Ambient effects & pulse",
            subtitle = "Check/hint breathing pulse, thinking shimmer, and smooth expanders",
            checked = settings.ambientAnimationsEnabled,
            onChange = { onUpdateSettings { s -> s.copy(ambientAnimationsEnabled = it) } },
            testTag = "settings_toggle_ambient_animations",
        )
    }
}

@Composable
internal fun SoundSettingsCard(
    settings: CoachSettings,
    soundPrefs: SoundPreferences,
    expanded: Boolean,
    onToggle: () -> Unit,
    onUpdateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    CollapsibleSettingsCard(
        title = "Sound & Haptics",
        summary = soundPrefs.summaryLabel(),
        icon = Icons.AutoMirrored.Outlined.VolumeUp,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "settings_sound_header",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SettingsToggleRow(
                    title = "Move & alert sounds",
                    subtitle = "Offline synthesized clicks for moves, captures, and checks",
                    checked = settings.soundEnabled,
                    onChange = { onUpdateSettings { s -> s.copy(soundEnabled = it) } },
                    testTag = "settings_toggle_sound",
                )
            }
            StudioButton(
                label = "Test",
                variant = StudioButtonVariant.Secondary,
                compact = true,
                modifier = Modifier.testTag("settings_test_sound"),
                onClick = { BoardSoundPlayer.play(BoardSoundPlayer.Kind.MOVE, true) },
            )
        }
        StudioDivider()
        SettingsToggleRow(
            title = "Haptic feedback",
            subtitle = "Subtle vibration on illegal moves and key alerts",
            checked = settings.hapticsEnabled,
            onChange = { onUpdateSettings { s -> s.copy(hapticsEnabled = it) } },
            testTag = "settings_toggle_haptics",
        )
    }
}

@Composable
internal fun DataBackupSettingsCard(
    expanded: Boolean,
    onToggle: () -> Unit,
    onExportBackup: () -> Unit,
    onRequestImport: () -> Unit,
) {
    CollapsibleSettingsCard(
        title = "Data & Backup",
        summary = "Export or restore local data",
        icon = Icons.Outlined.Storage,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "settings_data_header",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            StudioButton(
                label = "Export backup",
                variant = StudioButtonVariant.Primary,
                modifier = Modifier.weight(1f).testTag("settings_export_backup"),
                onClick = onExportBackup,
            )
            StudioButton(
                label = "Import backup",
                modifier = Modifier.weight(1f).testTag("settings_import_backup"),
                onClick = onRequestImport,
            )
        }
    }
}

@Composable
internal fun AboutSettingsCard(onOpenLicenses: () -> Unit) {
    SettingsGroupCard(
        title = "About",
        subtitle = "Chess Coach 2.0 · Offline coaching core",
        icon = Icons.Outlined.Info,
    ) {
        StudioListRow(
            title = "Open-source licenses",
            subtitle = "Engine & chess piece attribution",
            onClick = onOpenLicenses,
            modifier = Modifier.testTag("settings_licenses_row"),
        )
    }
}
