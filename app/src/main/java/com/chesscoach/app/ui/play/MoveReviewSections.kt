package com.chesscoach.app.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CompareArrows
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ConceptDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.TermDto
import com.chesscoach.app.ui.components.normalizeSentenceSpacing
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole

@Composable
internal fun TopMovesSection(
    review: ReviewDto,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val displayedAlts = review.alts.take(3)
    val topAlt = displayedAlts.first()
    val topAltSummary = buildString {
        append("#${if (topAlt.rank > 0) topAlt.rank else 1} ${topAlt.san}")
        if (topAlt.eval.isNotBlank()) append(" (${topAlt.eval})")
    }
    ExpandableCoachSection(
        key = "alts_${review.ply}",
        title = "Top 3 moves",
        subtitle = topAltSummary,
        icon = Icons.Outlined.Analytics,
        badgeText = "${displayedAlts.size}",
        initiallyExpanded = false,
        accentColor = c.accent,
        role = SurfaceRole.Raised,
        contentPadding = 0.dp,
        testTag = "coach_section_alts",
    ) {
        Column {
            displayedAlts.forEachIndexed { idx, alt ->
                val displayRank = if (alt.rank > 0) alt.rank else (idx + 1)
                val canPreviewLine = review.beforeFen.isNotBlank() && alt.pvUcis.isNotEmpty()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = StudioMetrics.MinTouchTarget)
                        .clickable {
                            if (canPreviewLine) {
                                actions.onStartPreviewLine(review.beforeFen, alt.pvUcis, 1)
                            } else {
                                actions.onStartPreview("alt", review.ply, alt.index)
                            }
                        }
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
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
                            Icon(
                                Icons.Outlined.PlayArrow,
                                contentDescription = "Preview moves",
                                tint = c.accent,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                "$displayRank. ${alt.san}",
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
                        Text(normalizeSentenceSpacing(alt.idea), style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                    }
                    if (alt.line.isNotBlank()) {
                        Text(
                            alt.line,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = c.textMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (idx < displayedAlts.lastIndex) {
                    StudioDivider()
                }
            }
        }
    }
}

@Composable
internal fun BetterLineSection(
    review: ReviewDto,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val firstStep = review.bestSteps.first()
    val stepsSubtitle = "${firstStep.moveLabel} — ${normalizeSentenceSpacing(firstStep.note)}"
    ExpandableCoachSection(
        key = "steps_${review.ply}",
        title = "The better line, step by step",
        subtitle = stepsSubtitle,
        icon = Icons.Outlined.Timeline,
        badgeText = "${review.bestSteps.size} moves",
        initiallyExpanded = false,
        accentColor = c.accent,
        role = SurfaceRole.Raised,
        contentPadding = 0.dp,
        testTag = "coach_section_steps",
    ) {
        PvStepsList(
            steps = review.bestSteps,
            accentColor = c.accent,
            stepTagPrefix = "best_step",
            onStepClick = { idx -> actions.onStartPreview("best", review.ply, 0, idx + 1) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AnalysisInsightSection(
    review: ReviewDto,
    badgeCol: Color,
    onSelectTerm: (TermDto) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val whySubtitle = normalizeSentenceSpacing(
        when {
            review.fix.isNotEmpty() -> review.fix.first()
            review.why.isNotEmpty() -> review.why.first()
            review.what.isNotEmpty() -> review.what.first()
            review.idea.isNotEmpty() -> review.idea.first()
            else -> review.terms.joinToString(", ") { it.title }
        }
    )
    ExpandableCoachSection(
        key = "why_${review.ply}",
        title = "Analysis & insight",
        subtitle = whySubtitle,
        icon = Icons.Outlined.Info,
        initiallyExpanded = false,
        accentColor = badgeCol,
        testTag = "coach_section_why",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
            if (review.terms.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    review.terms.forEach { term ->
                        val chipShape = RoundedCornerShape(spec.shapes.xl)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(chipShape)
                                .background(c.accentSoft)
                                .border(StudioMetrics.Hairline, c.accent.copy(alpha = 0.45f), chipShape)
                                .clickable { onSelectTerm(term) }
                                .padding(horizontal = StudioMetrics.SpaceSm, vertical = 5.dp)
                                .testTag("glossary_chip_${term.title.lowercase().replace(' ', '_')}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HelpOutline,
                                contentDescription = "Explain ${term.title}",
                                tint = c.accent,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = term.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = c.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            if (review.what.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("What changed", style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                    review.what.forEach {
                        Text("• ${normalizeSentenceSpacing(it)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
            if (review.why.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Engine insight", style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                    review.why.forEach {
                        Text("• ${normalizeSentenceSpacing(it)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
            if (review.fix.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Stronger option", style = MaterialTheme.typography.labelMedium, color = c.accent)
                    review.fix.forEach {
                        Text("• ${normalizeSentenceSpacing(it)}", style = MaterialTheme.typography.bodySmall, color = c.accent, fontWeight = FontWeight.Medium)
                    }
                }
            }
            if (review.idea.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Move ideas", style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                    review.idea.forEach {
                        Text("• ${normalizeSentenceSpacing(it)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThreatsSection(review: ReviewDto) {
    val c = LocalThemeSpec.current.colors
    val threatCount = review.threatsBefore.size + review.threatsAfter.size
    val threatSummary = normalizeSentenceSpacing(
        review.threatsAfter.firstOrNull() ?: review.threatsBefore.firstOrNull().orEmpty()
    )
    ExpandableCoachSection(
        key = "threats_${review.ply}",
        title = "Tactical threats",
        subtitle = threatSummary,
        icon = Icons.Outlined.WarningAmber,
        badgeText = "$threatCount",
        initiallyExpanded = false,
        accentColor = c.warning,
        role = SurfaceRole.Inset,
        testTag = "coach_section_threats",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            review.threatsBefore.forEach { t ->
                Text("Before: ${normalizeSentenceSpacing(t)}", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            review.threatsAfter.forEach { t ->
                Text("After: ${normalizeSentenceSpacing(t)}", style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
            }
        }
    }
}

@Composable
internal fun ThinkSection(review: ReviewDto) {
    val c = LocalThemeSpec.current.colors
    val cleanThink = normalizeSentenceSpacing(review.think)
    ExpandableCoachSection(
        key = "think_${review.ply}",
        title = "Next time, ask yourself",
        subtitle = cleanThink,
        icon = Icons.Outlined.Lightbulb,
        initiallyExpanded = false,
        accentColor = c.accent,
        role = SurfaceRole.AccentSoft,
        testTag = "coach_section_think",
    ) {
        Text(cleanThink, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
    }
}

@Composable
internal fun OpeningSection(review: ReviewDto) {
    val c = LocalThemeSpec.current.colors
    val openingBadge = when {
        review.book -> "Book"
        review.leftBook -> "Left book"
        review.eco.isNotBlank() -> review.eco
        else -> null
    }
    val openingAccent = if (review.leftBook) c.warning else c.accent
    ExpandableCoachSection(
        key = "opening_${review.ply}",
        title = review.openingName.ifBlank { "Opening & book" },
        subtitle = review.eco.ifBlank { if (review.theoryMoves.isNotEmpty()) "Theory available" else "Opening guidance" },
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        badgeText = openingBadge,
        initiallyExpanded = false,
        accentColor = openingAccent,
        role = SurfaceRole.Raised,
        testTag = "coach_section_opening",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            if (review.eco.isNotBlank() && (review.book || review.leftBook)) {
                StudioBadge(text = review.eco)
            }
            if (review.openingIdea.isNotBlank()) {
                Text(
                    normalizeSentenceSpacing(review.openingIdea),
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
            if (review.theoryMoves.isNotEmpty()) {
                Text(
                    "Theory moves: ${review.theoryMoves.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = c.accent,
                )
            }
        }
    }
}

@Composable
internal fun CompareSection(review: ReviewDto) {
    val c = LocalThemeSpec.current.colors
    ExpandableCoachSection(
        key = "compare_${review.ply}",
        title = "Played vs best comparison",
        subtitle = "${review.compare.size} positional differences",
        icon = Icons.Outlined.CompareArrows,
        initiallyExpanded = false,
        accentColor = c.info,
        role = SurfaceRole.Raised,
        testTag = "coach_section_compare",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Metric",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textMuted,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "Played",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textMuted,
                    modifier = Modifier.width(56.dp),
                )
                Text(
                    "Best",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = c.textMuted,
                    modifier = Modifier.width(56.dp),
                )
            }
            StudioDivider()
            review.compare.forEachIndexed { idx, row ->
                val playedColor = when {
                    row.verdict > 0 -> c.danger
                    row.verdict < 0 -> c.accent
                    else -> c.textSecondary
                }
                val bestColor = when {
                    row.verdict > 0 -> c.accent
                    row.verdict < 0 -> c.danger
                    else -> c.textSecondary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(row.label, style = MaterialTheme.typography.bodySmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                    Text(
                        row.played,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                        color = playedColor,
                        modifier = Modifier.width(56.dp),
                    )
                    Text(
                        row.best,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.SemiBold),
                        color = bestColor,
                        modifier = Modifier.width(56.dp),
                    )
                }
                if (idx < review.compare.lastIndex) {
                    StudioDivider()
                }
            }
        }
    }
}

@Composable
internal fun ConceptSection(
    ply: Int,
    concept: ConceptDto,
) {
    val c = LocalThemeSpec.current.colors
    ExpandableCoachSection(
        key = "concept_$ply",
        title = "Key concept: ${concept.name}",
        subtitle = "How to spot it & next-game habit",
        icon = Icons.Outlined.School,
        initiallyExpanded = false,
        accentColor = c.brilliant,
        role = SurfaceRole.Raised,
        testTag = "coach_section_concept",
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
            Text(concept.idea, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("How to spot it", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = c.info)
                Text(concept.spot, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Next-game habit", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
                Text(concept.habit, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
            }
        }
    }
}

@Composable
internal fun GlossaryTermDialog(
    term: TermDto,
    onAsk: () -> Unit,
    onDismiss: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        icon = { Icon(imageVector = Icons.Outlined.HelpOutline, contentDescription = null, tint = c.accent) },
        title = { Text(term.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary) },
        text = { Text(term.text, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary) },
        confirmButton = {
            TextButton(onClick = onAsk, modifier = Modifier.testTag("glossary_dialog_ask")) {
                Text("Ask coach", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("glossary_dialog_close")) {
                Text("Close", color = c.textSecondary)
            }
        },
    )
}
