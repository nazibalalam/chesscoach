package com.chesscoach.app.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.School
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.StudioMetrics

@Composable
internal fun CoachingSettingsCard(
    settings: CoachSettings,
    onSetLevel: (Int) -> Unit,
    onUpdateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    SettingsGroupCard(
        title = "Coaching",
        subtitle = "Tailor feedback depth and live review",
        icon = Icons.Outlined.School,
    ) {
        StudioSegmentedControl(
            items = listOf(0 to "Beginner", 1 to "Intermediate", 2 to "Advanced"),
            selected = settings.level,
            onSelect = onSetLevel,
        )
        Spacer(Modifier.height(StudioMetrics.Space2xs))
        SettingsToggleRow(
            title = "Live coaching after each move",
            subtitle = "Evaluate each move automatically as you play",
            checked = settings.liveCoaching,
            onChange = { onUpdateSettings { s -> s.copy(liveCoaching = it) } },
            testTag = "settings_toggle_live_coaching",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Explain chess terms",
            subtitle = "Include clickable glossary tips in coach cards",
            checked = settings.explainTerms,
            onChange = { onUpdateSettings { s -> s.copy(explainTerms = it) } },
            testTag = "settings_toggle_explain_terms",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Confirm move (Play mode)",
            subtitle = "Ask for confirmation before submitting moves",
            checked = settings.confirmMove,
            onChange = { onUpdateSettings { s -> s.copy(confirmMove = it) } },
            testTag = "settings_toggle_confirm_move",
        )
    }
}
