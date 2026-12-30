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


@Composable
internal fun CoachOverlayHeader(
    title: String,
    titleColor: Color,
    badgeText: String? = null,
    badgeHighlighted: Boolean = false,
    onClose: () -> Unit,
) {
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!badgeText.isNullOrBlank()) {
                StudioBadge(text = badgeText, highlighted = badgeHighlighted)
            }
        }
        IconButton(
            onClick = onClose,
            modifier = Modifier.testTag("coach_overlay_close_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close",
                tint = LocalThemeSpec.current.colors.textSecondary,
                modifier = Modifier.size(StudioMetrics.IconMd),
            )
        }
    }
}

@Composable
fun CoachPanel(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val snap = state.snapshot
    val review = snap.review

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
                    CoachOverlayHeader(
                        title = "Hint: ${hint.san.ifBlank { "Suggested idea" }}",
                        titleColor = c.accent,
                        badgeText = hint.evalText.ifBlank { "Coach" },
                        badgeHighlighted = true,
                        onClose = actions::onDismissCoachOverlay,
                    )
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
                CoachOverlayHeader(
                    title = "Top 3 moves",
                    titleColor = c.textPrimary,
                    badgeText = pa.evalText,
                    badgeHighlighted = true,
                    onClose = actions::onDismissCoachOverlay,
                )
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
                pa.lines.take(3).forEachIndexed { idx, ln ->
                    val canPreview = pa.fen.isNotBlank() && ln.pvUcis.isNotEmpty()
                    StudioCard(
                        role = SurfaceRole.Raised,
                        padding = StudioMetrics.SpaceMd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (canPreview) {
                                    Modifier.clickable {
                                        actions.onStartPreviewLine(pa.fen, ln.pvUcis, 1)
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .testTag("top_move_card_$idx"),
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
                                    "${idx + 1}. ${ln.san}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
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
                    CoachOverlayHeader(
                        title = "Threats",
                        titleColor = c.warning,
                        onClose = actions::onDismissCoachOverlay,
                    )
                    Text(
                        simpleHtmlToAnnotated(state.threatsHtml),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textPrimary,
                        modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                    )
                }
            }

            snap.previewing -> {
                StudioEmptyState(
                    icon = Icons.Outlined.PlayArrow,
                    title = "Previewing moves",
                    description = "Step ${snap.previewIdx} of ${snap.previewMoves.size}. Use Back, Next, or Done below the board to return to the game.",
                    actionLabel = "Done",
                    onAction = actions::onEndPreview,
                )
            }

            review != null -> {
                MoveReviewContent(
                    review = review,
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


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveReviewContent(
    review: ReviewDto,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val badgeCol = moveClassColor(review.cls, review.color)
    val headerBadge = when {
        review.evalAfter.isNotBlank() -> review.evalAfter
        review.evalAfterPlain.isNotBlank() && review.evalAfterPlain.length <= 18 -> review.evalAfterPlain
        else -> ""
    }
    var selectedTerm by remember(review.ply) { mutableStateOf<TermDto?>(null) }

    // Layer 1: Always-visible verdict header, Stockfish Before/After comparison, glossary chips, and primary actions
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
            if (headerBadge.isNotBlank()) {
                StudioBadge(text = headerBadge, accentColor = badgeCol)
            }
        }

        if (review.special.isNotBlank()) {
            Box(modifier = Modifier.padding(top = StudioMetrics.SpaceXs)) {
                StudioBadge(text = review.special, accentColor = badgeCol)
            }
        }
        if (!review.isBest && review.bestSan.isNotBlank()) {
            Text(
                text = "Better option was ${review.bestSan}",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = c.accent,
                modifier = Modifier
                    .padding(top = StudioMetrics.SpaceXs)
                    .testTag("better_option_headline"),
            )
        }
        if (review.summary.isNotBlank()) {
            Text(
                normalizeSentenceSpacing(review.summary),
                style = MaterialTheme.typography.bodyMedium,
                color = c.textPrimary,
                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
            )
        }

        if (review.prevOppErrorKind == "missed_punishment" || review.prevOppErrorKind == "punished_blunder") {
            val isPunished = review.prevOppErrorKind == "punished_blunder"
            val bannerBg = if (isPunished) c.accentSoft else c.warningSoft
            val bannerTint = if (isPunished) c.accent else c.warning
            val bannerShape = RoundedCornerShape(spec.shapes.md)
            val bannerText = if (isPunished) {
                "You punished your opponent's mistake on the previous move."
            } else {
                "Your opponent slipped on the previous move — there was a stronger punishment."
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = StudioMetrics.SpaceSm)
                    .clip(bannerShape)
                    .background(bannerBg)
                    .border(StudioMetrics.Hairline, bannerTint.copy(alpha = 0.45f), bannerShape)
                    .padding(StudioMetrics.SpaceSm)
                    .testTag("opp_error_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Icon(
                    imageVector = if (isPunished) Icons.Outlined.AutoAwesome else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = bannerTint,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = bannerText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = c.textPrimary,
                )
            }
        }

        if (
            review.evalBefore.isNotBlank() ||
            review.evalAfter.isNotBlank() ||
            review.evalBeforePlain.isNotBlank() ||
            review.evalAfterPlain.isNotBlank()
        ) {
            Box(modifier = Modifier.padding(top = StudioMetrics.SpaceSm)) {
                EvalComparisonCard(
                    evalBefore = review.evalBefore,
                    evalAfter = review.evalAfter,
                    evalBeforePlain = review.evalBeforePlain,
                    evalAfterPlain = review.evalAfterPlain,
                    wpBefore = review.wpBest.roundToInt(),
                    wpAfter = review.wpPlayed.roundToInt(),
                    accentColor = badgeCol,
                )
            }
        }

    }

    // Card 2: Top 3 moves (shown before Better line; includes played move at its real rank with a Played badge, previewable)
    if (review.alts.isNotEmpty()) {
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

    // Card 3: The better line, step by step (only shown when the played move wasn't already best)
    if (!review.isBest && review.bestSteps.isNotEmpty()) {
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

    // Card 4: Analysis & insight (collapsed by default; glossary tooltip chips sit at the top)
    val hasWhyDetails = review.terms.isNotEmpty() || review.what.isNotEmpty() || review.why.isNotEmpty() || review.fix.isNotEmpty() || review.idea.isNotEmpty()
    if (hasWhyDetails) {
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

    // Other collapsed sections
    if (review.threatsBefore.isNotEmpty() || review.threatsAfter.isNotEmpty()) {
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

    if (review.think.isNotBlank()) {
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

    if (review.compare.isNotEmpty()) {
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                        Text(
                            row.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            row.played,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = playedColor,
                            modifier = Modifier.width(56.dp),
                        )
                        Text(
                            row.best,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            ),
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

    review.concept?.let { concept ->
        ExpandableCoachSection(
            key = "concept_${review.ply}",
            title = "Key concept: ${concept.name}",
            subtitle = "How to spot it & next-game habit",
            icon = Icons.Outlined.School,
            initiallyExpanded = false,
            accentColor = c.brilliant,
            role = SurfaceRole.Raised,
            testTag = "coach_section_concept",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                Text(
                    concept.idea,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textPrimary,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "How to spot it",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.info,
                    )
                    Text(
                        concept.spot,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "Next-game habit",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent,
                    )
                    Text(
                        concept.habit,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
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
internal fun ExpandableCoachSection(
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

