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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.nativebridge.TermDto
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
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
import com.chesscoach.app.ui.theme.studioSurface

@Composable
fun CoachPanel(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val snap = state.snapshot
    val review = snap.review
    val summary = state.summary

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        when {
            state.hint != null -> {
                val hint = state.hint
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Hint: ${hint.san.ifBlank { "Suggested idea" }}",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.accent,
                        )
                        StudioBadge(text = "Coach", highlighted = true)
                    }
                    if (hint.reason.isNotBlank()) {
                        Text(
                            hint.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textPrimary,
                            modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                        )
                    }
                    if (hint.line.isNotBlank()) {
                        Text(
                            hint.line,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = c.textSecondary,
                            modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                        )
                    }
                }
            }

            state.posAnalysis != null -> {
                val pa = state.posAnalysis
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    ) {
                        Text("Best moves", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                        if (pa.lines.isNotEmpty()) {
                            StudioBadge(text = "Top ${pa.lines.size} PV")
                        }
                    }
                    StudioBadge(text = pa.evalText, highlighted = true)
                }
                if (pa.words.isNotBlank()) {
                    Text(pa.words, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                if (pa.pressureWhite.isNotEmpty() || pa.pressureBlack.isNotEmpty()) {
                    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceSm) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (pa.pressureWhite.isNotEmpty()) {
                                Text(
                                    "White targets: ${pa.pressureWhite.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                            }
                            if (pa.pressureBlack.isNotEmpty()) {
                                Text(
                                    "Black targets: ${pa.pressureBlack.joinToString(", ")}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    }
                }
                pa.lines.forEachIndexed { idx, ln ->
                    StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${idx + 1}. ${ln.san}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = c.accent,
                            )
                            StudioBadge(text = ln.evalText)
                        }
                        if (ln.idea.isNotBlank()) {
                            Text(
                                ln.idea,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textPrimary,
                                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                            )
                        }
                        if (ln.pvText.isNotBlank()) {
                            Text(
                                ln.pvText,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = c.textMuted,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                        }
                    }
                }
            }

            state.threatsHtml != null -> {
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    Text("Current threats", style = MaterialTheme.typography.titleSmall, color = c.warning)
                    Text(
                        simpleHtmlToAnnotated(state.threatsHtml),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary,
                        modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                    )
                }
            }

            snap.cursor == 0 && summary?.hasAnyReview == true -> {
                SummaryContent(
                    state = state,
                    actions = actions,
                )
            }

            review != null -> {
                MoveReviewContent(
                    review = review,
                    hasSummary = summary?.hasAnyReview == true,
                    actions = actions,
                )
            }

            snap.oppWarnings.isNotEmpty() || snap.oppOpportunity.isNotBlank() -> {
                StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                    snap.oppWarnings.forEach { w ->
                        Text(
                            w,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.warning,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (snap.oppOpportunity.isNotBlank()) {
                        Text(
                            snap.oppOpportunity,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.accent,
                            modifier = Modifier.padding(top = if (snap.oppWarnings.isNotEmpty()) StudioMetrics.SpaceXs else 0.dp),
                        )
                    }
                }
            }

            else -> {
                StudioEmptyState(
                    icon = Icons.Outlined.AutoAwesome,
                    title = if (snap.totalPlies == 0) "Ready to play" else "Position unreviewed",
                    description = if (snap.totalPlies == 0) {
                        "Make a move on the board or start a new game to get real-time coaching."
                    } else {
                        "Run Review game or step through moves to inspect evaluations and explanations."
                    },
                    actionLabel = if (snap.totalPlies > 0 && !snap.allReviewed) "Review game" else null,
                    onAction = if (snap.totalPlies > 0 && !snap.allReviewed) actions::onRunFullReview else null,
                )
            }
        }
    }
}

@Composable
private fun SummaryContent(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val summary = state.summary ?: return

    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
        Text("Game summary", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
        if (summary.resultText.isNotBlank()) {
            Text(
                summary.resultText,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = StudioMetrics.SpaceSm)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            StudioButton(
                label = "Guided review",
                variant = StudioButtonVariant.Primary,
                compact = true,
                onClick = actions::onStartGuidedReview,
            )
            if (state.gameMistakeCount > 0) {
                StudioButton(
                    label = "Practise (${state.gameMistakeCount})",
                    variant = StudioButtonVariant.Secondary,
                    compact = true,
                    onClick = actions::onPractiseMistakes,
                )
            }
        }
    }

    state.focusOutcomeText?.let { outcome ->
        val kept = state.focusBrokenMoves.isEmpty()
        StudioCard(
            role = if (kept) SurfaceRole.AccentSoft else SurfaceRole.Raised,
            padding = StudioMetrics.SpaceMd,
        ) {
            Text(
                outcome,
                style = MaterialTheme.typography.labelLarge,
                color = if (kept) c.accent else c.warning,
            )
            if (!kept) {
                Row(
                    modifier = Modifier
                        .padding(top = StudioMetrics.SpaceSm)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    state.focusBrokenMoves.forEach { m ->
                        StudioButton(
                            label = moveLabelForPly(m.ply, m.san),
                            compact = true,
                            onClick = { actions.onGoToPly(m.ply + 1) },
                        )
                    }
                }
            }
        }
    }

    val countLabels = remember {
        listOf(
            "Brilliant", "Great", "Best", "Excellent", "Good",
            "Book", "Inaccuracy", "Mistake", "Blunder",
        )
    }
    summary.sides.forEach { sd ->
        StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sd.playerName, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (sd.avgCpLoss > 0) {
                        StudioBadge(text = "${sd.avgCpLoss} cp loss")
                    }
                    StudioBadge(text = "${sd.accuracy.toInt()}% acc", highlighted = true)
                }
            }
            val phases = buildList {
                if (sd.openingAcc >= 0.0) add("Opening ${sd.openingAcc.toInt()}%")
                if (sd.middlegameAcc >= 0.0) add("Middle ${sd.middlegameAcc.toInt()}%")
                if (sd.endgameAcc >= 0.0) add("End ${sd.endgameAcc.toInt()}%")
            }
            if (phases.isNotEmpty()) {
                Text(
                    phases.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                )
            }
            val nonZeroCounts = sd.counts.mapIndexedNotNull { idx, count ->
                val label = countLabels.getOrNull(idx) ?: return@mapIndexedNotNull null
                if (count > 0) Triple(label, count, idx) else null
            }
            if (nonZeroCounts.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = StudioMetrics.SpaceXs)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    nonZeroCounts.forEach { (label, count, idx) ->
                        val chipColor = if (idx >= 6) c.warning else if (idx <= 2) c.accent else c.textSecondary
                        StudioBadge(text = "$count $label", accentColor = chipColor)
                    }
                }
            }
        }
    }

    if (summary.turningPoints.isNotEmpty()) {
        StudioSectionHeader(title = "KEY MOMENTS")
        StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
            summary.turningPoints.take(5).forEachIndexed { i, tp ->
                StudioListRow(
                    title = "${tp.label} · ${tp.cls}",
                    subtitle = tp.summary,
                    badgeHighlighted = isFlaggedCls(tp.cls),
                    onClick = { actions.onGoToPly(tp.ply + 1) },
                )
                if (i < summary.turningPoints.take(5).lastIndex) {
                    com.chesscoach.app.ui.studio.StudioDivider()
                }
            }
        }
    }

    if (summary.recommendations.isNotEmpty()) {
        StudioSectionHeader(title = "RECOMMENDED NEXT")
        StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
            summary.recommendations.forEachIndexed { i, rec ->
                StudioListRow(
                    title = rec.title,
                    subtitle = rec.detail,
                    badgeHighlighted = true,
                    onClick = { actions.onHandleActionLink(rec.action, rec.arg) },
                )
                if (i < summary.recommendations.lastIndex) {
                    com.chesscoach.app.ui.studio.StudioDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveReviewContent(
    review: ReviewDto,
    hasSummary: Boolean,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val badgeCol = moveClassColor(review.cls, review.color)
    val evalLine = when {
        review.evalAfterPlain.isBlank() -> ""
        review.evalBeforePlain.isNotBlank() && review.evalBeforePlain != review.evalAfterPlain && isFlaggedCls(review.cls) ->
            "${review.evalBeforePlain} → ${review.evalAfterPlain}"
        else -> review.evalAfterPlain
    }
    var selectedTerm by remember(review.ply) { mutableStateOf<TermDto?>(null) }

    // Layer 1: Always-visible verdict header, plain summary, glossary chips, and primary actions
    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(badgeCol)
                )
                Text(
                    "${review.label} · ${review.cls}",
                    style = MaterialTheme.typography.titleSmall,
                    color = badgeCol,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (evalLine.isNotBlank() && evalLine.length <= 30) {
                StudioBadge(text = evalLine, accentColor = badgeCol)
            }
        }
        if (evalLine.length > 30) {
            Box(modifier = Modifier.padding(top = StudioMetrics.SpaceXs)) {
                StudioBadge(text = evalLine, accentColor = badgeCol)
            }
        }

        if (review.special.isNotBlank()) {
            Box(modifier = Modifier.padding(top = StudioMetrics.SpaceXs)) {
                StudioBadge(text = review.special, accentColor = badgeCol)
            }
        }
        if (review.summary.isNotBlank()) {
            Text(
                review.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textPrimary,
                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
            )
        }

        if (review.terms.isNotEmpty()) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = StudioMetrics.SpaceSm),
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
                            .clickable { selectedTerm = term }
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

        Row(
            modifier = Modifier
                .padding(top = StudioMetrics.SpaceMd)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
        ) {
            StudioButton(label = "Ask why", compact = true, onClick = { actions.onAskAboutMove(review) })
            if (review.hasBestPv) {
                StudioButton(label = "Better line", compact = true, onClick = { actions.onStartPreview("best", review.ply) })
            }
            if (review.hasAfterPv && isFlaggedCls(review.cls)) {
                StudioButton(label = "Punishment", compact = true, onClick = { actions.onStartPreview("played", review.ply) })
            }
            if (review.lesson.isNotBlank()) {
                StudioButton(
                    label = "Related lesson",
                    compact = true,
                    variant = StudioButtonVariant.Secondary,
                    onClick = { actions.onHandleActionLink("lesson", review.lesson) },
                )
            }
            StudioButton(label = "Arrows", compact = true, onClick = actions::onToggleArrows)
            if (hasSummary) {
                StudioButton(label = "Summary", compact = true, variant = StudioButtonVariant.Subtle, onClick = actions::onShowSummary)
            }
        }
    }

    // Layer 2: Expandable deep detail cards with smart per-move auto-expand defaults
    val hasWhyDetails = review.what.isNotEmpty() || review.why.isNotEmpty() || review.fix.isNotEmpty() || review.idea.isNotEmpty()
    if (hasWhyDetails) {
        val whySubtitle = when {
            review.fix.isNotEmpty() -> review.fix.first()
            review.why.isNotEmpty() -> review.why.first()
            review.what.isNotEmpty() -> review.what.first()
            else -> review.idea.firstOrNull().orEmpty()
        }
        ExpandableCoachSection(
            key = "why_${review.ply}",
            title = "Why & how to fix",
            subtitle = whySubtitle,
            icon = Icons.Outlined.Info,
            initiallyExpanded = isFlaggedCls(review.cls),
            accentColor = badgeCol,
            testTag = "coach_section_why",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                review.what.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                review.why.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                review.fix.forEach {
                    Text("Better: $it", style = MaterialTheme.typography.bodySmall, color = c.accent, fontWeight = FontWeight.Medium)
                }
                review.idea.forEach {
                    Text("• $it", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
            }
        }
    }

    if (review.threatsBefore.isNotEmpty() || review.threatsAfter.isNotEmpty()) {
        val threatCount = review.threatsBefore.size + review.threatsAfter.size
        val threatSummary = review.threatsAfter.firstOrNull() ?: review.threatsBefore.firstOrNull().orEmpty()
        ExpandableCoachSection(
            key = "threats_${review.ply}",
            title = "Tactical threats",
            subtitle = threatSummary,
            icon = Icons.Outlined.WarningAmber,
            badgeText = "$threatCount",
            initiallyExpanded = isFlaggedCls(review.cls) || review.threatsAfter.isNotEmpty(),
            accentColor = c.warning,
            role = SurfaceRole.Inset,
            testTag = "coach_section_threats",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                review.threatsBefore.forEach { t ->
                    Text("Before: $t", style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
                }
                review.threatsAfter.forEach { t ->
                    Text("After: $t", style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
                }
            }
        }
    }

    if (review.think.isNotBlank()) {
        ExpandableCoachSection(
            key = "think_${review.ply}",
            title = "Next time, ask yourself",
            subtitle = review.think,
            icon = Icons.Outlined.Lightbulb,
            initiallyExpanded = false,
            accentColor = c.accent,
            role = SurfaceRole.AccentSoft,
            testTag = "coach_section_think",
        ) {
            Text(review.think, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
        }
    }

    if (review.openingName.isNotBlank() || review.openingIdea.isNotBlank() || review.leftBook || review.theoryMoves.isNotEmpty()) {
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
            initiallyExpanded = review.book || review.leftBook,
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
                        review.openingIdea,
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

    if (review.alts.isNotEmpty()) {
        val topAlt = review.alts.first()
        val topAltSummary = buildString {
            append("Top: ${topAlt.san}")
            if (topAlt.eval.isNotBlank()) append(" (${topAlt.eval})")
        }
        ExpandableCoachSection(
            key = "alts_${review.ply}",
            title = "Stockfish candidate lines",
            subtitle = topAltSummary,
            icon = Icons.Outlined.Analytics,
            badgeText = "${review.alts.size} PV",
            initiallyExpanded = review.alts.size <= 2,
            accentColor = c.accent,
            role = SurfaceRole.Raised,
            contentPadding = 0.dp,
            testTag = "coach_section_alts",
        ) {
            Column {
                review.alts.forEachIndexed { idx, alt ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = StudioMetrics.MinTouchTarget)
                            .clickable { actions.onStartPreview("alt", review.ply, alt.index) }
                            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            ) {
                                Icon(
                                    Icons.Outlined.PlayArrow,
                                    contentDescription = "Preview line",
                                    tint = c.accent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    "${idx + 1}. ${alt.san}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = c.accent,
                                )
                            }
                            if (alt.eval.isNotBlank()) {
                                StudioBadge(text = alt.eval)
                            }
                        }
                        if (alt.idea.isNotBlank()) {
                            Text(alt.idea, style = MaterialTheme.typography.bodySmall, color = c.textPrimary)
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
                    if (idx < review.alts.lastIndex) {
                        StudioDivider()
                    }
                }
            }
        }
    }

    selectedTerm?.let { term ->
        AlertDialog(
            onDismissRequest = { selectedTerm = null },
            containerColor = c.surfaceRaised,
            shape = RoundedCornerShape(spec.shapes.lg),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.HelpOutline,
                    contentDescription = null,
                    tint = c.accent,
                )
            },
            title = {
                Text(term.title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
            },
            text = {
                Text(term.text, style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedTerm = null
                        actions.onAskCoach("Explain ${term.title} in this position")
                    },
                    modifier = Modifier.testTag("glossary_dialog_ask"),
                ) {
                    Text("Ask coach", color = c.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { selectedTerm = null },
                    modifier = Modifier.testTag("glossary_dialog_close"),
                ) {
                    Text("Close", color = c.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun ExpandableCoachSection(
    key: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    initiallyExpanded: Boolean,
    accentColor: Color,
    badgeText: String? = null,
    role: SurfaceRole = SurfaceRole.Surface,
    contentPadding: androidx.compose.ui.unit.Dp = StudioMetrics.SpaceMd,
    testTag: String,
    content: @Composable () -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    val ambientEnabled = LocalMotionPreferences.current.ambientAnimationsEnabled
    var expanded by remember(key) { mutableStateOf(initiallyExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (ambientEnabled) tween(durationMillis = 180) else tween(durationMillis = 0),
        label = "coach_section_chevron",
    )

    StudioCard(role = role, padding = 0.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = StudioMetrics.MinTouchTarget)
                .clickable { expanded = !expanded }
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs)
                .testTag(testTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!expanded && subtitle.isNotBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!badgeText.isNullOrBlank()) {
                StudioBadge(text = badgeText, accentColor = accentColor)
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = c.textSecondary,
                modifier = Modifier
                    .size(StudioMetrics.IconSm)
                    .rotate(chevronRotation),
            )
        }
        if (ambientEnabled) {
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(animationSpec = tween(durationMillis = 180)),
                exit = shrinkVertically(animationSpec = tween(durationMillis = 150)),
            ) {
                Column {
                    StudioDivider()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(contentPadding),
                    ) {
                        content()
                    }
                }
            }
        } else if (expanded) {
            StudioDivider()
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
            ) {
                content()
            }
        }
    }
}

@Composable
fun MovesPanel(
    snap: SessionSnapshot,
    onGoToPly: (Int) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors

    if (snap.moves.isEmpty()) {
        StudioEmptyState(
            icon = Icons.AutoMirrored.Outlined.ListAlt,
            title = "No moves yet",
            description = "Moves and the evaluation graph will appear here as you play or import a game.",
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
    ) {
        if (snap.evalGraph.size >= 2) {
            StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceSm) {
                EvalGraph(
                    evalGraph = snap.evalGraph,
                    moves = snap.moves,
                    cursor = snap.cursor,
                    onPickPly = onGoToPly,
                )
            }
        }

        StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceXs) {
            snap.moves.chunked(2).forEachIndexed { idx, row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${idx + 1}.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum",
                        ),
                        color = c.textMuted,
                        modifier = Modifier
                            .width(30.dp)
                            .padding(start = StudioMetrics.SpaceXs),
                    )
                    row.forEach { m: MoveItemDto ->
                        val isCur = snap.cursor == m.ply + 1
                        val col = if (m.reviewed && isFlaggedCls(m.cls)) moveClassColor(m.cls, m.color) else c.textPrimary
                        val shape = RoundedCornerShape(spec.shapes.sm)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(shape)
                                .then(
                                    if (isCur) {
                                        Modifier.studioSurface(role = SurfaceRole.AccentSoft, shape = shape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onGoToPly(m.ply + 1) }
                                .padding(horizontal = StudioMetrics.SpaceSm, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                m.san,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = if (isCur) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (isCur) c.accent else col,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (m.symbol.isNotBlank()) {
                                Text(
                                    m.symbol,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = col,
                                )
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun AskPanel(
    history: List<AskChatItem>,
    loading: Boolean,
    onSend: (String) -> Unit,
    onHandleAction: (String, String) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    var draft by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
        ) {
            if (history.isEmpty()) {
                StudioEmptyState(
                    icon = Icons.Outlined.Forum,
                    title = "Ask the coach",
                    description = "Ask about plans, threats, tactics, openings, or the strongest candidate move.",
                )
            }
            history.forEach { item ->
                StudioCard(
                    role = if (item.isUser) SurfaceRole.AccentSoft else SurfaceRole.Surface,
                    padding = StudioMetrics.SpaceMd,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (item.isUser) AnnotatedString(item.text) else simpleHtmlToAnnotated(item.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (item.isUser) c.accent else c.textPrimary,
                    )
                    if (!item.isUser && item.action.isNotBlank()) {
                        Spacer(Modifier.size(StudioMetrics.SpaceXs))
                        StudioButton(
                            label = "Open ${item.action}",
                            compact = true,
                            onClick = { onHandleAction(item.action, item.arg) },
                        )
                    }
                }
            }
            if (loading) {
                Text("Thinking…", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            }
        }

        val quickPrompts = remember {
            listOf(
                "Why was that bad?",
                "What's the threat?",
                "Best plan here?",
                "Opening idea?",
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = StudioMetrics.SpaceSm, vertical = StudioMetrics.Space2xs),
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
        ) {
            quickPrompts.forEach { prompt ->
                StudioButton(
                    label = prompt,
                    compact = true,
                    variant = StudioButtonVariant.Subtle,
                    enabled = !loading,
                    onClick = { onSend(prompt) },
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = StudioMetrics.SpaceSm, vertical = StudioMetrics.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Ask about this position…", color = c.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(spec.shapes.md),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = c.accent,
                    unfocusedBorderColor = c.border,
                    focusedTextColor = c.textPrimary,
                    unfocusedTextColor = c.textPrimary,
                    focusedContainerColor = c.inset,
                    unfocusedContainerColor = c.inset,
                ),
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = {
                    val q = draft.trim()
                    if (q.isNotEmpty()) {
                        draft = ""
                        onSend(q)
                    }
                },
                enabled = draft.isNotBlank() && !loading,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send question",
                    tint = if (draft.isNotBlank() && !loading) c.accent else c.textMuted,
                    modifier = Modifier.size(StudioMetrics.IconMd),
                )
            }
        }
    }
}
