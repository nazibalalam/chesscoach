package com.chesscoach.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LessonDetailDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.theme.CoachColors

@Composable
fun LearnScreen(vm: ChessCoachViewModel) {
    val lessons by vm.lessons.collectAsState()
    val active by vm.activeLesson.collectAsState()

    if (active != null) {
        LessonReader(lesson = active!!, vm = vm)
        return
    }

    val levelLabels = listOf("Beginner", "Intermediate", "Advanced")
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Curriculum", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                val doneCount = lessons.count { it.done }
                Text(
                    "$doneCount of ${lessons.size} lessons completed · tap any lesson to begin",
                    fontSize = 13.sp,
                    color = CoachColors.TextSecondary
                )
            }
        }
        for (lv in 0..2) {
            val group = lessons.filter { it.level == lv }
            if (group.isEmpty()) continue
            item {
                Text(
                    levelLabels[lv],
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CoachColors.Accent,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(group, key = { it.id }) { item ->
                Surface(
                    color = CoachColors.Surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable { vm.openLesson(item.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                            Text(item.blurb, fontSize = 12.sp, color = CoachColors.TextSecondary)
                            Text("${item.pageCount} pages", fontSize = 11.sp, color = CoachColors.TextMuted)
                        }
                        if (item.done) {
                            Icon(Icons.Default.CheckCircle, "Completed", tint = CoachColors.Accent)
                        }
                    }
                }
            }
        }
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
            if (it.length >= 4) ArrowDto(sqFromName(it.substring(0, 2)), sqFromName(it.substring(2, 4)), "#2f9e44") else null
        }
    }
    val marks = remember(page) { page.marks.map { sqFromName(it) }.filter { it >= 0 }.toSet() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::closeLesson) {
                Icon(Icons.Default.ArrowBack, "Back to lessons", tint = CoachColors.TextSecondary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(lesson.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text("Page ${pageIdx + 1} of ${lesson.pages.size} · ${page.title}", fontSize = 12.sp, color = CoachColors.TextSecondary)
            }
        }

        if (page.kind == "text") {
            ChessBoardCanvas(
                board = board,
                flipped = false,
                interactive = false,
                lastFrom = lastFrom,
                lastTo = lastTo,
                marks = marks,
                arrows = arrows,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
            )
            if (page.demo.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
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
                        colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
                    ) {
                        Text(if (demoStep >= page.demo.size) "Restart demo" else "Play the idea (${demoStep}/${page.demo.size})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(onClick = {
                        board = parseFenBoard(page.fen)
                        demoStep = 0
                        lastFrom = -1
                        lastTo = -1
                    }) { Text("Reset", fontSize = 12.sp) }
                }
            }
        }

        Surface(color = CoachColors.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(page.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                Text(simpleHtmlToAnnotated(page.body), fontSize = 14.sp, color = CoachColors.TextPrimary, lineHeight = 22.sp)

                if (page.kind == "practice") {
                    Button(
                        onClick = { vm.startPuzzleTheme(page.theme.ifEmpty { "any" }) },
                        colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
                    ) {
                        Text("Start ${page.count} practice puzzles", fontWeight = FontWeight.SemiBold)
                    }
                } else if (page.kind == "quiz") {
                    Button(
                        onClick = { vm.startQuiz(page.theme.ifEmpty { "mixed" }, page.count) },
                        colors = ButtonDefaults.buttonColors(containerColor = CoachColors.AccentBlue, contentColor = Color(0xFF101824))
                    ) {
                        Text("Start quiz", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        HorizontalDivider(color = CoachColors.Border)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton(
                onClick = { if (pageIdx > 0) pageIdx-- },
                enabled = pageIdx > 0
            ) { Text("Back") }
            Button(
                onClick = {
                    if (pageIdx + 1 < lesson.pages.size) pageIdx++
                    else {
                        vm.completeLesson(lesson.id)
                        vm.closeLesson()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
            ) {
                Text(if (pageIdx + 1 == lesson.pages.size) "Finish lesson" else "Next page", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
