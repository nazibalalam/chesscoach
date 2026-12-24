package com.chesscoach.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import kotlin.math.min

@Composable
fun LearnScreen(vm: ChessCoachViewModel) {
    val lessons by vm.lessons.collectAsState()
    val active by vm.activeLesson.collectAsState()

    if (active != null) {
        LessonReader(lesson = active!!, vm = vm)
        return
    }

    val levelLabels = listOf("Beginner", "Intermediate", "Advanced")
    val doneCount = lessons.count { it.done }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.ScreenBackground),
        contentPadding = PaddingValues(horizontal = CoachDimens.SpaceMd, vertical = CoachDimens.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(CoachDimens.SpaceMd)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Curriculum",
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextPrimary
                    )
                    Text(
                        "$doneCount/${lessons.size} done",
                        style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = CoachColors.Accent
                    )
                }
                LinearProgressIndicator(
                    progress = { if (lessons.isNotEmpty()) doneCount.toFloat() / lessons.size else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = CoachColors.Accent,
                    trackColor = CoachColors.SurfaceElevated
                )
            }
        }

        for (lv in 0..2) {
            val group = lessons.filter { it.level == lv }
            if (group.isEmpty()) continue
            item(key = "level-$lv") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        levelLabels[lv],
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        color = CoachColors.Surface,
                        shape = RoundedCornerShape(CoachDimens.RadiusMd),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusMd))
                    ) {
                        Column {
                            group.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { vm.openLesson(item.id) }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            item.title,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CoachColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            item.blurb,
                                            fontSize = 12.sp,
                                            color = CoachColors.TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${item.pageCount} pages",
                                            fontSize = 11.sp,
                                            color = CoachColors.TextMuted
                                        )
                                    }
                                    if (item.done) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Completed",
                                            tint = CoachColors.Accent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = null,
                                            tint = CoachColors.TextMuted,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                if (idx < group.lastIndex) {
                                    HorizontalDivider(
                                        color = CoachColors.Border,
                                        modifier = Modifier.padding(start = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun LessonReader(lesson: LessonDetailDto, vm: ChessCoachViewModel) {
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.ScreenBackground)
    ) {
        val maxBoardSide = min(maxWidth.value - 24f, maxHeight.value * 0.44f).coerceAtLeast(180f).dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Compact reader header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Surface)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = vm::closeLesson, modifier = Modifier.size(40.dp)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to lessons",
                        tint = CoachColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        lesson.title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Page ${pageIdx + 1} of ${lesson.pages.size} · ${page.title}",
                        fontSize = 12.sp,
                        color = CoachColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            LinearProgressIndicator(
                progress = { if (lesson.pages.isNotEmpty()) (pageIdx + 1).toFloat() / lesson.pages.size else 0f },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = CoachColors.Accent,
                trackColor = CoachColors.Border
            )

            // Pinned board diagram (never scrolls away while reading!)
            if (showBoard) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChessBoardCanvas(
                        board = board,
                        flipped = false,
                        interactive = false,
                        lastFrom = lastFrom,
                        lastTo = lastTo,
                        marks = marks,
                        arrows = arrows,
                        modifier = Modifier
                            .width(maxBoardSide)
                            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                    )
                    if (page.demo.isNotEmpty()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompactActionButton(
                                label = if (demoStep >= page.demo.size) "Restart demo" else "Play idea (${demoStep}/${page.demo.size})",
                                primary = true,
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
                                }
                            )
                            CompactActionButton(
                                label = "Reset",
                                onClick = {
                                    board = parseFenBoard(page.fen)
                                    demoStep = 0
                                    lastFrom = -1
                                    lastTo = -1
                                }
                            )
                        }
                    }
                }
                HorizontalDivider(color = CoachColors.Border)
            }

            // Scrollable lesson prose
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CoachDimens.SpaceLg, vertical = CoachDimens.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    page.title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoachColors.TextPrimary
                )
                Text(
                    simpleHtmlToAnnotated(page.body),
                    fontSize = 14.sp,
                    color = CoachColors.TextPrimary,
                    lineHeight = 22.sp
                )
                if (page.kind == "practice") {
                    CompactActionButton(
                        label = "Start ${page.count} practice puzzles",
                        primary = true,
                        onClick = { vm.startPuzzleTheme(page.theme.ifEmpty { "any" }) }
                    )
                } else if (page.kind == "quiz") {
                    CompactActionButton(
                        label = "Start quiz",
                        primary = true,
                        onClick = { vm.startQuiz(page.theme.ifEmpty { "mixed" }, page.count) }
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            // Pinned navigation footer
            HorizontalDivider(color = CoachColors.Border)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CoachColors.Surface)
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactActionButton(
                    label = "Back",
                    enabled = pageIdx > 0,
                    onClick = { if (pageIdx > 0) pageIdx-- }
                )
                Text(
                    "${pageIdx + 1} / ${lesson.pages.size}",
                    style = TabularMono.copy(fontSize = 12.sp),
                    color = CoachColors.TextMuted
                )
                CompactActionButton(
                    label = if (pageIdx + 1 == lesson.pages.size) "Finish lesson" else "Next page",
                    primary = true,
                    onClick = {
                        if (pageIdx + 1 < lesson.pages.size) pageIdx++
                        else {
                            vm.completeLesson(lesson.id)
                            vm.closeLesson()
                        }
                    }
                )
            }
        }
    }
}
