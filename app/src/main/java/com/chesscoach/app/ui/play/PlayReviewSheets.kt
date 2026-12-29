package com.chesscoach.app.ui.play

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.unit.dp
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGameModal(
    safetyNetEnabled: Boolean,
    initialWhiteIsEngine: Boolean = false,
    initialBlackIsEngine: Boolean = true,
    initialWhiteElo: Int = 1400,
    initialBlackElo: Int = 1400,
    initialWhiteLimitStrength: Boolean = true,
    initialBlackLimitStrength: Boolean = true,
    initialDelayMs: Int = 450,
    onDelayChange: (Int) -> Unit = {},
    onSetSafetyNet: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onStartConfigured: (
        whiteIsEngine: Boolean,
        blackIsEngine: Boolean,
        whiteElo: Int,
        blackElo: Int,
        whiteLimitStrength: Boolean,
        blackLimitStrength: Boolean,
        safetyNet: Boolean,
    ) -> Unit,
    onPastePgn: () -> Unit,
    onOpenPgnFile: () -> Unit,
    onOpenExampleGames: () -> Unit,
    onSetFen: () -> Unit,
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
    var delayMs by remember { mutableIntStateOf(initialDelayMs.coerceIn(100, 15000)) }

    val activePreset = MatchPreset.entries.firstOrNull {
        it.wEng == whiteIsEngine && it.bEng == blackIsEngine
    } ?: MatchPreset.PVC
    val singleHuman = whiteIsEngine != blackIsEngine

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
            Text(
                "New game",
                style = MaterialTheme.typography.headlineSmall,
                color = c.textPrimary,
            )

            // Quick Match Presets
            StudioSegmentedControl(
                items = MatchPreset.entries.map { it to it.label },
                selected = activePreset,
                onSelect = { preset ->
                    whiteIsEngine = preset.wEng
                    blackIsEngine = preset.bEng
                },
            )

            // White Side Controller Card
            SideControllerCard(
                sideLabel = "White",
                isEngine = whiteIsEngine,
                elo = whiteElo,
                limitStrength = whiteLimitStrength,
                onEngineToggle = { whiteIsEngine = it },
                onEloChange = { whiteElo = it },
                onLimitToggle = { whiteLimitStrength = it },
                testTagPrefix = "new_game_white",
            )

            // Black Side Controller Card
            SideControllerCard(
                sideLabel = "Black",
                isEngine = blackIsEngine,
                elo = blackElo,
                limitStrength = blackLimitStrength,
                onEngineToggle = { blackIsEngine = it },
                onEloChange = { blackElo = it },
                onLimitToggle = { blackLimitStrength = it },
                testTagPrefix = "new_game_black",
            )

            if (whiteIsEngine && blackIsEngine) {
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    CvcDelayControls(
                        delayMs = delayMs,
                        onDelayChange = {
                            delayMs = it
                            onDelayChange(it)
                        },
                        testTagPrefix = "new_game_delay",
                    )
                }
            }

            if (singleHuman) {
                StudioCard(
                    role = SurfaceRole.High,
                    padding = StudioMetrics.SpaceMd,
                    onClick = { onSetSafetyNet(!safetyNetEnabled) },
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
                        Switch(
                            checked = safetyNetEnabled,
                            onCheckedChange = onSetSafetyNet,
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
                label = when {
                    whiteIsEngine && blackIsEngine -> "Start CPU vs CPU"
                    whiteIsEngine -> "Play as Black"
                    blackIsEngine -> "Play as White"
                    else -> "Start Player vs Player"
                },
                variant = StudioButtonVariant.Primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_configured_game_button"),
                onClick = {
                    onStartConfigured(
                        whiteIsEngine,
                        blackIsEngine,
                        whiteElo,
                        blackElo,
                        whiteLimitStrength,
                        blackLimitStrength,
                        singleHuman && safetyNetEnabled,
                    )
                },
            )

            StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                StudioListRow(
                    title = "Paste PGN or FEN",
                    subtitle = "Import from clipboard or any format",
                    leadingIcon = Icons.Outlined.ContentPaste,
                    onClick = onPastePgn,
                )
                StudioDivider()
                StudioListRow(
                    title = "Open PGN file",
                    subtitle = "Load a .pgn file from device",
                    leadingIcon = Icons.Outlined.UploadFile,
                    onClick = onOpenPgnFile,
                )
                StudioDivider()
                StudioListRow(
                    title = "Set position (FEN)",
                    subtitle = "Jump straight to a custom board",
                    leadingIcon = Icons.Outlined.Pin,
                    onClick = onSetFen,
                )
                StudioDivider()
                StudioListRow(
                    title = "Example games",
                    subtitle = "Kasparov's Immortal, Fischer & classic gems",
                    leadingIcon = Icons.Outlined.AutoAwesome,
                    onClick = onOpenExampleGames,
                    modifier = Modifier.testTag("new_game_example_games_button"),
                )
            }

            Spacer(Modifier.height(StudioMetrics.SpaceSm))
        }
    }
}

@Composable
internal fun SideControllerCard(
    sideLabel: String,
    isEngine: Boolean,
    elo: Int,
    limitStrength: Boolean,
    onEngineToggle: (Boolean) -> Unit,
    onEloChange: (Int) -> Unit,
    onLimitToggle: (Boolean) -> Unit,
    testTagPrefix: String,
) {
    val c = LocalThemeSpec.current.colors
    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    sideLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                )
                StudioBadge(
                    text = when {
                        !isEngine -> "Human"
                        limitStrength -> "CPU $elo"
                        else -> "CPU Max"
                    },
                    highlighted = isEngine,
                )
            }
            StudioSegmentedControl(
                items = listOf(false to "Human", true to "Computer"),
                selected = isEngine,
                onSelect = onEngineToggle,
            )
            if (isEngine) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Limit strength (Elo)",
                        style = MaterialTheme.typography.labelMedium,
                        color = c.textSecondary,
                    )
                    Switch(
                        checked = limitStrength,
                        onCheckedChange = onLimitToggle,
                        modifier = Modifier.testTag("${testTagPrefix}_limit_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onAccent,
                            checkedTrackColor = c.accent,
                            uncheckedThumbColor = c.textMuted,
                            uncheckedTrackColor = c.inset,
                            uncheckedBorderColor = c.border,
                        ),
                    )
                }
                if (limitStrength) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("800", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            Text(
                                "$elo Elo",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = c.accent,
                            )
                            Text("3190", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        }
                        Slider(
                            value = elo.toFloat(),
                            onValueChange = { raw ->
                                val stepped = ((raw / 50f).roundToInt() * 50).coerceIn(800, 3190)
                                onEloChange(stepped)
                            },
                            valueRange = 800f..3190f,
                            modifier = Modifier.testTag("${testTagPrefix}_elo_slider"),
                            colors = SliderDefaults.colors(
                                thumbColor = c.accent,
                                activeTrackColor = c.accent,
                                inactiveTrackColor = c.inset,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedGamesModal(
    games: List<SavedGameRecord>,
    activeGameId: String,
    onDismiss: () -> Unit,
    onOpenGame: (String) -> Unit,
    onRequestDelete: (SavedGameRecord) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Saved games",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textPrimary,
                )
                StudioBadge(text = "${games.size}")
            }

            if (games.isEmpty()) {
                StudioEmptyState(
                    icon = Icons.Outlined.History,
                    title = "No saved games yet",
                    description = "Games you play or import will appear here for review anytime.",
                )
            } else {
                StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                    games.forEachIndexed { index, rec ->
                        val active = rec.id == activeGameId
                        val meta = buildList {
                            add(fmt.format(Date(rec.updatedAtMs)))
                            if (rec.result.isNotBlank() && rec.result != "*") add(rec.result)
                            if (rec.assisted) add("Assisted")
                        }.joinToString(" · ")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenGame(rec.id) }
                                .padding(start = StudioMetrics.SpaceLg, end = StudioMetrics.SpaceXs, top = StudioMetrics.SpaceSm, bottom = StudioMetrics.SpaceSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    Text(
                                        rec.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (active) c.accent else c.textPrimary,
                                        maxLines = 1,
                                    )
                                    if (active) {
                                        StudioBadge(text = "Open", highlighted = true)
                                    }
                                }
                                Text(
                                    meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                    maxLines = 1,
                                )
                            }
                            IconButton(onClick = { onRequestDelete(rec) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete game",
                                    tint = c.textMuted,
                                    modifier = Modifier.size(StudioMetrics.IconSm),
                                )
                            }
                        }
                        if (index < games.lastIndex) {
                            StudioDivider()
                        }
                    }
                }
            }

            Spacer(Modifier.height(StudioMetrics.SpaceSm))
        }
    }
}

@Composable
fun ConfirmResignDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text("Resign game?", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        },
        text = {
            Text(
                "This ends the game as a loss and reviews your moves.",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Resign", color = c.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}

@Composable
fun ConfirmDeleteGameDialog(
    target: SavedGameRecord,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text("Delete game?", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        },
        text = {
            Text(
                "Remove \"${target.title}\" from saved games?",
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = c.danger)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        },
    )
}
