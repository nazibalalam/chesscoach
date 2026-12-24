package com.chesscoach.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.CompactActionButton
import com.chesscoach.app.ui.components.SegmentedControl
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import kotlin.math.min

@Composable
fun QuizScreen(vm: ChessCoachViewModel) {
    QuizContent(vm = vm)
}

@Composable
fun QuizContent(vm: ChessCoachViewModel) {
    val questions by vm.quizQuestions.collectAsState()
    var kind by remember { mutableStateOf("mixed") }
    var idx by remember(questions) { mutableIntStateOf(0) }
    var chosen by remember(questions, idx) { mutableIntStateOf(-1) }
    var score by remember(questions) { mutableIntStateOf(0) }
    var finished by remember(questions) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (questions.isEmpty()) vm.startQuiz("mixed", 6, switchToTab = false)
    }

    val q = questions.getOrNull(idx)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CoachColors.ScreenBackground)
    ) {
        val maxBoardSide = min(maxWidth.value - 24f, maxHeight.value * 0.42f).coerceAtLeast(160f).dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Filter & score strip
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CoachDimens.SpaceMd, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (questions.isNotEmpty() && !finished) "Question ${idx + 1} of ${questions.size}" else "Chess Quiz",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextSecondary
                    )
                    if (questions.isNotEmpty()) {
                        Text(
                            "Score $score/${questions.size}",
                            style = TabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                            color = CoachColors.Accent
                        )
                    }
                }
                SegmentedControl(
                    items = listOf(
                        "mixed" to "Mixed",
                        "concepts" to "Concepts",
                        "positions" to "Positions",
                    ),
                    selected = kind,
                    onSelect = { next ->
                        kind = next
                        vm.startQuiz(next, 6, switchToTab = false)
                    }
                )
            }

            if (finished && questions.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(CoachDimens.SpaceLg),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Quiz complete", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "You scored $score out of ${questions.size}",
                        style = TabularMono.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                        color = CoachColors.Accent
                    )
                    Spacer(Modifier.height(16.dp))
                    CompactActionButton(
                        label = "Start another quiz",
                        primary = true,
                        onClick = { vm.startQuiz(kind, 6, switchToTab = false) }
                    )
                }
                return@Column
            }

            // Pinned diagram board when question includes a position
            if (q != null && q.fen.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    ChessBoardCanvas(
                        board = parseFenBoard(q.fen),
                        flipped = false,
                        interactive = false,
                        modifier = Modifier
                            .width(maxBoardSide)
                            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
                            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
                    )
                }
            }

            HorizontalDivider(color = CoachColors.Border)

            if (q != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = CoachDimens.SpaceMd, vertical = CoachDimens.SpaceMd),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (q.topic.isNotEmpty()) {
                        Text(q.topic, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextMuted)
                    }
                    Text(
                        q.prompt,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoachColors.TextPrimary,
                        lineHeight = 22.sp
                    )

                    q.options.forEachIndexed { optIdx, optText ->
                        val answered = chosen >= 0
                        val bg = when {
                            !answered -> CoachColors.Surface
                            optIdx == q.correct -> CoachColors.AccentSoft
                            optIdx == chosen -> CoachColors.DangerSoft
                            else -> CoachColors.Surface
                        }
                        val borderCol = when {
                            !answered -> CoachColors.Border
                            optIdx == q.correct -> CoachColors.Accent
                            optIdx == chosen -> CoachColors.Danger
                            else -> CoachColors.Border
                        }
                        val fg = when {
                            !answered -> CoachColors.TextPrimary
                            optIdx == q.correct -> CoachColors.Accent
                            optIdx == chosen -> CoachColors.Danger
                            else -> CoachColors.TextSecondary
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                                .background(bg)
                                .border(1.dp, borderCol, RoundedCornerShape(CoachDimens.RadiusMd))
                                .clickable(enabled = !answered) {
                                    chosen = optIdx
                                    if (optIdx == q.correct) score++
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(optText, color = fg, fontSize = 14.sp, lineHeight = 20.sp)
                        }
                    }

                    if (chosen >= 0 && q.explain.isNotEmpty()) {
                        Text(
                            q.explain,
                            fontSize = 13.sp,
                            color = CoachColors.TextSecondary,
                            lineHeight = 19.sp,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                }

                if (chosen >= 0) {
                    HorizontalDivider(color = CoachColors.Border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CoachColors.Surface)
                            .padding(horizontal = CoachDimens.SpaceMd, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (q.lesson.isNotEmpty()) {
                            CompactActionButton(
                                label = "Open lesson",
                                onClick = { vm.openLesson(q.lesson) }
                            )
                        } else {
                            Spacer(Modifier.height(1.dp))
                        }
                        CompactActionButton(
                            label = if (idx + 1 < questions.size) "Next question" else "Finish quiz",
                            primary = true,
                            onClick = {
                                if (idx + 1 < questions.size) idx++
                                else {
                                    finished = true
                                    vm.recordQuizResult(kind, score, questions.size)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
