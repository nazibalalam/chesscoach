package com.chesscoach.app.ui.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSectionHeader
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import java.text.DateFormat
import java.util.Date

private fun levelName(level: Int): String = when (level) {
    0 -> "Beginner"
    1 -> "Intermediate"
    else -> "Advanced"
}

@Composable
fun ProgressScreen(
    state: ProgressUiState,
    actions: ProgressActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val pr = state.progress
    val ownGames = remember(pr.games) { pr.games.filter { it.userColor >= 0 && it.accuracy > 0 } }
    val recentGames = remember(pr.games) { pr.games.takeLast(10).reversed() }
    val dateFmt = remember { DateFormat.getDateInstance(DateFormat.MEDIUM) }

    StudioScaffold(
        topBar = {
            StudioTopBar(
                title = "Progress",
                subtitle = "Accuracy trends & focus areas",
                onBack = actions::onBack,
                actions = {
                    StudioIconButton(
                        onClick = actions::onOpenSettings,
                        contentDescription = "Settings",
                        icon = Icons.Outlined.Settings,
                        modifier = Modifier.testTag("progress_settings_button"),
                    )
                },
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
                if (state.showLevelSuggestion) {
                    item(key = "level_suggestion") {
                        StudioCard(role = SurfaceRole.AccentSoft, padding = StudioMetrics.SpaceLg) {
                            Text(
                                "Ready for ${levelName(pr.suggestedLevel)} coaching?",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary,
                            )
                            Text(
                                "Your recent results suggest switching from ${levelName(state.currentLevel)} to ${levelName(pr.suggestedLevel)}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                            )
                            Row(
                                modifier = Modifier.padding(top = StudioMetrics.SpaceMd),
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                            ) {
                                StudioButton(
                                    label = "Switch",
                                    variant = StudioButtonVariant.Primary,
                                    compact = true,
                                    onClick = { actions.onAcceptSuggestedLevel(pr.suggestedLevel) },
                                )
                                StudioButton(
                                    label = "Not now",
                                    compact = true,
                                    onClick = { actions.onDismissSuggestedLevel(pr.suggestedLevel) },
                                )
                            }
                        }
                    }
                }

                // 1. Recommended next steps
                item(key = "recommendations") {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                        StudioSectionHeader(title = "RECOMMENDED NEXT STEPS")
                        if (pr.recommendations.isEmpty()) {
                            StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                                Text(
                                    "Play a game and review it to get tailored coaching suggestions.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textMuted,
                                )
                            }
                        } else {
                            StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                                pr.recommendations.forEachIndexed { idx, rec ->
                                    StudioListRow(
                                        title = rec.title,
                                        subtitle = rec.detail,
                                        leadingIcon = Icons.Outlined.AutoAwesome,
                                        badgeHighlighted = true,
                                        onClick = { actions.onHandleActionLink(rec.action, rec.arg) },
                                        modifier = Modifier.testTag("progress_rec_$idx"),
                                    )
                                    if (idx < pr.recommendations.lastIndex) {
                                        StudioDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Accuracy chart
                item(key = "accuracy_chart") {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                        StudioSectionHeader(
                            title = "ACCURACY TREND",
                            trailing = if (ownGames.isNotEmpty()) {
                                {
                                    StudioBadge(
                                        text = "Latest ${ownGames.last().accuracy.toInt()}%",
                                        highlighted = true,
                                    )
                                }
                            } else null,
                        )
                        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                            if (ownGames.size >= 2) {
                                AccuracyChartCanvas(
                                    values = ownGames.map { it.accuracy.toFloat() },
                                    accentColor = c.accent,
                                    gridColor = c.border,
                                    pointFill = c.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(128.dp),
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = StudioMetrics.SpaceXs),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "${ownGames.size} reviewed games",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.textMuted,
                                    )
                                    val minAcc = ownGames.minOf { it.accuracy }.toInt()
                                    val maxAcc = ownGames.maxOf { it.accuracy }.toInt()
                                    Text(
                                        "Range $minAcc%–$maxAcc%",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = c.textSecondary,
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ShowChart,
                                        contentDescription = null,
                                        tint = c.textMuted,
                                    )
                                    Text(
                                        "Review at least 2 of your own games to see your accuracy trend.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textMuted,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Recurring weaknesses
                item(key = "weaknesses") {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                        StudioSectionHeader(title = "RECURRING WEAKNESSES")
                        if (pr.weaknesses.isEmpty()) {
                            StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                                Text(
                                    "No recurring mistakes recorded yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textMuted,
                                )
                            }
                        } else {
                            StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                                pr.weaknesses.forEachIndexed { idx, w ->
                                    StudioListRow(
                                        title = w.title,
                                        subtitle = w.advice,
                                        leadingIcon = Icons.Outlined.WarningAmber,
                                        badge = "${w.count}x",
                                        badgeHighlighted = false,
                                        onClick = { actions.onStartPuzzleTheme(w.puzzleTheme) },
                                        modifier = Modifier.testTag("progress_weakness_$idx"),
                                    )
                                    if (idx < pr.weaknesses.lastIndex) {
                                        StudioDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Totals
                item(key = "totals") {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                        StudioSectionHeader(title = "TOTALS")
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            StatTile("Puzzle rating", "${pr.puzzleRating}", Modifier.weight(1f), highlighted = true)
                            StatTile("Best streak", "${pr.bestStreak}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            StatTile("Lessons done", "${pr.lessonsDone}/${pr.lessonsTotal}", Modifier.weight(1f))
                            StatTile("Puzzles solved", "${pr.puzzlesSolved}/${pr.puzzlesTotal}", Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            StatTile("Games reviewed", "${pr.playerGames}", Modifier.weight(1f))
                            StatTile(
                                "Avg accuracy (5)",
                                if (pr.avgAccuracy5 >= 0) "${pr.avgAccuracy5.toInt()}%" else "—",
                                Modifier.weight(1f),
                                highlighted = pr.avgAccuracy5 >= 75,
                            )
                        }
                    }
                }

                // 5. Recent games
                item(key = "recent_games") {
                    Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                        StudioSectionHeader(title = "RECENT GAMES")
                        if (recentGames.isEmpty()) {
                            StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.Outlined.History,
                                        contentDescription = null,
                                        tint = c.textMuted,
                                    )
                                    Text(
                                        "No reviewed games yet.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textMuted,
                                    )
                                }
                            }
                        } else {
                            StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                                recentGames.forEachIndexed { idx, g ->
                                    val dateStr = if (g.ts > 0) dateFmt.format(Date(g.ts * 1000L)) else ""
                                    val subtitle = listOfNotNull(
                                        g.opening.takeIf { it.isNotBlank() },
                                        dateStr.takeIf { it.isNotBlank() },
                                    ).joinToString(" · ")
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = StudioMetrics.SpaceLg, vertical = StudioMetrics.SpaceMd),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f).padding(end = StudioMetrics.SpaceSm),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                "${g.white.ifBlank { "White" }} vs ${g.black.ifBlank { "Black" }}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (subtitle.isNotBlank()) {
                                                Text(
                                                    subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.textMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            if (g.accuracy > 0) {
                                                StudioBadge(text = "${g.accuracy.toInt()}%", highlighted = true)
                                            }
                                            StudioBadge(text = g.result.ifBlank { "*" })
                                        }
                                    }
                                    if (idx < recentGames.lastIndex) {
                                        StudioDivider()
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val c = LocalThemeSpec.current.colors
    StudioCard(
        role = if (highlighted) SurfaceRole.AccentSoft else SurfaceRole.Surface,
        padding = StudioMetrics.SpaceMd,
        modifier = modifier,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Bold,
            ),
            color = if (highlighted) c.accent else c.textPrimary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AccuracyChartCanvas(
    values: List<Float>,
    accentColor: Color,
    gridColor: Color,
    pointFill: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.padding(vertical = StudioMetrics.SpaceXs)) {
        val h = size.height
        val w = size.width
        val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()), 0f)
        val gridStroke = 1.dp.toPx()
        // Subtle 25% / 50% / 75% guide lines
        for (frac in listOf(0.25f, 0.5f, 0.75f)) {
            drawLine(
                color = gridColor.copy(alpha = 0.65f),
                start = Offset(0f, h * frac),
                end = Offset(w, h * frac),
                strokeWidth = gridStroke,
                pathEffect = dash,
            )
        }
        val pts = values.mapIndexed { i, v ->
            val x = if (values.size == 1) w / 2f else i.toFloat() / (values.size - 1) * w
            val y = h - (v / 100f).coerceIn(0f, 1f) * h
            Offset(x, y)
        }
        val linePath = Path().apply {
            pts.forEachIndexed { i, p ->
                if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
            }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(pts.last().x, h)
            lineTo(pts.first().x, h)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.24f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val outerR = 4.dp.toPx()
        val innerR = 2.5.dp.toPx()
        pts.forEach { p ->
            drawCircle(color = pointFill, radius = outerR, center = p)
            drawCircle(color = accentColor, radius = innerR, center = p)
        }
    }
}
