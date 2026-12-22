package com.chesscoach.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.TabularMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressSheet(vm: ChessCoachViewModel) {
    val pr by vm.progress.collectAsState()
    ModalBottomSheet(
        onDismissRequest = { vm.openProgressSheet(false) },
        containerColor = CoachColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Progress & Training Plan", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatBlock("Puzzle rating", "${pr.puzzleRating}")
                StatBlock("Best streak", "${pr.bestStreak}")
                StatBlock("Lessons", "${pr.lessonsDone}/${pr.lessonsTotal}")
                StatBlock("Solved", "${pr.puzzlesSolved}/${pr.puzzlesTotal}")
            }

            val ownGames = pr.games.filter { it.userColor >= 0 && it.accuracy > 0 }
            if (ownGames.size >= 2) {
                Text("Accuracy trend (your own games)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextSecondary)
                Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                    val path = Path()
                    ownGames.forEachIndexed { i, g ->
                        val x = i.toFloat() / (ownGames.size - 1).coerceAtLeast(1) * size.width
                        val y = size.height - (g.accuracy.toFloat() / 100f).coerceIn(0f, 1f) * size.height
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        drawCircle(color = CoachColors.Accent, radius = 4f, center = Offset(x, y))
                    }
                    drawPath(path, color = CoachColors.Accent, style = Stroke(width = 3f))
                }
            }

            if (pr.weaknesses.isNotEmpty()) {
                HorizontalDivider(color = CoachColors.Border)
                Text("Recurring weaknesses", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Warning)
                pr.weaknesses.forEach { w ->
                    Surface(
                        color = CoachColors.SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().clickable {
                            vm.openProgressSheet(false)
                            vm.startPuzzleTheme(w.puzzleTheme)
                        }
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${w.title} · ${w.count}x", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CoachColors.TextPrimary)
                            Text(w.advice, fontSize = 12.sp, color = CoachColors.TextSecondary)
                        }
                    }
                }
            }

            HorizontalDivider(color = CoachColors.Border)
            Text("Recommended next steps", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            pr.recommendations.forEach { rec ->
                Surface(
                    color = CoachColors.SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().clickable {
                        vm.openProgressSheet(false)
                        vm.handleActionLink(rec.action, rec.arg)
                    }
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(rec.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = CoachColors.AccentBlue)
                        Text(rec.detail, fontSize = 12.sp, color = CoachColors.TextSecondary)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(value, style = TabularMono.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold), color = CoachColors.TextPrimary)
        Text(label, fontSize = 11.sp, color = CoachColors.TextMuted)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(vm: ChessCoachViewModel) {
    val st by vm.settings.collectAsState()
    val engineName by vm.engineName.collectAsState()

    ModalBottomSheet(
        onDismissRequest = { vm.openSettingsSheet(false) },
        containerColor = CoachColors.Surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Settings", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            if (engineName.isNotEmpty()) {
                Text("Engine: $engineName", fontSize = 12.sp, color = CoachColors.TextMuted)
            }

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
            ToggleRow("Live coaching after each move", st.liveCoaching) { vm.updateSettings { s -> s.copy(liveCoaching = it) } }
            ToggleRow("Show coaching arrows", st.showArrows) { vm.updateSettings { s -> s.copy(showArrows = it) } }
            ToggleRow("Explain chess terms", st.explainTerms) { vm.updateSettings { s -> s.copy(explainTerms = it) } }

            HorizontalDivider(color = CoachColors.Border)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { vm.openLicensesDialog(true) }) {
                    Text("Open-source licenses (GPLv3)", color = CoachColors.AccentBlue, fontSize = 13.sp)
                }
                Button(
                    onClick = { vm.openSettingsSheet(false); vm.startEngines() },
                    colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
                ) { Text("Restart engine", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(Modifier.height(24.dp))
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
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, color = CoachColors.TextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoachColors.SurfaceElevated,
        title = { Text("Open-Source Licenses", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Stockfish (GPLv3)", fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(
                    "ChessCoach bundles the Stockfish chess engine (compiled as libstockfish.so) licensed under the GNU General Public License v3.0. Distributing an APK containing Stockfish requires making the corresponding source code available under a GPLv3-compatible license.",
                    fontSize = 12.sp,
                    color = CoachColors.TextSecondary
                )
                Text("ChessCoach 2.0 Core", fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(
                    "Built with Kotlin, Jetpack Compose, AndroidX DataStore, and the native C++17 ChessCoach coaching engine.",
                    fontSize = 12.sp,
                    color = CoachColors.TextSecondary
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = CoachColors.Accent) }
        }
    )
}
