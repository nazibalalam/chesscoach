package com.chesscoach.app.ui.learn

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSectionHeader
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

@Composable
fun LearnScreen(
    state: LearnUiState,
    actions: LearnActions,
) {
    val active = state.activeLesson
    if (active != null) {
        LessonReaderScreen(lesson = active, actions = actions)
        return
    }

    val spec = LocalThemeSpec.current
    val c = spec.colors
    val levelLabels = listOf("BEGINNER", "INTERMEDIATE", "ADVANCED")
    val lessons = state.lessons
    val doneCount = state.completedCount

    StudioScaffold(
        topBar = {
            StudioTopBar(
                title = "Learn",
                subtitle = if (lessons.isNotEmpty()) "$doneCount of ${lessons.size} completed" else "Guided curriculum",
                onBack = actions::onBack,
                actions = {
                    StudioIconButton(
                        onClick = actions::onOpenSettings,
                        contentDescription = "Settings",
                        icon = Icons.Outlined.Settings,
                        modifier = Modifier.testTag("learn_settings_button"),
                    )
                },
            )
        },
    ) {
        if (lessons.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                StudioEmptyState(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = "No lessons available",
                    description = "Curriculum content will appear here once loaded.",
                )
            }
            return@StudioScaffold
        }

        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            ) {
                item(key = "progress_summary") {
                    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Curriculum progress", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                            StudioBadge(text = "$doneCount / ${lessons.size}", highlighted = true)
                        }
                        Spacer(Modifier.height(StudioMetrics.SpaceSm))
                        LinearProgressIndicator(
                            progress = { doneCount.toFloat() / lessons.size.coerceAtLeast(1) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(spec.shapes.sm)),
                            color = c.accent,
                            trackColor = c.surfaceHigh,
                        )
                    }
                }

                for (lv in 0..2) {
                    val group = lessons.filter { it.level == lv }
                    if (group.isEmpty()) continue
                    item(key = "level_$lv") {
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                            StudioSectionHeader(title = levelLabels[lv])
                            StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                                group.forEachIndexed { idx, item ->
                                    StudioListRow(
                                        title = item.title,
                                        subtitle = "${item.pageCount} pages · ${item.blurb}",
                                        badgeHighlighted = item.done,
                                        trailing = {
                                            if (item.done) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Completed",
                                                    tint = c.accent,
                                                    modifier = Modifier.size(StudioMetrics.IconMd),
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.ChevronRight,
                                                    contentDescription = null,
                                                    tint = c.textMuted,
                                                    modifier = Modifier.size(StudioMetrics.IconMd),
                                                )
                                            }
                                        },
                                        onClick = { actions.onOpenLesson(item.id) },
                                        modifier = Modifier.testTag("lesson_row_${item.id}"),
                                    )
                                    if (idx < group.lastIndex) {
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
private fun LessonReaderScreen(
    lesson: LessonDetailDto,
    actions: LearnActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    var pageIdx by remember(lesson.id) { mutableIntStateOf(0) }
    val page = lesson.pages.getOrNull(pageIdx) ?: return
    var board by remember(lesson.id, pageIdx) { mutableStateOf(parseFenBoard(page.fen)) }
    var demoStep by remember(lesson.id, pageIdx) { mutableIntStateOf(0) }
    var lastFrom by remember(lesson.id, pageIdx) { mutableIntStateOf(-1) }
    var lastTo by remember(lesson.id, pageIdx) { mutableIntStateOf(-1) }

    LaunchedEffect(lesson.id, pageIdx) {
        board = parseFenBoard(page.fen)
        demoStep = 0
        lastFrom = -1
        lastTo = -1
    }

    val arrows = remember(page, demoStep) {
        if (demoStep > 0) emptyList()
        else page.arrows.mapNotNull {
            if (it.length >= 4) ArrowDto(sqFromName(it.substring(0, 2)), sqFromName(it.substring(2, 4)), "#4FB864") else null
        }
    }
    val marks = remember(page) { page.marks.map { sqFromName(it) }.filter { it >= 0 }.toSet() }
    val showBoard = page.kind == "text" && page.fen.isNotBlank()

    StudioScaffold(
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                StudioTopBar(
                    title = lesson.title,
                    subtitle = "Page ${pageIdx + 1} of ${lesson.pages.size} · ${page.title}",
                    onBack = actions::onCloseLesson,
                    backTestTag = "lesson_back_button",
                    showDivider = false,
                )
                LinearProgressIndicator(
                    progress = { (pageIdx + 1).toFloat() / lesson.pages.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = c.accent,
                    trackColor = c.border,
                )
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp),
            ) {
                StudioDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioButton(
                        label = "Back",
                        enabled = pageIdx > 0,
                        compact = true,
                        modifier = Modifier.testTag("lesson_prev_button"),
                        onClick = { if (pageIdx > 0) pageIdx-- },
                    )
                    StudioBadge(text = "${pageIdx + 1} / ${lesson.pages.size}")
                    StudioButton(
                        label = if (pageIdx + 1 == lesson.pages.size) "Finish" else "Next page",
                        variant = StudioButtonVariant.Primary,
                        compact = true,
                        modifier = Modifier.testTag("lesson_next_button"),
                        onClick = {
                            if (pageIdx + 1 < lesson.pages.size) pageIdx++
                            else {
                                actions.onCompleteLesson(lesson.id)
                                actions.onCloseLesson()
                            }
                        },
                    )
                }
            }
        },
    ) {
        if (showBoard) {
            StudioBoardStage(
                modifier = Modifier.fillMaxSize(),
                portraitBoardFraction = 0.46f,
                board = { boardSide ->
                    Box(
                        modifier = Modifier
                            .size(boardSide)
                            .studioSurface(
                                role = SurfaceRole.Inset,
                                shape = RoundedCornerShape(spec.shapes.sm),
                                borderWidth = StudioMetrics.Hairline,
                            ),
                    ) {
                        ChessBoardCanvas(
                            board = board,
                            flipped = false,
                            interactive = false,
                            lastFrom = lastFrom,
                            lastTo = lastTo,
                            marks = marks,
                            arrows = arrows,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                },
                toolbar = if (page.demo.isNotEmpty()) {
                    {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                                StudioButton(
                                    label = if (demoStep >= page.demo.size) "Restart demo" else "Play idea ($demoStep/${page.demo.size})",
                                    variant = StudioButtonVariant.Primary,
                                    compact = true,
                                    modifier = Modifier.testTag("lesson_demo_play_button"),
                                    onClick = {
                                        if (demoStep >= page.demo.size) {
                                            board = parseFenBoard(page.fen)
                                            demoStep = 0
                                            lastFrom = -1
                                            lastTo = -1
                                        } else {
                                            val uci = page.demo[demoStep]
                                            lastFrom = sqFromName(uci.substring(0, 2))
                                            lastTo = sqFromName(uci.substring(2, 4))
                                            board = applyUciToBoard(board, uci)
                                            demoStep++
                                        }
                                    },
                                )
                                StudioButton(
                                    label = "Reset",
                                    compact = true,
                                    onClick = {
                                        board = parseFenBoard(page.fen)
                                        demoStep = 0
                                        lastFrom = -1
                                        lastTo = -1
                                    },
                                )
                            }
                        }
                    }
                } else null,
                panel = {
                    LessonProseColumn(
                        title = page.title,
                        body = page.body,
                        kind = page.kind,
                        theme = page.theme,
                        count = page.count,
                        actions = actions,
                    )
                },
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxSize()) {
                    LessonProseColumn(
                        title = page.title,
                        body = page.body,
                        kind = page.kind,
                        theme = page.theme,
                        count = page.count,
                        actions = actions,
                    )
                }
            }
        }
    }
}

@Composable
private fun LessonProseColumn(
    title: String,
    body: String,
    kind: String,
    theme: String,
    count: Int,
    actions: LearnActions,
) {
    val c = LocalThemeSpec.current.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceLg, vertical = StudioMetrics.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            color = c.textPrimary,
        )
        Text(
            simpleHtmlToAnnotated(body),
            style = MaterialTheme.typography.bodyMedium,
            color = c.textPrimary,
        )
        if (kind == "practice") {
            StudioButton(
                label = "Start $count practice puzzles",
                variant = StudioButtonVariant.Primary,
                onClick = { actions.onStartPracticePuzzles(theme) },
            )
        } else if (kind == "quiz") {
            StudioButton(
                label = "Start quiz",
                variant = StudioButtonVariant.Primary,
                onClick = { actions.onStartLessonQuiz(theme, count) },
            )
        }
        Spacer(Modifier.height(StudioMetrics.SpaceSm))
    }
}
