package com.chesscoach.app.ui.train

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Quiz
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.QuizQuestionDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

@Composable
fun QuizPanel(
    state: TrainUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val questions = state.quizQuestions

    var kind by remember { mutableStateOf("mixed") }
    var idx by remember(questions) { mutableIntStateOf(0) }
    var chosen by remember(questions, idx) { mutableIntStateOf(-1) }
    var score by remember(questions) { mutableIntStateOf(0) }
    var finished by remember(questions) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (questions.isEmpty()) actions.onStartQuiz("mixed", 6)
    }

    val q = questions.getOrNull(idx)

    Column(modifier = Modifier.fillMaxSize()) {
        // Quiz header + mode selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (questions.isNotEmpty() && !finished) "Question ${idx + 1} of ${questions.size}" else "Chess Quiz",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textSecondary,
                )
                if (questions.isNotEmpty()) {
                    StudioBadge(text = "Score $score/${questions.size}", highlighted = true)
                }
            }
            StudioSegmentedControl(
                items = listOf(
                    "mixed" to "Mixed",
                    "concepts" to "Concepts",
                    "positions" to "Positions",
                ),
                selected = kind,
                onSelect = { next ->
                    kind = next
                    actions.onStartQuiz(next, 6)
                },
            )
            if (questions.isNotEmpty() && !finished) {
                LinearProgressIndicator(
                    progress = { (idx + if (chosen >= 0) 1 else 0).toFloat() / questions.size },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(spec.shapes.sm)),
                    color = c.accent,
                    trackColor = c.surfaceHigh,
                )
            }
        }

        if (finished && questions.isNotEmpty()) {
            val pct = (score * 100) / questions.size
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(StudioMetrics.SpaceLg),
                contentAlignment = Alignment.Center,
            ) {
                StudioCard(
                    role = SurfaceRole.Surface,
                    padding = StudioMetrics.SpaceXl,
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            "Quiz complete",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.textPrimary,
                            textAlign = TextAlign.Center,
                        )
                        StudioBadge(text = "$score / ${questions.size} · $pct%", highlighted = true)
                        Text(
                            when {
                                pct >= 85 -> "Sharp work — your tactical and positional instincts are clicking."
                                pct >= 60 -> "Solid round. Review any missed concepts to lock them in."
                                else -> "Good warm-up. Try opening the linked lessons after missed questions."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(StudioMetrics.SpaceXs))
                        StudioButton(
                            label = "Start another quiz",
                            variant = StudioButtonVariant.Primary,
                            modifier = Modifier.testTag("quiz_restart_button"),
                            onClick = { actions.onStartQuiz(kind, 6) },
                        )
                    }
                }
            }
            return@Column
        }

        if (q == null) {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                StudioEmptyState(
                    icon = Icons.Outlined.Quiz,
                    title = "Preparing quiz",
                    description = "Pick a category above to start a quick 6-question check.",
                    actionLabel = "Start quiz",
                    onAction = { actions.onStartQuiz(kind, 6) },
                )
            }
            return@Column
        }

        if (q.fen.isNotEmpty()) {
            StudioBoardStage(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                portraitBoardFraction = 0.44f,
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
                            board = parseFenBoard(q.fen),
                            flipped = false,
                            interactive = false,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                },
                panel = {
                    QuizQuestionBody(
                        question = q,
                        chosen = chosen,
                        isLast = idx + 1 >= questions.size,
                        onChoose = { optIdx ->
                            chosen = optIdx
                            if (optIdx == q.correct) score++
                        },
                        onOpenLesson = actions::onOpenLesson,
                        onNext = {
                            if (idx + 1 < questions.size) idx++
                            else {
                                finished = true
                                actions.onRecordQuizResult(kind, score, questions.size)
                            }
                        },
                    )
                },
            )
        } else {
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(modifier = Modifier.widthIn(max = 620.dp).fillMaxSize()) {
                    QuizQuestionBody(
                        question = q,
                        chosen = chosen,
                        isLast = idx + 1 >= questions.size,
                        onChoose = { optIdx ->
                            chosen = optIdx
                            if (optIdx == q.correct) score++
                        },
                        onOpenLesson = actions::onOpenLesson,
                        onNext = {
                            if (idx + 1 < questions.size) idx++
                            else {
                                finished = true
                                actions.onRecordQuizResult(kind, score, questions.size)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun QuizQuestionBody(
    question: QuizQuestionDto,
    chosen: Int,
    isLast: Boolean,
    onChoose: (Int) -> Unit,
    onOpenLesson: (String) -> Unit,
    onNext: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val answered = chosen >= 0

    Column(modifier = Modifier.fillMaxSize()) {
        StudioDivider()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceMd),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            if (question.topic.isNotEmpty()) {
                StudioBadge(text = question.topic)
            }
            Text(
                question.prompt,
                style = MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
            )

            question.options.forEachIndexed { optIdx, optText ->
                val (role, borderColor, fg) = when {
                    !answered -> Triple(SurfaceRole.Surface, c.border, c.textPrimary)
                    optIdx == question.correct -> Triple(SurfaceRole.AccentSoft, c.accent, c.accent)
                    optIdx == chosen -> Triple(SurfaceRole.Raised, c.danger, c.danger)
                    else -> Triple(SurfaceRole.Surface, c.border.copy(alpha = 0.6f), c.textMuted)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = StudioMetrics.MinTouchTarget)
                        .studioSurface(
                            role = role,
                            shape = RoundedCornerShape(spec.shapes.md),
                            borderWidth = StudioMetrics.Hairline,
                            overrideBaseColor = if (answered && optIdx == chosen && optIdx != question.correct) c.dangerSoft else null,
                            overrideBorderColor = borderColor,
                        )
                        .clickable(enabled = !answered) { onChoose(optIdx) }
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceMd)
                        .testTag("quiz_option_$optIdx"),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        optText,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (answered && (optIdx == question.correct || optIdx == chosen)) {
                                FontWeight.SemiBold
                            } else FontWeight.Normal,
                        ),
                        color = fg,
                    )
                }
            }

            if (answered && question.explain.isNotEmpty()) {
                StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
                    Text(
                        question.explain,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }
        }

        if (answered) {
            StudioDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp)
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (question.lesson.isNotEmpty()) {
                    StudioButton(
                        label = "Open lesson",
                        compact = true,
                        onClick = { onOpenLesson(question.lesson) },
                    )
                } else {
                    Spacer(Modifier.size(1.dp))
                }
                StudioButton(
                    label = if (isLast) "Finish quiz" else "Next question",
                    variant = StudioButtonVariant.Primary,
                    compact = true,
                    modifier = Modifier.testTag("quiz_next_button"),
                    onClick = onNext,
                )
            }
        }
    }
}
