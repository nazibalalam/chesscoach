package com.chesscoach.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SubdirectoryArrowRight
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.PvStepDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.SideLineRowDto
import com.chesscoach.app.nativebridge.TermDto
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.normalizeSentenceSpacing
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioSectionHeader
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.moveClassColor
import com.chesscoach.app.ui.theme.parseHexColor
import com.chesscoach.app.ui.theme.studioSurface
import kotlin.math.abs
import kotlin.math.roundToInt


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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskPanel(
    history: List<AskChatItem>,
    loading: Boolean,
    onSend: (String) -> Unit,
    onHandleAction: (String, String) -> Unit,
    onPreviewLine: (String, List<String>, Int) -> Unit,
    showTray: Boolean = false,
    selectedCategory: Int = 0,
    onSelectCategory: (Int) -> Unit = {},
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val chatScroll = rememberScrollState()

    LaunchedEffect(history.size, loading) {
        chatScroll.animateScrollTo(chatScroll.maxValue)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(chatScroll)
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            if (history.isEmpty()) {
                StudioEmptyState(
                    icon = Icons.Outlined.Forum,
                    title = "Ask the coach",
                    description = "Pick a question bubble below to analyze your move, threats, plans, or chess concepts.",
                )
            }
            history.forEach { item ->
                if (item.isUser) {
                    StudioCard(
                        role = SurfaceRole.AccentSoft,
                        padding = StudioMetrics.SpaceMd,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = item.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.accent,
                        )
                    }
                } else {
                    val hasStructured = item.title.isNotBlank() ||
                        item.sections.isNotEmpty() ||
                        item.steps.isNotEmpty() ||
                        item.alts.isNotEmpty() ||
                        item.summary.isNotBlank()
                    val headerAccent = if (item.badgeColor.isNotBlank()) {
                        parseHexColor(item.badgeColor, c.accent)
                    } else {
                        c.accent
                    }
                    val titleColor = if (item.badgeColor.isNotBlank()) {
                        parseHexColor(item.badgeColor, c.textPrimary)
                    } else {
                        c.textPrimary
                    }

                    StudioCard(
                        role = SurfaceRole.Surface,
                        padding = StudioMetrics.SpaceMd,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (hasStructured) {
                            if (item.title.isNotBlank() || item.evalTag.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        if (item.badgeColor.isNotBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(headerAccent)
                                            )
                                        }
                                        if (item.title.isNotBlank()) {
                                            Text(
                                                text = normalizeSentenceSpacing(item.title),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = titleColor,
                                            )
                                        }
                                    }
                                    if (item.evalTag.isNotBlank()) {
                                        StudioBadge(text = item.evalTag, accentColor = headerAccent)
                                    }
                                }
                            }

                            if (item.summary.isNotBlank()) {
                                Text(
                                    text = normalizeSentenceSpacing(item.summary),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textPrimary,
                                    modifier = Modifier.padding(
                                        top = if (item.title.isNotBlank() || item.evalTag.isNotBlank()) {
                                            StudioMetrics.SpaceXs
                                        } else {
                                            0.dp
                                        }
                                    ),
                                )
                            }

                            if (
                                item.evalBefore.isNotBlank() ||
                                item.evalAfter.isNotBlank() ||
                                item.evalBeforePlain.isNotBlank() ||
                                item.evalAfterPlain.isNotBlank()
                            ) {
                                Box(modifier = Modifier.padding(top = StudioMetrics.SpaceSm)) {
                                    EvalComparisonCard(
                                        evalBefore = item.evalBefore,
                                        evalAfter = item.evalAfter,
                                        evalBeforePlain = item.evalBeforePlain,
                                        evalAfterPlain = item.evalAfterPlain,
                                        wpBefore = item.wpBefore,
                                        wpAfter = item.wpAfter,
                                        accentColor = headerAccent,
                                    )
                                }
                            }

                            item.sections.forEach { sec ->
                                Spacer(Modifier.size(StudioMetrics.SpaceSm))
                                Text(
                                    text = sec.heading,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.accent,
                                )
                                Column(
                                    modifier = Modifier.padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    sec.items.forEach { bullet ->
                                        Text(
                                            text = "• ${normalizeSentenceSpacing(bullet)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textPrimary,
                                        )
                                    }
                                }
                            }

                            if (item.alts.isNotEmpty()) {
                                Spacer(Modifier.size(StudioMetrics.SpaceSm))
                                StudioCard(
                                    role = SurfaceRole.Inset,
                                    padding = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "Top 3 moves",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = c.accent,
                                        modifier = Modifier.padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                                    )
                                    StudioDivider()
                                    item.alts.take(3).forEachIndexed { idx, alt ->
                                        val canPreview = alt.previewFen.isNotBlank() && alt.pvUcis.isNotEmpty()
                                        val rank = if (alt.rank > 0) alt.rank else (idx + 1)
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = StudioMetrics.MinTouchTarget)
                                                .then(
                                                    if (canPreview) {
                                                        Modifier.clickable { onPreviewLine(alt.previewFen, alt.pvUcis, 1) }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs)
                                                .testTag("ask_alt_line_$idx"),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .weight(1f, fill = false)
                                                        .padding(end = StudioMetrics.SpaceXs),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                                                ) {
                                                    if (canPreview) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.PlayArrow,
                                                            contentDescription = "Preview moves",
                                                            tint = c.accent,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                    }
                                                    Text(
                                                        text = "$rank. ${alt.san}",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                                        color = if (alt.isPlayed) c.textPrimary else c.accent,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false),
                                                    )
                                                    if (alt.isPlayed) {
                                                        StudioBadge(text = "Played", highlighted = true)
                                                    }
                                                }
                                                if (alt.eval.isNotBlank()) {
                                                    StudioBadge(text = alt.eval)
                                                }
                                            }
                                            if (alt.idea.isNotBlank()) {
                                                Text(
                                                    text = normalizeSentenceSpacing(alt.idea),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.textPrimary,
                                                )
                                            }
                                            if (alt.line.isNotBlank()) {
                                                Text(
                                                    text = alt.line,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    color = c.textMuted,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        if (idx < item.alts.take(3).lastIndex) {
                                            StudioDivider()
                                        }
                                    }
                                }
                            }

                            if (item.steps.isNotEmpty()) {
                                Spacer(Modifier.size(StudioMetrics.SpaceSm))
                                val canPreview = item.previewUcis.isNotEmpty()
                                StudioCard(
                                    role = SurfaceRole.Inset,
                                    padding = 0.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "The better line, step by step",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = c.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = StudioMetrics.SpaceXs),
                                        )
                                        if (canPreview) {
                                            StudioButton(
                                                label = "Preview",
                                                compact = true,
                                                icon = Icons.Outlined.PlayArrow,
                                                onClick = { onPreviewLine(item.previewFen, item.previewUcis, 1) },
                                                modifier = Modifier.testTag("ask_preview_line"),
                                            )
                                        }
                                    }
                                    StudioDivider()
                                    PvStepsList(
                                        steps = item.steps,
                                        accentColor = headerAccent,
                                        stepTagPrefix = "ask_step",
                                        interactive = canPreview,
                                        onStepClick = { idx ->
                                            if (canPreview) {
                                                onPreviewLine(item.previewFen, item.previewUcis, idx + 1)
                                            }
                                        },
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = simpleHtmlToAnnotated(item.text),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textPrimary,
                            )
                        }

                        if (item.action.isNotBlank()) {
                            Spacer(Modifier.size(StudioMetrics.SpaceSm))
                            val actionLabel = when (item.action) {
                                "lesson" -> "Open lesson"
                                "puzzles" -> "Start puzzles"
                                "quiz" -> "Take quiz"
                                else -> "Open ${item.action}"
                            }
                            StudioButton(
                                label = actionLabel,
                                compact = true,
                                onClick = { onHandleAction(item.action, item.arg) },
                                modifier = Modifier.testTag("ask_action_button"),
                            )
                        }

                        if (item.followUps.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = StudioMetrics.SpaceSm),
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            ) {
                                item.followUps.forEachIndexed { idx, followUp ->
                                    val chipShape = RoundedCornerShape(spec.shapes.xl)
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(chipShape)
                                            .background(c.inset)
                                            .border(StudioMetrics.Hairline, c.border, chipShape)
                                            .clickable(enabled = !loading) { onSend(followUp) }
                                            .padding(horizontal = StudioMetrics.SpaceSm, vertical = 6.dp)
                                            .testTag("ask_followup_$idx"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = followUp,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                            color = if (loading) c.textMuted else c.accent,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (loading) {
                Text("Analyzing with Stockfish…", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
        }

        if (showTray) {
            AskQuestionTray(
                selectedCategory = selectedCategory,
                onSelectCategory = onSelectCategory,
                loading = loading,
                onSend = onSend,
            )
        }
    }
}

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
