package com.chesscoach.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.play.formatDelayLabel
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun EngineSettingsCard(
    settings: CoachSettings,
    engineReady: Boolean,
    engineName: String,
    strengthLabel: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onUpdateSettings: ((CoachSettings) -> CoachSettings) -> Unit,
    onRestartEngine: () -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    val context = LocalContext.current
    val deviceProfile = remember(context) { DeviceEngineProfile.detect(context) }
    var eloDraft by remember(settings.oppElo) { mutableFloatStateOf(settings.oppElo.toFloat()) }
    var oppMsDraft by remember(settings.oppMs) { mutableFloatStateOf(settings.oppMs.toFloat()) }
    var depthDraft by remember(settings.depth) { mutableFloatStateOf(settings.depth.toFloat()) }

    val roundedElo = ((eloDraft / 50f).roundToInt() * 50).coerceIn(800, 3190)
    val roundedOppMs = ((oppMsDraft / 100f).roundToInt() * 100).coerceIn(100, 15000)
    val roundedDepth = depthDraft.roundToInt().coerceIn(8, 22)
    val searchSummary = if (settings.searchTimeMs > 0) {
        if (settings.searchTimeMs >= 1000 && settings.searchTimeMs % 1000 == 0) "${settings.searchTimeMs / 1000}s"
        else "${settings.searchTimeMs}ms"
    } else {
        "d${settings.depth}"
    }

    CollapsibleSettingsCard(
        title = "Stockfish Engine",
        summary = "lite-single · $strengthLabel · ${settings.multiPv} PV · $searchSummary",
        icon = Icons.Outlined.Memory,
        expanded = expanded,
        onToggle = onToggle,
        testTag = "settings_stockfish_header",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (engineReady) c.accent else c.warning),
                )
                Text(
                    text = engineName.ifBlank { "Stockfish lite-single" } +
                        if (engineReady) " · Ready" else " · Waiting for engine",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StudioBadge(text = if (engineReady) "Active" else "Offline", highlighted = engineReady)
        }

        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            modifier = Modifier.testTag("settings_recommended_legend"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = c.warning,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "Best for this device (${deviceProfile.summaryLabel})",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(StudioMetrics.SpaceSm))

        SettingsSubHeader("OPPONENT STRENGTH")
        SettingsToggleRow(
            title = "Limit opponent strength (Elo)",
            subtitle = "Turn off to play against full-strength Stockfish",
            checked = settings.limitStrength,
            onChange = { onUpdateSettings { s -> s.copy(limitStrength = it) } },
            testTag = "settings_toggle_limit_strength",
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Target Elo",
                style = MaterialTheme.typography.bodyMedium,
                color = if (settings.limitStrength) c.textPrimary else c.textMuted,
            )
            StudioBadge(
                text = if (settings.limitStrength) "$roundedElo Elo" else "Max (Full)",
                highlighted = settings.limitStrength,
            )
        }
        Slider(
            value = eloDraft,
            enabled = settings.limitStrength,
            onValueChange = { eloDraft = it },
            onValueChangeFinished = {
                val next = ((eloDraft / 50f).roundToInt() * 50).coerceIn(800, 3190)
                onUpdateSettings { s -> s.copy(oppElo = next) }
            },
            valueRange = 800f..3190f,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surfaceHigh,
                disabledThumbColor = c.textMuted,
                disabledActiveTrackColor = c.textMuted.copy(alpha = 0.4f),
            ),
            modifier = Modifier.testTag("settings_elo_slider"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("800", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            Text("2000", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            Text("3190", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        }
        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Opponent move time (up to 15s)", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            StudioBadge(text = formatDelayLabel(roundedOppMs), highlighted = true)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("settings_opp_time"),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
        ) {
            CoachSettings.allowedCvcDelays.forEach { preset ->
                val selected = roundedOppMs == preset
                val isRecommended = preset == deviceProfile.recommendedOppMs
                FilterChip(
                    selected = selected,
                    onClick = {
                        oppMsDraft = preset.toFloat()
                        onUpdateSettings { s -> s.copy(oppMs = preset, cvcDelayMs = preset) }
                    },
                    label = { Text(formatDelayLabel(preset), style = MaterialTheme.typography.labelMedium) },
                    trailingIcon = if (isRecommended) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Recommended for this device",
                                tint = c.warning,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    } else {
                        null
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = c.inset,
                        labelColor = c.textSecondary,
                        selectedContainerColor = c.accentSoft,
                        selectedLabelColor = c.accent,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = c.border,
                        selectedBorderColor = c.accent,
                    ),
                )
            }
        }
        Slider(
            value = oppMsDraft.coerceIn(100f, 15000f),
            onValueChange = { oppMsDraft = it },
            onValueChangeFinished = {
                val next = ((oppMsDraft / 100f).roundToInt() * 100).coerceIn(100, 15000)
                oppMsDraft = next.toFloat()
                onUpdateSettings { s -> s.copy(oppMs = next, cvcDelayMs = next) }
            },
            valueRange = 100f..15000f,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surfaceHigh,
            ),
            modifier = Modifier.testTag("settings_opp_time_slider"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0.1s", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            Text("7.5s", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            Text("15s", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
        }

        Spacer(Modifier.height(StudioMetrics.SpaceSm))
        StudioDivider()
        Spacer(Modifier.height(StudioMetrics.SpaceSm))

        SettingsSubHeader("ANALYSIS & MULTIPV")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Candidate lines (MultiPV)", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            StudioBadge(text = "${settings.multiPv} ${if (settings.multiPv == 1) "line" else "lines"}", highlighted = true)
        }
        StudioSegmentedControl(
            items = listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5"),
            selected = settings.multiPv,
            recommended = deviceProfile.recommendedMultiPv,
            onSelect = { n -> onUpdateSettings { s -> s.copy(multiPv = n) } },
            modifier = Modifier.testTag("settings_multipv"),
        )

        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Search time limit", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            StudioBadge(
                text = if (settings.searchTimeMs == 0) "Use depth" else "${settings.searchTimeMs}ms",
                highlighted = settings.searchTimeMs > 0,
            )
        }
        StudioSegmentedControl(
            items = listOf(0 to "Depth", 250 to "0.25s", 500 to "0.5s", 1000 to "1s", 2000 to "2s", 5000 to "5s"),
            selected = listOf(0, 250, 500, 1000, 2000, 5000).minByOrNull { abs(it - settings.searchTimeMs) } ?: 0,
            recommended = deviceProfile.recommendedSearchTimeMs,
            onSelect = { ms -> onUpdateSettings { s -> s.copy(searchTimeMs = ms) } },
            modifier = Modifier.testTag("settings_search_time"),
        )

        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Analysis depth",
                style = MaterialTheme.typography.bodyMedium,
                color = if (settings.searchTimeMs == 0) c.textPrimary else c.textMuted,
            )
            StudioBadge(text = "Depth $roundedDepth", highlighted = settings.searchTimeMs == 0)
        }
        StudioSegmentedControl(
            items = listOf(10 to "Quick 10", 12 to "Std 12", 16 to "Deep 16", 20 to "Max 20"),
            selected = settings.depth,
            recommended = deviceProfile.recommendedDepth,
            onSelect = { d ->
                depthDraft = d.toFloat()
                onUpdateSettings { s -> s.copy(depth = d) }
            },
            modifier = Modifier.testTag("settings_depth_presets"),
        )
        Slider(
            value = depthDraft,
            onValueChange = { depthDraft = it },
            onValueChangeFinished = {
                val next = depthDraft.roundToInt().coerceIn(8, 22)
                depthDraft = next.toFloat()
                onUpdateSettings { s -> s.copy(depth = next) }
            },
            valueRange = 8f..22f,
            steps = 13,
            colors = SliderDefaults.colors(
                thumbColor = c.accent,
                activeTrackColor = c.accent,
                inactiveTrackColor = c.surfaceHigh,
            ),
            modifier = Modifier.testTag("settings_depth_slider"),
        )
        if (settings.searchTimeMs > 0) {
            Text(
                "Search time limit overrides fixed depth during reviews and analysis.",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
            )
        }

        Spacer(Modifier.height(StudioMetrics.SpaceSm))
        StudioDivider()
        Spacer(Modifier.height(StudioMetrics.SpaceSm))

        SettingsSubHeader("PERFORMANCE (LITE-SINGLE)")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("CPU threads", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            StudioBadge(text = "${settings.threads}")
        }
        StudioSegmentedControl(
            items = listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4"),
            selected = settings.threads,
            recommended = deviceProfile.recommendedThreads,
            onSelect = { t -> onUpdateSettings { s -> s.copy(threads = t) } },
            modifier = Modifier.testTag("settings_threads"),
        )

        Spacer(Modifier.height(StudioMetrics.SpaceXs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Hash memory", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
            StudioBadge(text = "${settings.hashMb} MB")
        }
        StudioSegmentedControl(
            items = listOf(16 to "16", 32 to "32", 64 to "64", 128 to "128", 256 to "256"),
            selected = settings.hashMb,
            recommended = deviceProfile.recommendedHashMb,
            onSelect = { mb -> onUpdateSettings { s -> s.copy(hashMb = mb) } },
            modifier = Modifier.testTag("settings_hash_mb"),
        )

        Spacer(Modifier.height(StudioMetrics.SpaceSm))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Threads & Hash apply after restarting Stockfish.",
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                modifier = Modifier.weight(1f).padding(end = StudioMetrics.SpaceSm),
            )
            StudioButton(
                label = "Apply & Restart",
                variant = StudioButtonVariant.Primary,
                compact = true,
                modifier = Modifier.testTag("settings_restart_engine"),
                onClick = onRestartEngine,
            )
        }
    }
}
