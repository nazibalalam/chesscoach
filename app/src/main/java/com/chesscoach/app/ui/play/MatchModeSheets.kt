package com.chesscoach.app.ui.play

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.chesscoach.app.data.CoachSettings
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import java.util.Locale
import kotlin.math.roundToInt

internal enum class MatchPreset(val label: String, val wEng: Boolean, val bEng: Boolean) {
    PVC("PvC", false, true),
    CVP("CvP", true, false),
    PVP("PvP", false, false),
    CVC("CvC", true, true),
}

internal fun formatDelayLabel(ms: Int): String {
    val clamped = ms.coerceIn(100, 15000)
    if (clamped % 1000 == 0) return "${clamped / 1000}s"
    if (clamped % 100 == 0) return String.format(Locale.US, "%.1fs", clamped / 1000.0)
    return String.format(Locale.US, "%.2fs", clamped / 1000.0)
}

internal fun formatDelayInput(ms: Int): String {
    val clamped = ms.coerceIn(100, 15000)
    return when {
        clamped % 1000 == 0 -> "${clamped / 1000}"
        clamped % 100 == 0 -> String.format(Locale.US, "%.1f", clamped / 1000.0)
        else -> String.format(Locale.US, "%.2f", clamped / 1000.0)
    }
}

@Composable
internal fun CvcDelayControls(
    delayMs: Int,
    onDelayChange: (Int) -> Unit,
    testTagPrefix: String = "cvc_delay",
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    var textDraft by remember { mutableStateOf(formatDelayInput(delayMs)) }
    var textError by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Computer move time",
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
            )
            StudioBadge(
                text = "${formatDelayLabel(delayMs)} ($delayMs ms)",
                highlighted = true,
            )
        }

        // Quick preset chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
        ) {
            CoachSettings.allowedCvcDelays.forEach { preset ->
                val selected = delayMs == preset
                FilterChip(
                    selected = selected,
                    onClick = {
                        textError = null
                        textDraft = formatDelayInput(preset)
                        onDelayChange(preset)
                    },
                    label = {
                        Text(
                            formatDelayLabel(preset),
                            style = MaterialTheme.typography.labelMedium,
                        )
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
                    modifier = Modifier.testTag("${testTagPrefix}_preset_$preset"),
                )
            }
        }

        // Fine-grained slider (0.1s .. 15s in 100ms steps)
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("0.1s", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                Text(
                    formatDelayLabel(delayMs),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = c.accent,
                )
                Text("15s", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            }
            Slider(
                value = delayMs.coerceIn(100, 15000).toFloat(),
                onValueChange = { raw ->
                    val stepped = ((raw / 100f).roundToInt() * 100).coerceIn(100, 15000)
                    textError = null
                    textDraft = formatDelayInput(stepped)
                    onDelayChange(stepped)
                },
                valueRange = 100f..15000f,
                modifier = Modifier.testTag("${testTagPrefix}_slider"),
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.inset,
                ),
            )
        }

        // Custom exact seconds numeric input
        OutlinedTextField(
            value = textDraft,
            onValueChange = { raw ->
                textDraft = raw
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) {
                    textError = "Enter 0.1 to 15.0"
                } else {
                    val parsed = trimmed.toDoubleOrNull()
                    if (parsed == null || parsed < 0.1 || parsed > 15.0) {
                        textError = "Enter a value between 0.1 and 15 seconds"
                    } else {
                        textError = null
                        onDelayChange((parsed * 1000.0).roundToInt().coerceIn(100, 15000))
                    }
                }
            },
            label = { Text("Custom seconds (0.1–15)") },
            suffix = { Text("s", color = c.textMuted) },
            isError = textError != null,
            supportingText = textError?.let { msg -> { Text(msg, color = c.danger) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(spec.shapes.md),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.border,
                focusedTextColor = c.textPrimary,
                unfocusedTextColor = c.textPrimary,
                focusedContainerColor = c.inset,
                unfocusedContainerColor = c.inset,
                focusedLabelColor = c.accent,
                unfocusedLabelColor = c.textMuted,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${testTagPrefix}_input"),
        )
    }
}

@Composable
fun CvcDelayDialog(
    initialDelayMs: Int,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    var draftDelayMs by remember(initialDelayMs) { mutableIntStateOf(initialDelayMs.coerceIn(100, 15000)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text(
                "Computer move time",
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Text(
                    "Thinking time given to each computer per move (up to 15s). Syncs with Opponent move time in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                CvcDelayControls(
                    delayMs = draftDelayMs,
                    onDelayChange = { draftDelayMs = it },
                    testTagPrefix = "cvc_delay_dialog",
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(draftDelayMs) },
                modifier = Modifier.testTag("cvc_delay_apply_button"),
            ) {
                Text("Apply", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchModeModal(
    safetyNetEnabled: Boolean,
    initialWhiteIsEngine: Boolean,
    initialBlackIsEngine: Boolean,
    initialWhiteElo: Int,
    initialBlackElo: Int,
    initialWhiteLimitStrength: Boolean,
    initialBlackLimitStrength: Boolean,
    initialDelayMs: Int,
    onDismiss: () -> Unit,
    onApply: (
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean,
        delayMs: Int,
    ) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var whiteIsEngine by remember { mutableStateOf(initialWhiteIsEngine) }
    var blackIsEngine by remember { mutableStateOf(initialBlackIsEngine) }
    var whiteElo by remember { mutableIntStateOf(initialWhiteElo.coerceIn(800, 3190)) }
    var blackElo by remember { mutableIntStateOf(initialBlackElo.coerceIn(800, 3190)) }
    var whiteLimitStrength by remember { mutableStateOf(initialWhiteLimitStrength) }
    var blackLimitStrength by remember { mutableStateOf(initialBlackLimitStrength) }
    var safetyNet by remember { mutableStateOf(safetyNetEnabled) }
    var delayMs by remember { mutableIntStateOf(initialDelayMs.coerceIn(100, 15000)) }

    val activePreset = MatchPreset.entries.firstOrNull {
        it.wEng == whiteIsEngine && it.bEng == blackIsEngine
    } ?: MatchPreset.PVC
    val singleHuman = whiteIsEngine != blackIsEngine
    val isCvC = whiteIsEngine && blackIsEngine

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(topStart = spec.shapes.xl, topEnd = spec.shapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = StudioMetrics.SpaceLg, vertical = StudioMetrics.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "Change mode & players",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textPrimary,
                )
                Text(
                    "Switch controllers on the current game without losing moves.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }

            StudioSegmentedControl(
                items = MatchPreset.entries.map { it to it.label },
                selected = activePreset,
                onSelect = { preset ->
                    whiteIsEngine = preset.wEng
                    blackIsEngine = preset.bEng
                },
            )

            SideControllerCard(
                sideLabel = "White",
                isEngine = whiteIsEngine,
                elo = whiteElo,
                limitStrength = whiteLimitStrength,
                onEngineToggle = { whiteIsEngine = it },
                onEloChange = { whiteElo = it },
                onLimitToggle = { whiteLimitStrength = it },
                testTagPrefix = "switch_mode_white",
            )

            SideControllerCard(
                sideLabel = "Black",
                isEngine = blackIsEngine,
                elo = blackElo,
                limitStrength = blackLimitStrength,
                onEngineToggle = { blackIsEngine = it },
                onEloChange = { blackElo = it },
                onLimitToggle = { blackLimitStrength = it },
                testTagPrefix = "switch_mode_black",
            )

            if (isCvC) {
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    CvcDelayControls(
                        delayMs = delayMs,
                        onDelayChange = { delayMs = it },
                        testTagPrefix = "switch_mode_delay",
                    )
                }
            }

            if (singleHuman) {
                StudioCard(
                    role = SurfaceRole.High,
                    padding = StudioMetrics.SpaceMd,
                    onClick = { safetyNet = !safetyNet },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = StudioMetrics.SpaceSm),
                        ) {
                            Text(
                                "Safety net",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.textPrimary,
                            )
                            Text(
                                "Warn before major blunders (marks game Assisted)",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textMuted,
                            )
                        }
                        Spacer(Modifier.width(StudioMetrics.SpaceXs))
                        Switch(
                            checked = safetyNet,
                            onCheckedChange = { safetyNet = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = c.onAccent,
                                checkedTrackColor = c.accent,
                                uncheckedThumbColor = c.textMuted,
                                uncheckedTrackColor = c.inset,
                                uncheckedBorderColor = c.border,
                            ),
                        )
                    }
                }
            }

            StudioButton(
                label = "Apply to current game",
                variant = StudioButtonVariant.Primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apply_mode_button"),
                onClick = {
                    onApply(
                        whiteIsEngine,
                        blackIsEngine,
                        whiteElo,
                        blackElo,
                        whiteLimitStrength,
                        blackLimitStrength,
                        singleHuman && safetyNet,
                        delayMs,
                    )
                },
            )

            Spacer(Modifier.height(StudioMetrics.SpaceSm))
        }
    }
}
