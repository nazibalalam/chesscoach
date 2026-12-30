package com.chesscoach.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.components.ArrowPreferences
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import kotlin.math.roundToInt

@Composable
internal fun BoardArrowSettingsCard(
    settings: CoachSettings,
    arrowPrefs: ArrowPreferences,
    expanded: Boolean,
    onToggle: () -> Unit,
    onUpdateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    var arrowOpacityDraft by remember(settings.arrowOpacity) { mutableFloatStateOf(settings.arrowOpacity.toFloat()) }
    val roundedOpacity = arrowOpacityDraft.roundToInt().coerceIn(50, 100)

    CollapsibleSettingsCard(
        title = "Coaching Arrows & Hints",
        summary = arrowPrefs.summaryLabel(),
        icon = Icons.AutoMirrored.Outlined.AltRoute,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "settings_arrows_header",
    ) {
        SettingsSubHeader("ARROW LAYERS")
        SettingsToggleRow(
            title = "Show coaching arrows",
            subtitle = "Master switch for all tactical and coaching overlays",
            checked = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showArrows = it) } },
            testTag = "settings_toggle_show_arrows",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Suggestion & best move arrows",
            subtitle = "Solid arrows highlighting recommended moves and top lines",
            checked = settings.showSuggestionArrows,
            enabled = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showSuggestionArrows = it) } },
            testTag = "settings_toggle_suggestion_arrows",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Hint arrows",
            subtitle = "Show arrow overlays for requested and automatic hints",
            checked = settings.showHintArrows,
            enabled = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showHintArrows = it) } },
            testTag = "settings_toggle_hint_arrows",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Tactical threat arrows (dashed)",
            subtitle = "Dashed warning arrows underneath solid suggestions",
            checked = settings.showThreatArrows,
            enabled = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showThreatArrows = it) } },
            testTag = "settings_toggle_threat_arrows",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Played mistake arrows",
            subtitle = "Mark blunders and inaccuracies directly on the board",
            checked = settings.showMistakeArrows,
            enabled = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showMistakeArrows = it) } },
            testTag = "settings_toggle_mistake_arrows",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Opening & book arrows",
            subtitle = "Highlight known opening theory moves when available",
            checked = settings.showBookArrows,
            enabled = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showBookArrows = it) } },
            testTag = "settings_toggle_book_arrows",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Preview line arrows",
            subtitle = "Show guide arrows while stepping through variations",
            checked = settings.showPreviewArrows,
            enabled = settings.showArrows,
            onChange = { onUpdateSettings { s -> s.copy(showPreviewArrows = it) } },
            testTag = "settings_toggle_preview_arrows",
        )

        Spacer(Modifier.height(StudioMetrics.SpaceSm))
        StudioDivider()
        Spacer(Modifier.height(StudioMetrics.SpaceSm))

        SettingsSubHeader("AUTO-HINT")
        SettingsToggleRow(
            title = "Auto-hint on your turn",
            subtitle = "Automatically request a Stockfish hint when it's your move",
            checked = settings.autoHint,
            onChange = { onUpdateSettings { s -> s.copy(autoHint = it) } },
            testTag = "settings_toggle_auto_hint",
        )
        StudioDivider()
        SettingsToggleRow(
            title = "Auto-hint shows full arrow",
            subtitle = "Reveal the move arrow directly instead of only highlighting the piece",
            checked = settings.autoHintShowArrow,
            enabled = settings.autoHint,
            onChange = { onUpdateSettings { s -> s.copy(autoHintShowArrow = it) } },
            testTag = "settings_toggle_auto_hint_arrow",
        )

        Spacer(Modifier.height(StudioMetrics.SpaceSm))
        StudioDivider()
        Spacer(Modifier.height(StudioMetrics.SpaceSm))

        SettingsSubHeader("ARROW STYLE")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Arrow opacity",
                style = MaterialTheme.typography.bodyMedium,
                color = if (settings.showArrows) c.textPrimary else c.textMuted,
            )
            StudioBadge(text = "$roundedOpacity%", highlighted = settings.showArrows)
        }
        Slider(
            value = arrowOpacityDraft.coerceIn(50f, 100f),
            enabled = settings.showArrows,
            onValueChange = { arrowOpacityDraft = it },
            onValueChangeFinished = {
                val next = arrowOpacityDraft.roundToInt().coerceIn(50, 100)
                arrowOpacityDraft = next.toFloat()
                onUpdateSettings { s -> s.copy(arrowOpacity = next) }
            },
            valueRange = 50f..100f,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surfaceHigh,
                disabledThumbColor = c.textMuted,
                disabledActiveTrackColor = c.textMuted.copy(alpha = 0.4f),
            ),
            modifier = Modifier.testTag("settings_arrow_opacity_slider"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("50%", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            Text("75%", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            Text("100%", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        }
        Text(
            "Threat arrows use a dashed warning style drawn below solid suggestion arrows so lines stay clear.",
            style = MaterialTheme.typography.labelSmall,
            color = c.textMuted,
            modifier = Modifier.padding(top = StudioMetrics.Space2xs),
        )
    }
}
