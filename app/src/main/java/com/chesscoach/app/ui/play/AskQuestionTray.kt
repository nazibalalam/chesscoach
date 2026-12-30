package com.chesscoach.app.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics

internal val AskQuestionCategories: List<Pair<String, List<String>>> = listOf(
    "This Move" to listOf(
        "Explain my last move",
        "Why wasn't it best?",
        "Better move here?",
    ),
    "Position" to listOf(
        "Top 3 moves",
        "What's the threat?",
        "Best plan",
        "Position evaluation",
        "Tactical scan",
        "Opening check",
    ),
    "Concepts" to listOf(
        "Opening principles",
        "Middlegame thinking",
        "Endgame principles",
        "How do I think?",
        "How to avoid blunders",
        "How to calculate",
        "Converting an advantage",
        "Castling",
        "En passant",
        "Stalemate",
        "Piece values",
        "Time management",
    ),
    "Training" to listOf(
        "How do I improve?",
        "Give me a puzzle",
        "Help",
    ),
)

/** Categorized scrollable fixed-question bubble tray anchored above the system navigation bar. */
@Composable
internal fun AskQuestionTray(
    selectedCategory: Int,
    onSelectCategory: (Int) -> Unit,
    loading: Boolean,
    onSend: (String) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val safeCategory = selectedCategory.coerceIn(0, AskQuestionCategories.lastIndex)

    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        StudioDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = StudioMetrics.SpaceXs),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = StudioMetrics.SpaceSm),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AskQuestionCategories.forEachIndexed { idx, (catName, _) ->
                    val active = idx == safeCategory
                    val shape = RoundedCornerShape(spec.shapes.xl)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(shape)
                            .background(if (active) c.accentSoft else Color.Transparent)
                            .border(
                                StudioMetrics.Hairline,
                                if (active) c.accent.copy(alpha = 0.55f) else Color.Transparent,
                                shape,
                            )
                            .clickable { onSelectCategory(idx) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("ask_category_${catName.lowercase().replace(' ', '_')}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = catName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (active) c.accent else c.textMuted,
                            maxLines = 1,
                        )
                    }
                }
            }

            val questions = AskQuestionCategories.getOrNull(safeCategory)?.second.orEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = StudioMetrics.SpaceSm),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                questions.forEachIndexed { idx, prompt ->
                    val shape = RoundedCornerShape(spec.shapes.xl)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(shape)
                            .background(c.surfaceRaised)
                            .border(StudioMetrics.Hairline, c.border, shape)
                            .clickable(enabled = !loading) { onSend(prompt) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("ask_bubble_${safeCategory}_$idx"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (loading) c.textMuted else c.textPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
