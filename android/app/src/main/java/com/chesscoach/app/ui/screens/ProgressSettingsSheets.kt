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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import com.chesscoach.app.ui.components.SegmentedControl
import com.chesscoach.app.ui.components.StackedChoiceRow
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.ThemePreset
import com.chesscoach.app.ui.theme.buildCoachPalette
import com.chesscoach.app.ui.theme.coachGlassSurface
import java.text.DateFormat
import java.util.Date

private fun levelName(level: Int): String = when (level) {
    0 -> "Beginner"
    1 -> "Intermediate"
    else -> "Advanced"
}

/**
 * Task 7 & 11: Full Progress tab screen.
 * Exact section order: recommended next steps, accuracy chart, recurring weaknesses, totals, recent games.
 */
@Composable
fun ProgressScreen(vm: ChessCoachViewModel) {
    val pr by vm.progress.collectAsState()
    val st by vm.settings.collectAsState()
    val accentColor = CoachColors.Accent
    val borderColor = CoachColors.Border

    val showLevelSuggestion = pr.suggestedLevel > st.level && pr.suggestedLevel != st.dismissedSuggestedLevel

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.ScreenBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CoachDimens.SpaceLg, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Task 11: Level-up suggestion banner with Switch / Not now
        if (showLevelSuggestion) {
            Surface(
                color = CoachColors.AccentSoft,
                shape = RoundedCornerShape(CoachDimens.RadiusMd),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CoachColors.Accent.copy(alpha = 0.45f), RoundedCornerShape(CoachDimens.RadiusMd))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Ready for ${levelName(pr.suggestedLevel)} coaching?",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextPrimary
                    )
                    Text(
                        "Your recent results suggest switching from ${levelName(st.level)} to ${levelName(pr.suggestedLevel)}.",
                        fontSize = 12.sp,
                        color = CoachColors.TextSecondary,
                        lineHeight = 17.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactActionButton("Switch", primary = true) {
                            vm.acceptSuggestedLevel(pr.suggestedLevel)
                        }
                        CompactActionButton("Not now") {
                            vm.dismissSuggestedLevel(pr.suggestedLevel)
                        }
                    }
                }
            }
        }

        // 1. Recommended next steps
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Recommended next steps",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.TextPrimary
            )
            if (pr.recommendations.isEmpty()) {
                Text(
                    "Play a game and review it to get tailored coaching suggestions.",
                    fontSize = 12.sp,
                    color = CoachColors.TextMuted
                )
            } else {
                pr.recommendations.forEach { rec ->
                    StackedChoiceRow(
                        title = rec.title,
                        subtitle = rec.detail,
                        highlighted = true,
                        onClick = { vm.handleActionLink(rec.action, rec.arg) }
                    )
                }
            }
        }

        HorizontalDivider(color = CoachColors.Border)

        // 2. Accuracy chart
        val ownGames = pr.games.filter { it.userColor >= 0 && it.accuracy > 0 }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Accuracy chart",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.TextPrimary
            )
            if (ownGames.size >= 2) {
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
                            .height(92.dp)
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
            } else {
                Text(
                    "Review at least 2 of your own games to see your accuracy trend.",
                    fontSize = 12.sp,
                    color = CoachColors.TextMuted
                )
            }
        }

        HorizontalDivider(color = CoachColors.Border)

        // 3. Recurring weaknesses
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Recurring weaknesses",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.Warning
            )
            if (pr.weaknesses.isEmpty()) {
                Text(
                    "No recurring mistakes recorded yet.",
                    fontSize = 12.sp,
                    color = CoachColors.TextMuted
                )
            } else {
                pr.weaknesses.forEach { w ->
                    StackedChoiceRow(
                        title = "${w.title} · ${w.count}x",
                        subtitle = w.advice,
                        onClick = { vm.startPuzzleTheme(w.puzzleTheme) }
                    )
                }
            }
        }

        HorizontalDivider(color = CoachColors.Border)

        // 4. Totals
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Totals",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.TextPrimary
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Puzzle rating", "${pr.puzzleRating}", Modifier.weight(1f))
                StatCard("Best streak", "${pr.bestStreak}", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Lessons done", "${pr.lessonsDone}/${pr.lessonsTotal}", Modifier.weight(1f))
                StatCard("Puzzles solved", "${pr.puzzlesSolved}/${pr.puzzlesTotal}", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Games reviewed", "${pr.playerGames}", Modifier.weight(1f))
                StatCard(
                    "Avg accuracy (5)",
                    if (pr.avgAccuracy5 >= 0) "${pr.avgAccuracy5.toInt()}%" else "—",
                    Modifier.weight(1f)
                )
            }
        }

        HorizontalDivider(color = CoachColors.Border)

        // 5. Recent games
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "Recent games",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = CoachColors.TextPrimary
            )
            val recent = pr.games.takeLast(10).reversed()
            if (recent.isEmpty()) {
                Text("No reviewed games yet.", fontSize = 12.sp, color = CoachColors.TextMuted)
            } else {
                val fmt = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }
                recent.forEach { g ->
                    Surface(
                        color = CoachColors.SurfaceElevated,
                        shape = RoundedCornerShape(CoachDimens.RadiusMd),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusMd))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    "${g.white.ifBlank { "White" }} vs ${g.black.ifBlank { "Black" }}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = CoachColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val dateStr = if (g.ts > 0) fmt.format(Date(g.ts * 1000L)) else ""
                                Text(
                                    listOfNotNull(
                                        g.opening.takeIf { it.isNotBlank() },
                                        dateStr.takeIf { it.isNotBlank() }
                                    ).joinToString(" · "),
                                    fontSize = 11.sp,
                                    color = CoachColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    g.result.ifBlank { "*" },
                                    style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = CoachColors.TextPrimary
                                )
                                if (g.accuracy > 0) {
                                    Text(
                                        "${g.accuracy.toInt()}%",
                                        style = TabularMono.copy(fontSize = 11.sp),
                                        color = CoachColors.Accent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .coachGlassSurface(
                shape = RoundedCornerShape(CoachDimens.RadiusMd),
                baseColor = CoachColors.SurfaceElevated,
                borderWidth = 0.75.dp
            )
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

/**
 * Tasks 8, 14, 20: Clean Settings sheet with exact section order:
 * Coaching, Opponent, Analysis, Data, Appearance, About.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    vm: ChessCoachViewModel,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
) {
    val st by vm.settings.collectAsState()
    val engineName by vm.engineName.collectAsState()
    val currentPreset = ThemePreset.fromId(st.themePreset)
    val currentAccent = AccentOption.fromId(st.accentId)
    val currentBoard = BoardPalette.fromId(st.boardPaletteId)

    var eloDraft by remember(st.oppElo) { mutableFloatStateOf(st.oppElo.toFloat()) }
    var showImportConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = { vm.openSettingsSheet(false) },
        containerColor = if (CoachColors.isGlass) CoachColors.Background.copy(alpha = 0.94f) else CoachColors.Surface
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

            // 1. Coaching
            Text("Coaching", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            SegmentedControl(
                items = listOf(0 to "Beginner", 1 to "Intermediate", 2 to "Advanced"),
                selected = st.level,
                onSelect = vm::setLevel
            )
            ToggleRow("Live coaching after each move", st.liveCoaching) { vm.updateSettings { s -> s.copy(liveCoaching = it) } }
            ToggleRow("Show coaching arrows", st.showArrows) { vm.updateSettings { s -> s.copy(showArrows = it) } }
            ToggleRow("Explain chess terms", st.explainTerms) { vm.updateSettings { s -> s.copy(explainTerms = it) } }
            ToggleRow("Confirm move (Play mode)", st.confirmMove) { vm.updateSettings { s -> s.copy(confirmMove = it) } }

            HorizontalDivider(color = CoachColors.Border)

            // 2. Opponent (slider applies on release)
            Text("Opponent", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            Column {
                val rounded = ((eloDraft / 100f).toInt() * 100).coerceIn(800, 3000)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Strength (Elo)", fontSize = 13.sp, color = CoachColors.TextPrimary)
                    Text("$rounded", style = TabularMono.copy(fontSize = 13.sp), color = CoachColors.Accent)
                }
                Slider(
                    value = eloDraft,
                    onValueChange = { eloDraft = it },
                    onValueChangeFinished = {
                        val next = ((eloDraft / 100f).toInt() * 100).coerceIn(800, 3000)
                        vm.updateSettings { s -> s.copy(oppElo = next) }
                    },
                    valueRange = 800f..3000f,
                    colors = SliderDefaults.colors(
                        thumbColor = CoachColors.Accent,
                        activeTrackColor = CoachColors.Accent,
                        inactiveTrackColor = CoachColors.SurfaceHigh
                    )
                )
            }

            HorizontalDivider(color = CoachColors.Border)

            // 3. Analysis (Quick=10, Standard=12, Deep=16)
            Text("Analysis", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            SegmentedControl(
                items = listOf(10 to "Quick", 12 to "Standard", 16 to "Deep"),
                selected = st.depth,
                onSelect = { d -> vm.updateSettings { s -> s.copy(depth = d) } }
            )
            if (engineName.isNotEmpty()) {
                Text("Engine: $engineName", fontSize = 12.sp, color = CoachColors.TextMuted)
            }
            CompactActionButton(
                label = "Restart engine",
                onClick = { vm.openSettingsSheet(false); vm.startEngines() },
                modifier = Modifier.fillMaxWidth().height(40.dp)
            )

            HorizontalDivider(color = CoachColors.Border)

            // 4. Data (Backup & Restore zip)
            Text("Data", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CompactActionButton(
                    label = "Export backup",
                    primary = true,
                    onClick = onExportBackup,
                    modifier = Modifier.weight(1f).height(40.dp)
                )
                CompactActionButton(
                    label = "Import backup",
                    onClick = { showImportConfirm = true },
                    modifier = Modifier.weight(1f).height(40.dp)
                )
            }

            HorizontalDivider(color = CoachColors.Border)

            // 5. Appearance (Color schemes incl. glossy glass, Accents, Board palettes)
            Text("Appearance", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            Text("Color scheme", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreset.allowed.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { preset ->
                            val selected = preset == currentPreset
                            val previewAccent = AccentOption.fromId(preset.defaultAccentId)
                            val preview = buildCoachPalette(preset, previewAccent, currentBoard)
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
                                    .clickable {
                                        vm.updateSettings { s ->
                                            s.copy(
                                                themePreset = preset.id,
                                                accentId = preset.defaultAccentId,
                                            )
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = 1.dp,
                                            color = if (preview.isGlass) preview.glassBorderTop else preview.border,
                                            shape = CircleShape
                                        )
                                ) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        drawRect(color = preview.background)
                                        if (preview.isGlass) {
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(preview.glowPrimary, Color.Transparent),
                                                    center = Offset(size.width * 0.25f, size.height * 0.25f),
                                                    radius = size.width * 0.95f
                                                )
                                            )
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(preview.glowTertiary, Color.Transparent),
                                                    center = Offset(size.width * 0.85f, size.height * 0.85f),
                                                    radius = size.width * 0.75f
                                                )
                                            )
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                                                )
                                            )
                                        } else {
                                            drawCircle(
                                                color = preview.surface,
                                                radius = size.width * 0.22f,
                                                center = center
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        preset.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) CoachColors.Accent else CoachColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (preset.isGlass) {
                                        Text(
                                            "Glossy glow",
                                            fontSize = 10.sp,
                                            color = CoachColors.TextMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            Text("Accent", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentOption.allowed.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { acc ->
                            val selected = acc == currentAccent
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                                    .background(if (selected) CoachColors.AccentSoft else CoachColors.SurfaceElevated)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) acc.color else CoachColors.Border,
                                        shape = RoundedCornerShape(CoachDimens.RadiusMd)
                                    )
                                    .clickable { vm.updateSettings { s -> s.copy(accentId = acc.id) } }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(acc.color)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)
                                            )
                                        )
                                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                                )
                                Text(
                                    acc.label,
                                    fontSize = 10.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) CoachColors.TextPrimary else CoachColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            Text("Board", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = CoachColors.TextSecondary)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoardPalette.allowed.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { board ->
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
                                MiniBoardPreview(palette = board, modifier = Modifier.size(40.dp))
                                Text(
                                    board.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) CoachColors.Accent else CoachColors.TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            HorizontalDivider(color = CoachColors.Border)

            // 6. About
            Text("About", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.Accent)
            StackedChoiceRow(
                title = "Open-source licenses (GPLv3)",
                subtitle = "Stockfish & ChessCoach 2.0 attribution",
                onClick = { vm.openLicensesDialog(true) }
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            containerColor = CoachColors.SurfaceElevated,
            shape = RoundedCornerShape(CoachDimens.RadiusLg),
            title = { Text("Import backup?", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    "Importing a valid backup replaces your saved games, progress, drill decks, and settings.",
                    fontSize = 13.sp,
                    color = CoachColors.TextSecondary,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showImportConfirm = false
                    onImportBackup()
                }) { Text("Choose file", color = CoachColors.Accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false }) { Text("Cancel", color = CoachColors.TextSecondary) }
            }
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
