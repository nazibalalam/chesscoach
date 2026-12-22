package com.chesscoach.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.TabularMono

@Composable
fun QuizScreen(vm: ChessCoachViewModel) {
    val questions by vm.quizQuestions.collectAsState()
    var kind by remember { mutableStateOf("mixed") }
    var idx by remember(questions) { mutableIntStateOf(0) }
    var chosen by remember(questions, idx) { mutableIntStateOf(-1) }
    var score by remember(questions) { mutableIntStateOf(0) }
    var finished by remember(questions) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (questions.isEmpty()) vm.startQuiz("mixed", 6, switchToTab = false)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Quiz", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
            if (questions.isNotEmpty()) {
                Text(
                    "Score $score / ${questions.size}",
                    style = TabularMono.copy(fontSize = 13.sp),
                    color = CoachColors.Accent
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("mixed" to "Mixed", "concepts" to "Concepts", "positions" to "Positions").forEach { (id, label) ->
                if (kind == id) {
                    Button(
                        onClick = { kind = id; vm.startQuiz(id, 6, false) },
                        colors = ButtonDefaults.buttonColors(containerColor = CoachColors.AccentSoft, contentColor = CoachColors.Accent)
                    ) { Text(label, fontSize = 12.sp) }
                } else {
                    OutlinedButton(onClick = { kind = id; vm.startQuiz(id, 6, false) }) { Text(label, fontSize = 12.sp) }
                }
            }
        }

        if (finished && questions.isNotEmpty()) {
            Surface(color = CoachColors.Surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quiz complete", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                    Text("You scored $score out of ${questions.size}.", fontSize = 15.sp, color = CoachColors.Accent)
                    Button(
                        onClick = { vm.startQuiz(kind, 6, false) },
                        colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
                    ) { Text("Start another quiz", fontWeight = FontWeight.SemiBold) }
                }
            }
            return@Column
        }

        val q = questions.getOrNull(idx)
        if (q != null) {
            if (q.fen.isNotEmpty()) {
                ChessBoardCanvas(
                    board = parseFenBoard(q.fen),
                    flipped = false,
                    interactive = false,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp))
                )
            }
            Surface(color = CoachColors.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Question ${idx + 1} of ${questions.size} · ${q.topic}", fontSize = 12.sp, color = CoachColors.TextMuted)
                    Text(q.prompt, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
                    q.options.forEachIndexed { optIdx, optText ->
                        val answered = chosen >= 0
                        val bg = when {
                            !answered -> CoachColors.SurfaceElevated
                            optIdx == q.correct -> CoachColors.AccentSoft
                            optIdx == chosen -> Color(0xFF442422)
                            else -> CoachColors.SurfaceElevated
                        }
                        val fg = when {
                            !answered -> CoachColors.TextPrimary
                            optIdx == q.correct -> CoachColors.Accent
                            optIdx == chosen -> CoachColors.Danger
                            else -> CoachColors.TextSecondary
                        }
                        Surface(
                            color = bg,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = {
                                    if (chosen < 0) {
                                        chosen = optIdx
                                        if (optIdx == q.correct) score++
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(optText, color = fg, fontSize = 14.sp, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    if (chosen >= 0) {
                        Text(q.explain, fontSize = 13.sp, color = CoachColors.TextSecondary)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            if (q.lesson.isNotEmpty()) {
                                TextButton(onClick = { vm.openLesson(q.lesson) }) {
                                    Text("Open lesson", color = CoachColors.AccentBlue, fontSize = 12.sp)
                                }
                            } else Spacer(Modifier.height(1.dp))
                            Button(
                                onClick = {
                                    if (idx + 1 < questions.size) idx++
                                    else {
                                        finished = true
                                        vm.recordQuizResult(kind, score, questions.size)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
                            ) {
                                Text(if (idx + 1 < questions.size) "Next" else "Finish", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}
