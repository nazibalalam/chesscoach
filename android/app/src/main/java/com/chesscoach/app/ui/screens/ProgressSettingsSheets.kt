package com.chesscoach.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.MiniBoardPreview
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.ThemePreset
import com.chesscoach.app.ui.theme.buildCoachPalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressSheet(vm: ChessCoachViewModel) {
    val pr by vm.progress.collectAsState()
    // Capture reactive colors outside Canvas DrawScope
    val accentColor = CoachColors.Accent
    val borderColor = CoachColors.Border

    ModalBottomSheet(
        onDismissRequest = { vm.openProgressSheet(false) },
        containerColor = CoachColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CoachDimens.SpaceLg, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Progress & Training Plan",
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.TextPrimary
            )

            // 2x2 stat grid prevents narrow-phone text collisions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Puzzle rating", "${pr.puzzleRating}", Modifier.weight(1f))
                    StatCard("Best streak", "${pr.bestStreak}", Modifier.weight(1f))
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Lessons done", "${pr.lessonsDone}/${pr.lessonsTotal}", Modifier.weight(1f))
                    StatCard("Puzzles solved", "${pr.puzzlesSolved}/${pr.puzzlesTotal}", Modifier.weight(1f))
                }
            }

            val ownGames = pr.games.filter { it.userColor >= 0 && it.accuracy > 0 }
            if (ownGames.size >= 2) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Accuracy trend (your own games)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextSecondary
                    )
                    Surface(
                        color = CoachColors.SurfaceElevated,
                        shape = RoundedCornerShape(CoachDimens.RadiusMd),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusMd))
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            drawLine(
                                color = borderColor,
                                start = Offset(0f, size.height * 0.5f),
                                end = Offset(size.width, size.height * 0.5f),
                                strokeWidth = 1.5f
                            )
                            val path = Path()
                            ownGames.forEachIndexed { i, g ->
                                val x = i.toFloat() / (ownGames.size - 1).coerceAtLeast(1) * size.width
                                val y = size.height - (g.accuracy.toFloat() / 100f).coerceIn(0f, 1f) * size.height
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                drawCircle(color = accentColor, radius = 4.5f, center = Offset(x, y))
                            }
                            drawPath(path, color = accentColor, style = Stroke(width = 3f))
                        }
                    }
                }
            }

            if (pr.weaknesses.isNotEmpty()) {
                HorizontalDivider(color = CoachColors.Border)
                Text(
                    "Recurring weaknesses",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoachColors.Warning
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pr.weaknesses.forEach { w ->
                        StackedChoiceRow(
                            title = "${w.title} · ${w.count}x",
                            subtitle = w.advice,
                            onClick = {
                                vm.openProgressSheet(false)
                                vm.startPuzzleTheme(w.puzzleTheme)
                            }
                        )
                    }
                }
            }

            if (pr.recommendations.isNotEmpty()) {
                HorizontalDivider(color = CoachColors.Border)
                Text(
                    "Recommended next steps",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoachColors.TextPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pr.recommendations.forEach { rec ->
                        StackedChoiceRow(
                            title = rec.title,
                            subtitle = rec.detail,
                            highlighted = true,
                            onClick = {
                                vm.openProgressSheet(false)
                                vm.handleActionLink(rec.action, rec.arg)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(CoachDimens.RadiusMd))
            .background(CoachColors.SurfaceElevated)
            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusMd))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            value,
            style = TabularMono.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = CoachColors.TextPrimary,
            maxLines = 1
        )
        Text(label, fontSize = 11.sp, color = CoachColors.TextMuted, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: ChessCoachViewModel) {
    val st by vm.settings.collectAsState()
    val engineName by vm.engineName.collectAsState()
    val currentPreset = ThemePreset.fromId(st.themePreset)
    val currentAccent = AccentOption.fromId(st.accentId)
    val currentBoard = BoardPalette.fromId(st.boardPaletteId)

    ModalBottomSheet(
        onDismissRequest = { vm.openSettingsSheet(false) },
        containerColor = CoachColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CoachDimens.SpaceLg, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            if (engineName.isNotEmpty()) {
                Text("Engine: $engineName", fontSize = 12.sp, color = CoachColors.TextMuted)
            }

            // Appearance customization
            Text("Appearance", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)

            // Theme presets (2x2 grid)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme", fontSize = 12.sp, color = CoachColors.TextSecondary)
                ThemePreset.entries.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { preset ->
                            val selected = preset == currentPreset
                            val preview = buildCoachPalette(preset, currentAccent, currentBoard)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                                    .background(if (selected) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) CoachColors.Accent else CoachColors.Border,
                                        shape = RoundedCornerShape(CoachDimens.RadiusMd)
                                    )
                                    .clickable { vm.updateSettings { s -> s.copy(themePreset = preset.id) } }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(preview.background)
                                        .border(1.dp, preview.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(preview.surface)
                                    )
                                }
                                Text(
                                    preset.label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) CoachColors.Accent else CoachColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Accent color swatches
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Accent color", fontSize = 12.sp, color = CoachColors.TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AccentOption.entries.forEach { opt ->
                        val selected = opt == currentAccent
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                                .clickable { vm.updateSettings { s -> s.copy(accentId = opt.id) } }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(opt.color)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) CoachColors.TextPrimary else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = opt.label,
                                        tint = opt.onColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                opt.label,
                                fontSize = 10.sp,
                                color = if (selected) CoachColors.TextPrimary else CoachColors.TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Board palette thumbnails
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Board palette", fontSize = 12.sp, color = CoachColors.TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BoardPalette.entries.forEach { board ->
                        val selected = board == currentBoard
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                                .background(if (selected) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) CoachColors.Accent else CoachColors.Border,
                                    shape = RoundedCornerShape(CoachDimens.RadiusMd)
                                )
                                .clickable { vm.updateSettings { s -> s.copy(boardPaletteId = board.id) } }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            MiniBoardPreview(
                                palette = board,
                                modifier = Modifier.size(44.dp)
                            )
                            Text(
                                board.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) CoachColors.Accent else CoachColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = CoachColors.Border)
            Text("Engine", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)

            SettingSlider("Opponent Elo", "${st.oppElo}", st.oppElo.toFloat(), 800f..3000f) {
                val rounded = ((it / 100f).toInt() * 100).coerceIn(800, 3000)
                vm.updateSettings { s -> s.copy(oppElo = rounded) }
            }
            SettingSlider("Analysis depth", "${st.depth}", st.depth.toFloat(), 8f..20f) {
                vm.updateSettings { s -> s.copy(depth = it.toInt()) }
            }
            SettingSlider("Hash memory", "${st.hashMb} MB", st.hashMb.toFloat(), 16f..256f) {
                val h = ((it / 16f).toInt() * 16).coerceIn(16, 256)
                vm.updateSettings { s -> s.copy(hashMb = h) }
            }
            SettingSlider("Threads", "${st.threads}", st.threads.toFloat(), 1f..4f) {
                vm.updateSettings { s -> s.copy(threads = it.toInt()) }
            }
            SettingSlider("Opponent think time", "${st.oppMs} ms", st.oppMs.toFloat(), 100f..2000f) {
                val ms = ((it / 50f).toInt() * 50).coerceIn(100, 2000)
                vm.updateSettings { s -> s.copy(oppMs = ms) }
            }

            HorizontalDivider(color = CoachColors.Border)
            Text("Coaching", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            ToggleRow("Live coaching after each move", st.liveCoaching) { vm.updateSettings { s -> s.copy(liveCoaching = it) } }
            ToggleRow("Show coaching arrows", st.showArrows) { vm.updateSettings { s -> s.copy(showArrows = it) } }
            ToggleRow("Explain chess terms", st.explainTerms) { vm.updateSettings { s -> s.copy(explainTerms = it) } }

            HorizontalDivider(color = CoachColors.Border)
            StackedChoiceRow(
                title = "Open-source licenses (GPLv3)",
                subtitle = "Stockfish & ChessCoach 2.0 attribution",
                onClick = { vm.openLicensesDialog(true) }
            )
            CompactActionButton(
                label = "Restart engine",
                primary = true,
                onClick = { vm.openSettingsSheet(false); vm.startEngines() },
                modifier = Modifier.fillMaxWidth().height(42.dp)
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingSlider(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 13.sp, color = CoachColors.TextPrimary)
            Text(valueText, style = TabularMono.copy(fontSize = 13.sp), color = CoachColors.Accent)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CoachColors.Accent,
                activeTrackColor = CoachColors.Accent,
                inactiveTrackColor = CoachColors.SurfaceHigh
            )
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = CoachColors.TextPrimary, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CoachColors.OnAccent,
                checkedTrackColor = CoachColors.Accent,
                uncheckedThumbColor = CoachColors.TextMuted,
                uncheckedTrackColor = CoachColors.SurfaceHigh,
                uncheckedBorderColor = CoachColors.Border
            )
        )
    }
}

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoachColors.SurfaceElevated,
        shape = RoundedCornerShape(CoachDimens.RadiusLg),
        title = { Text("Open-Source Licenses", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stockfish (GPLv3)", fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(
                    "ChessCoach bundles the Stockfish chess engine (compiled as libstockfish.so) licensed under the GNU General Public License v3.0. Distributing an APK containing Stockfish requires making the corresponding source code available under a GPLv3-compatible license.",
                    fontSize = 12.sp,
                    color = CoachColors.TextSecondary,
                    lineHeight = 18.sp
                )
                Text("ChessCoach 2.0 Core", fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(
                    "Built with Kotlin, Jetpack Compose, AndroidX DataStore, and the native C++17 ChessCoach coaching engine.",
                    fontSize = 12.sp,
                    color = CoachColors.TextSecondary,
                    lineHeight = 18.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = CoachColors.Accent) }
        }
    )
}
