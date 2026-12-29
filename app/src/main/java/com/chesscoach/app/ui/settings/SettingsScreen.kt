package com.chesscoach.app.ui.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.AltRoute
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.play.formatDelayLabel
import com.chesscoach.app.ui.components.ArrowPreferences
import com.chesscoach.app.ui.components.BoardSoundPlayer
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.MiniBoardPreview
import com.chesscoach.app.ui.components.MiniPieceSetPreview
import com.chesscoach.app.ui.components.MotionPreferences
import com.chesscoach.app.ui.components.PieceSet
import com.chesscoach.app.ui.components.SoundPreferences
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BackdropSpec
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.SurfaceStyle
import com.chesscoach.app.ui.theme.ThemeRegistry
import com.chesscoach.app.ui.theme.ThemeSpec
import com.chesscoach.app.ui.theme.studioSurface

private fun levelLabel(level: Int): String = when (level) {
    0 -> "Beginner"
    1 -> "Intermediate"
    else -> "Advanced"
}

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
        opacityScale = (st.arrowOpacity / 88f).coerceIn(0.45f, 1.15f),
    )
    val motionPrefs = MotionPreferences(
        moveAnimationsEnabled = st.moveAnimationsEnabled,
        ambientAnimationsEnabled = st.ambientAnimationsEnabled,
    )
    val soundPrefs = SoundPreferences(
        soundEnabled = st.soundEnabled,
        hapticsEnabled = st.hapticsEnabled,
    )
    val activeThemeId = state.activeThemeId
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

    var eloDraft by remember(st.oppElo) { mutableFloatStateOf(st.oppElo.toFloat()) }
    var oppMsDraft by remember(st.oppMs) { mutableFloatStateOf(st.oppMs.toFloat()) }
    var depthDraft by remember(st.depth) { mutableFloatStateOf(st.depth.toFloat()) }
    var arrowOpacityDraft by remember(st.arrowOpacity) { mutableFloatStateOf(st.arrowOpacity.toFloat()) }
    var engineExpanded by remember { mutableStateOf(false) }
    var arrowsExpanded by remember { mutableStateOf(false) }
    var motionExpanded by remember { mutableStateOf(false) }
    var soundExpanded by remember { mutableStateOf(false) }
    var appearanceExpanded by remember { mutableStateOf(false) }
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
                // 1. Coaching basics (compact & always visible)
                item(key = "coaching") {
                    SettingsGroupCard(
                        title = "Coaching",
                        subtitle = "Tailor feedback depth and live review",
                        icon = Icons.Outlined.School,
                    ) {
                        StudioSegmentedControl(
                            items = listOf(0 to "Beginner", 1 to "Intermediate", 2 to "Advanced"),
                            selected = st.level,
                            onSelect = actions::onSetLevel,
                        )
                        Spacer(Modifier.height(StudioMetrics.Space2xs))
                        SettingsToggleRow(
                            title = "Live coaching after each move",
                            subtitle = "Evaluate each move automatically as you play",
                            checked = st.liveCoaching,
                            onChange = { actions.onUpdateSettings { s -> s.copy(liveCoaching = it) } },
                            testTag = "settings_toggle_live_coaching",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Explain chess terms",
                            subtitle = "Include clickable glossary tips in coach cards",
                            checked = st.explainTerms,
                            onChange = { actions.onUpdateSettings { s -> s.copy(explainTerms = it) } },
                            testTag = "settings_toggle_explain_terms",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Confirm move (Play mode)",
                            subtitle = "Ask for confirmation before submitting moves",
                            checked = st.confirmMove,
                            onChange = { actions.onUpdateSettings { s -> s.copy(confirmMove = it) } },
                            testTag = "settings_toggle_confirm_move",
                        )
                    }
                }

                // 2. Stockfish Engine (collapsed by default)
                item(key = "stockfish_engine") {
                    val roundedElo = ((eloDraft / 50f).roundToInt() * 50).coerceIn(800, 3190)
                    val roundedOppMs = ((oppMsDraft / 100f).roundToInt() * 100).coerceIn(100, 15000)
                    val roundedDepth = depthDraft.roundToInt().coerceIn(8, 22)
                    val searchSummary = if (st.searchTimeMs > 0) {
                        if (st.searchTimeMs >= 1000 && st.searchTimeMs % 1000 == 0) "${st.searchTimeMs / 1000}s"
                        else "${st.searchTimeMs}ms"
                    } else {
                        "d${st.depth}"
                    }

                    CollapsibleSettingsCard(
                        title = "Stockfish Engine",
                        summary = "lite-single · $strengthLabel · ${st.multiPv} PV · $searchSummary",
                        icon = Icons.Outlined.Memory,
                        expanded = engineExpanded,
                        onToggle = { engineExpanded = !engineExpanded },
                        testTag = "settings_stockfish_header",
                    ) {
                        // Status strip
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
                                        .background(if (state.engineReady) c.accent else c.warning),
                                )
                                Text(
                                    text = state.engineName.ifBlank { "Stockfish lite-single" } +
                                        if (state.engineReady) " · Ready" else " · Waiting for engine",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StudioBadge(
                                text = if (state.engineReady) "Active" else "Offline",
                                highlighted = state.engineReady,
                            )
                        }

                        Spacer(Modifier.height(StudioMetrics.SpaceSm))

                        // Sub-group A: Opponent Strength
                        SettingsSubHeader("OPPONENT STRENGTH")
                        SettingsToggleRow(
                            title = "Limit opponent strength (Elo)",
                            subtitle = "Turn off to play against full-strength Stockfish",
                            checked = st.limitStrength,
                            onChange = { actions.onUpdateSettings { s -> s.copy(limitStrength = it) } },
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
                                color = if (st.limitStrength) c.textPrimary else c.textMuted,
                            )
                            StudioBadge(
                                text = if (st.limitStrength) "$roundedElo Elo" else "Max (Full)",
                                highlighted = st.limitStrength,
                            )
                        }
                        Slider(
                            value = eloDraft,
                            enabled = st.limitStrength,
                            onValueChange = { eloDraft = it },
                            onValueChangeFinished = {
                                val next = ((eloDraft / 50f).roundToInt() * 50).coerceIn(800, 3190)
                                actions.onUpdateSettings { s -> s.copy(oppElo = next) }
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
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        oppMsDraft = preset.toFloat()
                                        actions.onUpdateSettings { s -> s.copy(oppMs = preset, cvcDelayMs = preset) }
                                    },
                                    label = { Text(formatDelayLabel(preset), style = MaterialTheme.typography.labelMedium) },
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
                                actions.onUpdateSettings { s -> s.copy(oppMs = next, cvcDelayMs = next) }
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

                        // Sub-group B: Analysis & MultiPV
                        SettingsSubHeader("ANALYSIS & MULTIPV")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Candidate lines (MultiPV)", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            StudioBadge(text = "${st.multiPv} ${if (st.multiPv == 1) "line" else "lines"}", highlighted = true)
                        }
                        StudioSegmentedControl(
                            items = listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "5"),
                            selected = st.multiPv,
                            onSelect = { n -> actions.onUpdateSettings { s -> s.copy(multiPv = n) } },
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
                                text = if (st.searchTimeMs == 0) "Use depth" else "${st.searchTimeMs}ms",
                                highlighted = st.searchTimeMs > 0,
                            )
                        }
                        StudioSegmentedControl(
                            items = listOf(0 to "Depth", 250 to "0.25s", 500 to "0.5s", 1000 to "1s", 2000 to "2s", 5000 to "5s"),
                            selected = listOf(0, 250, 500, 1000, 2000, 5000).minByOrNull { kotlin.math.abs(it - st.searchTimeMs) } ?: 0,
                            onSelect = { ms -> actions.onUpdateSettings { s -> s.copy(searchTimeMs = ms) } },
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
                                color = if (st.searchTimeMs == 0) c.textPrimary else c.textMuted,
                            )
                            StudioBadge(
                                text = "Depth $roundedDepth",
                                highlighted = st.searchTimeMs == 0,
                            )
                        }
                        StudioSegmentedControl(
                            items = listOf(10 to "Quick 10", 12 to "Std 12", 16 to "Deep 16", 20 to "Max 20"),
                            selected = st.depth,
                            onSelect = { d ->
                                depthDraft = d.toFloat()
                                actions.onUpdateSettings { s -> s.copy(depth = d) }
                            },
                            modifier = Modifier.testTag("settings_depth_presets"),
                        )
                        Slider(
                            value = depthDraft,
                            onValueChange = { depthDraft = it },
                            onValueChangeFinished = {
                                val next = depthDraft.roundToInt().coerceIn(8, 22)
                                depthDraft = next.toFloat()
                                actions.onUpdateSettings { s -> s.copy(depth = next) }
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
                        if (st.searchTimeMs > 0) {
                            Text(
                                "Search time limit overrides fixed depth during reviews and analysis.",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted,
                            )
                        }

                        Spacer(Modifier.height(StudioMetrics.SpaceSm))
                        StudioDivider()
                        Spacer(Modifier.height(StudioMetrics.SpaceSm))

                        // Sub-group C: Performance
                        SettingsSubHeader("PERFORMANCE (LITE-SINGLE)")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("CPU threads", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            StudioBadge(text = "${st.threads}")
                        }
                        StudioSegmentedControl(
                            items = listOf(1 to "1", 2 to "2", 3 to "3", 4 to "4"),
                            selected = st.threads,
                            onSelect = { t -> actions.onUpdateSettings { s -> s.copy(threads = t) } },
                            modifier = Modifier.testTag("settings_threads"),
                        )

                        Spacer(Modifier.height(StudioMetrics.SpaceXs))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Hash memory", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            StudioBadge(text = "${st.hashMb} MB")
                        }
                        StudioSegmentedControl(
                            items = listOf(16 to "16", 32 to "32", 64 to "64", 128 to "128", 256 to "256"),
                            selected = st.hashMb,
                            onSelect = { mb -> actions.onUpdateSettings { s -> s.copy(hashMb = mb) } },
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
                                onClick = actions::onRestartEngine,
                            )
                        }
                    }
                }

                // 3. Appearance & Pieces (collapsed by default, placed right after Stockfish Engine)
                item(key = "appearance") {
                    CollapsibleSettingsCard(
                        title = "Appearance & Pieces",
                        summary = "${spec.label} · ${currentPieceSet.label} · ${currentBoard.label}",
                        icon = Icons.Outlined.Palette,
                        expanded = appearanceExpanded,
                        onToggle = { appearanceExpanded = !appearanceExpanded },
                        testTag = "settings_appearance_header",
                    ) {
                        Text("Piece set", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            PieceSet.allowed.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    pair.forEach { ps ->
                                        val selected = ps == currentPieceSet
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 68.dp)
                                                .studioSurface(
                                                    role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                                    shape = RoundedCornerShape(spec.shapes.md),
                                                    borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                                    overrideBorderColor = if (selected) c.accent else c.border,
                                                )
                                                .clickable {
                                                    actions.onUpdateSettings { s -> s.copy(pieceSet = ps.id) }
                                                }
                                                .padding(StudioMetrics.SpaceSm)
                                                .testTag("piece_set_tile_${ps.id}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                        ) {
                                            MiniPieceSetPreview(
                                                pieceSet = ps,
                                                palette = currentBoard,
                                                modifier = Modifier.size(48.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    ps.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) c.accent else c.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    ps.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = c.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        Spacer(Modifier.height(StudioMetrics.SpaceXs))
                        StudioDivider()
                        Spacer(Modifier.height(StudioMetrics.SpaceXs))

                        Text("Theme skin", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            allThemeSpecs.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    pair.forEach { previewSpec ->
                                        ThemePreviewTile(
                                            preview = previewSpec,
                                            selected = previewSpec.id == activeThemeId,
                                            onClick = { actions.onSelectTheme(previewSpec.id, previewSpec.defaultAccentId) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("theme_tile_${previewSpec.id}"),
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (spec.supportsCustomAccent) {
                            Spacer(Modifier.height(StudioMetrics.SpaceXs))
                            Text("Accent color", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                                AccentOption.allowed.chunked(4).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                    ) {
                                        rowItems.forEach { acc ->
                                            val selected = acc == currentAccent
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                                    .studioSurface(
                                                        role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                                        shape = RoundedCornerShape(spec.shapes.md),
                                                        borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                                        overrideBorderColor = if (selected) acc.color else c.border,
                                                    )
                                                    .clickable { actions.onSelectAccent(acc.id) }
                                                    .padding(vertical = StudioMetrics.SpaceSm, horizontal = StudioMetrics.SpaceXs)
                                                    .testTag("accent_tile_${acc.id}"),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(acc.color)
                                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    acc.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    ),
                                                    color = if (selected) c.textPrimary else c.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(StudioMetrics.SpaceXs))
                        Text("Board skin", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            BoardPalette.allowed.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    rowItems.forEach { board ->
                                        val selected = board == currentBoard
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 72.dp)
                                                .studioSurface(
                                                    role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                                    shape = RoundedCornerShape(spec.shapes.md),
                                                    borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                                    overrideBorderColor = if (selected) c.accent else c.border,
                                                )
                                                .clickable { actions.onSelectBoard(board.id) }
                                                .padding(StudioMetrics.SpaceSm)
                                                .testTag("board_tile_${board.id}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            MiniBoardPreview(palette = board, modifier = Modifier.size(38.dp))
                                            Spacer(Modifier.height(StudioMetrics.SpaceXs))
                                            Text(
                                                board.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (selected) c.accent else c.textSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // 4. Coaching Arrows & Hints (collapsed by default)
                item(key = "coaching_arrows") {
                    val roundedOpacity = arrowOpacityDraft.roundToInt().coerceIn(50, 100)
                    CollapsibleSettingsCard(
                        title = "Coaching Arrows & Hints",
                        summary = arrowPrefs.summaryLabel(),
                        icon = Icons.AutoMirrored.Outlined.AltRoute,
                        expanded = arrowsExpanded,
                        onToggle = { arrowsExpanded = !arrowsExpanded },
                        testTag = "settings_arrows_header",
                    ) {
                        SettingsSubHeader("ARROW LAYERS")
                        SettingsToggleRow(
                            title = "Show coaching arrows",
                            subtitle = "Master switch for all tactical and coaching overlays",
                            checked = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showArrows = it) } },
                            testTag = "settings_toggle_show_arrows",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Suggestion & best move arrows",
                            subtitle = "Solid arrows highlighting recommended moves and top lines",
                            checked = st.showSuggestionArrows,
                            enabled = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showSuggestionArrows = it) } },
                            testTag = "settings_toggle_suggestion_arrows",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Hint arrows",
                            subtitle = "Show arrow overlays for requested and automatic hints",
                            checked = st.showHintArrows,
                            enabled = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showHintArrows = it) } },
                            testTag = "settings_toggle_hint_arrows",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Tactical threat arrows (dashed)",
                            subtitle = "Dashed warning arrows underneath solid suggestions",
                            checked = st.showThreatArrows,
                            enabled = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showThreatArrows = it) } },
                            testTag = "settings_toggle_threat_arrows",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Played mistake arrows",
                            subtitle = "Mark blunders and inaccuracies directly on the board",
                            checked = st.showMistakeArrows,
                            enabled = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showMistakeArrows = it) } },
                            testTag = "settings_toggle_mistake_arrows",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Opening & book arrows",
                            subtitle = "Highlight known opening theory moves when available",
                            checked = st.showBookArrows,
                            enabled = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showBookArrows = it) } },
                            testTag = "settings_toggle_book_arrows",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Preview line arrows",
                            subtitle = "Show guide arrows while stepping through variations",
                            checked = st.showPreviewArrows,
                            enabled = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showPreviewArrows = it) } },
                            testTag = "settings_toggle_preview_arrows",
                        )

                        Spacer(Modifier.height(StudioMetrics.SpaceSm))
                        StudioDivider()
                        Spacer(Modifier.height(StudioMetrics.SpaceSm))

                        SettingsSubHeader("AUTO-HINT")
                        SettingsToggleRow(
                            title = "Auto-hint on your turn",
                            subtitle = "Automatically request a Stockfish hint when it's your move",
                            checked = st.autoHint,
                            onChange = { actions.onUpdateSettings { s -> s.copy(autoHint = it) } },
                            testTag = "settings_toggle_auto_hint",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Auto-hint shows full arrow",
                            subtitle = "Reveal the move arrow directly instead of only highlighting the piece",
                            checked = st.autoHintShowArrow,
                            enabled = st.autoHint,
                            onChange = { actions.onUpdateSettings { s -> s.copy(autoHintShowArrow = it) } },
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
                                color = if (st.showArrows) c.textPrimary else c.textMuted,
                            )
                            StudioBadge(text = "$roundedOpacity%", highlighted = st.showArrows)
                        }
                        Slider(
                            value = arrowOpacityDraft.coerceIn(50f, 100f),
                            enabled = st.showArrows,
                            onValueChange = { arrowOpacityDraft = it },
                            onValueChangeFinished = {
                                val next = arrowOpacityDraft.roundToInt().coerceIn(50, 100)
                                arrowOpacityDraft = next.toFloat()
                                actions.onUpdateSettings { s -> s.copy(arrowOpacity = next) }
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

                // 5. Motion & Animations (collapsed by default)
                item(key = "motion_animations") {
                    CollapsibleSettingsCard(
                        title = "Motion & Animations",
                        summary = motionPrefs.summaryLabel(),
                        icon = Icons.Outlined.Animation,
                        expanded = motionExpanded,
                        onToggle = { motionExpanded = !motionExpanded },
                        testTag = "settings_motion_header",
                    ) {
                        SettingsToggleRow(
                            title = "Move & eval bar animations",
                            subtitle = "Piece slides, castling glide, capture fade, and eval bar motion",
                            checked = st.moveAnimationsEnabled,
                            onChange = { actions.onUpdateSettings { s -> s.copy(moveAnimationsEnabled = it) } },
                            testTag = "settings_toggle_move_animations",
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Ambient effects & pulse",
                            subtitle = "Check/hint breathing pulse, thinking shimmer, and smooth expanders",
                            checked = st.ambientAnimationsEnabled,
                            onChange = { actions.onUpdateSettings { s -> s.copy(ambientAnimationsEnabled = it) } },
                            testTag = "settings_toggle_ambient_animations",
                        )
                    }
                }

                // 6. Sound & Haptics (collapsed by default)
                item(key = "sound_haptics") {
                    CollapsibleSettingsCard(
                        title = "Sound & Haptics",
                        summary = soundPrefs.summaryLabel(),
                        icon = Icons.AutoMirrored.Outlined.VolumeUp,
                        expanded = soundExpanded,
                        onToggle = { soundExpanded = !soundExpanded },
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
                                    checked = st.soundEnabled,
                                    onChange = { actions.onUpdateSettings { s -> s.copy(soundEnabled = it) } },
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
                            checked = st.hapticsEnabled,
                            onChange = { actions.onUpdateSettings { s -> s.copy(hapticsEnabled = it) } },
                            testTag = "settings_toggle_haptics",
                        )
                    }
                }

                // 7. Data & Backup (collapsed by default)
                item(key = "data") {
                    CollapsibleSettingsCard(
                        title = "Data & Backup",
                        summary = "Export or restore local data",
                        icon = Icons.Outlined.Storage,
                        expanded = dataExpanded,
                        onToggle = { dataExpanded = !dataExpanded },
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
                                onClick = actions::onExportBackup,
                            )
                            StudioButton(
                                label = "Import backup",
                                modifier = Modifier.weight(1f).testTag("settings_import_backup"),
                                onClick = { showImportConfirm = true },
                            )
                        }
                    }
                }

                // 8. About
                item(key = "about") {
                    SettingsGroupCard(
                        title = "About",
                        subtitle = "Chess Coach 2.0 · Offline coaching core",
                        icon = Icons.Outlined.Info,
                    ) {
                        StudioListRow(
                            title = "Open-source licenses",
                            subtitle = "Engine & chess piece attribution",
                            onClick = actions::onOpenLicenses,
                            modifier = Modifier.testTag("settings_licenses_row"),
                        )
                    }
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
                TextButton(
                    onClick = {
                        showImportConfirm = false
                        actions.onImportBackup()
                    },
                ) {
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

/**
 * Live declarative preview tile rendered directly from [ThemeSpec].
 * Automatically previews future themes (Material You, Hacker, Retro 98) with zero screen changes.
 */
@Composable
private fun ThemePreviewTile(
    preview: ThemeSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSpec = LocalThemeSpec.current
    val c = activeSpec.colors
    val tileShape = RoundedCornerShape(activeSpec.shapes.md)
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .studioSurface(
                role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                shape = tileShape,
                borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                overrideBorderColor = if (selected) c.accent else c.border,
            )
            .clickable(onClick = onClick)
            .padding(StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
    ) {
        // Mini live UI canvas previewing backdrop, surface style, accent, and corner shape
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(preview.shapes.sm))
                .border(StudioMetrics.Hairline, preview.colors.border, RoundedCornerShape(preview.shapes.sm)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (val bg = preview.backdrop) {
                    is BackdropSpec.Solid -> drawRect(color = bg.color)
                    is BackdropSpec.Scanlines -> {
                        drawRect(color = bg.base)
                        val step = bg.spacingDp.dp.toPx().coerceAtLeast(2f)
                        var y = 0f
                        while (y < size.height) {
                            drawLine(bg.lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += step
                        }
                    }
                    is BackdropSpec.AmbientBlur -> {
                        drawRect(color = bg.base)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(bg.primaryOrb, Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.2f),
                                radius = size.width * 0.65f,
                            ),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(bg.secondaryOrb, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.85f),
                                radius = size.width * 0.6f,
                            ),
                        )
                    }
                }
                val pad = 6.dp.toPx()
                val cw = size.width - pad * 2
                val ch = size.height - pad * 2
                val radiusPx = preview.shapes.sm.toPx().coerceAtMost(6.dp.toPx())
                drawRoundRect(
                    color = preview.colors.surface,
                    topLeft = Offset(pad, pad),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
                when (val st = preview.surfaceStyle) {
                    is SurfaceStyle.FrostedGlass -> {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(st.sheenTop, Color.Transparent),
                                startY = pad,
                                endY = size.height * 0.6f,
                            ),
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                    is SurfaceStyle.Beveled3D -> {
                        val b = 1.25.dp.toPx()
                        drawLine(st.highlight, Offset(pad, pad + b / 2f), Offset(pad + cw, pad + b / 2f), b)
                        drawLine(st.highlight, Offset(pad + b / 2f, pad), Offset(pad + b / 2f, pad + ch), b)
                        drawLine(st.shadow, Offset(pad, pad + ch - b / 2f), Offset(pad + cw, pad + ch - b / 2f), b)
                        drawLine(st.shadow, Offset(pad + cw - b / 2f, pad), Offset(pad + cw - b / 2f, pad + ch), b)
                    }
                    is SurfaceStyle.Terminal -> {
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = st.lineWidth.toPx()),
                        )
                    }
                    SurfaceStyle.Flat -> {
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
                // Mini accent pill inside preview card
                drawRoundRect(
                    color = preview.colors.accent,
                    topLeft = Offset(size.width - pad - 24.dp.toPx(), size.height * 0.5f - 5.dp.toPx()),
                    size = Size(18.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(radiusPx * 0.6f, radiusPx * 0.6f),
                )
                // Mini text lines
                drawRoundRect(
                    color = preview.colors.textPrimary.copy(alpha = 0.85f),
                    topLeft = Offset(pad + 6.dp.toPx(), size.height * 0.5f - 5.dp.toPx()),
                    size = Size(size.width * 0.36f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawRoundRect(
                    color = preview.colors.textMuted.copy(alpha = 0.7f),
                    topLeft = Offset(pad + 6.dp.toPx(), size.height * 0.5f + 2.dp.toPx()),
                    size = Size(size.width * 0.24f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                preview.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) c.accent else c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StudioBadge(text = preview.category, highlighted = selected)
        }
    }
}

@Composable
private fun CollapsibleSettingsCard(
    title: String,
    summary: String,
    icon: ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val ambientEnabled = LocalMotionPreferences.current.ambientAnimationsEnabled
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (ambientEnabled) tween(durationMillis = 180) else tween(durationMillis = 0),
        label = "settings_chevron_rotation",
    )

    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StudioMetrics.MinTouchTarget)
                .clickable(onClick = onToggle)
                .testTag(testTag),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .studioSurface(
                        role = SurfaceRole.AccentSoft,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(StudioMetrics.IconSm))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    summary,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = c.textSecondary,
                modifier = Modifier
                    .size(StudioMetrics.IconSm)
                    .rotate(chevronRotation),
            )
        }

        if (ambientEnabled) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(durationMillis = 200)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 160)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                    StudioDivider()
                    Spacer(Modifier.height(StudioMetrics.Space2xs))
                    content()
                }
            }
        } else if (expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                Spacer(Modifier.height(StudioMetrics.SpaceSm))
                StudioDivider()
                Spacer(Modifier.height(StudioMetrics.Space2xs))
                content()
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            modifier = Modifier.padding(bottom = StudioMetrics.SpaceSm),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .studioSurface(
                        role = SurfaceRole.AccentSoft,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(StudioMetrics.IconSm))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            content()
        }
    }
}

@Composable
private fun SettingsSubHeader(title: String) {
    val c = LocalThemeSpec.current.colors
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        color = c.accent,
        modifier = Modifier.padding(bottom = StudioMetrics.Space2xs),
    )
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    testTag: String? = null,
) {
    val c = LocalThemeSpec.current.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = StudioMetrics.MinTouchTarget)
        .alpha(if (enabled) 1f else 0.48f)
        .clickable(enabled = enabled) { onChange(!checked) }
        .padding(vertical = StudioMetrics.Space2xs)
        .let { if (testTag != null) it.testTag(testTag) else it }

    Row(
        modifier = rowModifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = StudioMetrics.SpaceMd)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.textPrimary)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textMuted,
                uncheckedTrackColor = c.surfaceHigh,
                uncheckedBorderColor = c.border,
            ),
        )
    }
}

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = { Text("Open-Source Licenses", style = MaterialTheme.typography.titleMedium, color = c.textPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Text("Stockfish lite-single (GPLv3)", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Chess Coach bundles Stockfish lite-single (compiled natively as libstockfish.so from nmrugg/stockfish.js with LITE_NET=yes) licensed under the GNU General Public License v3.0. Distributing an APK containing Stockfish requires making the corresponding source code available under a GPLv3-compatible license.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Text("Chess Coach 2.0 Core", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Built with Kotlin, Jetpack Compose, AndroidX DataStore, and the native C++17 Chess Coach coaching core.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Text("Chess Pieces & Attribution", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Board piece vector artwork uses the open-source cburnett chess piece set.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
