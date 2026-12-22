package com.chesscoach.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.ChessCoachViewModel
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.theme.CoachColors

@Composable
fun AskScreen(vm: ChessCoachViewModel) {
    val history by vm.askHistory.collectAsState()
    val loading by vm.askLoading.collectAsState()
    var input by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "What should I play here?",
        "What is my opponent threatening?",
        "Why was my last move bad?",
        "What's the plan?",
        "What is a fork?",
        "What should I work on?"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Ask the Coach", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = CoachColors.TextPrimary)
        Text("Answers come from the active board position, Stockfish, and your game history.", fontSize = 12.sp, color = CoachColors.TextSecondary)

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickPrompts.forEach { p ->
                OutlinedButton(onClick = { vm.askCoach(p) }) {
                    Text(p, fontSize = 12.sp)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (history.isEmpty()) {
                item {
                    Surface(color = CoachColors.Surface, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Try asking about the current position, a candidate move (like \"Is Nf3 good?\"), tactics, openings, definitions, or your recurring weaknesses.",
                            fontSize = 14.sp,
                            color = CoachColors.TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            items(history) { item ->
                Surface(
                    color = if (item.isUser) CoachColors.SurfaceElevated else CoachColors.Surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (item.isUser) "You" else "Coach",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.isUser) CoachColors.AccentBlue else CoachColors.Accent
                        )
                        if (item.isUser) {
                            Text(item.text, fontSize = 14.sp, color = CoachColors.TextPrimary)
                        } else {
                            Text(simpleHtmlToAnnotated(item.text), fontSize = 14.sp, color = CoachColors.TextPrimary, lineHeight = 20.sp)
                            if (item.action.isNotEmpty()) {
                                val label = when (item.action) {
                                    "lesson" -> "Open matching lesson"
                                    "puzzles" -> "Practice matching puzzles"
                                    "quiz" -> "Start quiz"
                                    else -> "Open"
                                }
                                TextButton(onClick = { vm.handleActionLink(item.action, item.arg) }) {
                                    Text(label, color = CoachColors.AccentBlue, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.height(18.dp), color = CoachColors.Accent, strokeWidth = 2.dp)
                        Text("Thinking…", fontSize = 13.sp, color = CoachColors.TextSecondary)
                    }
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask a chess question…", fontSize = 13.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    val q = input
                    input = ""
                    vm.askCoach(q)
                },
                enabled = input.isNotBlank() && !loading,
                colors = ButtonDefaults.buttonColors(containerColor = CoachColors.Accent, contentColor = Color(0xFF141C0F))
            ) {
                Text("Ask", fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}
