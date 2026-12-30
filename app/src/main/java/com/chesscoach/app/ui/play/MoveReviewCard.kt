package com.chesscoach.app.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.TermDto
import com.chesscoach.app.ui.components.LocalMotionPreferences
import com.chesscoach.app.ui.components.normalizeSentenceSpacing
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.moveClassColor
import kotlin.math.roundToInt

@Composable
internal fun MoveReviewContent(
    review: ReviewDto,
    actions: PlayReviewActions,
) {
    val badgeCol = moveClassColor(review.cls, review.color)
    var selectedTerm by remember(review.ply) { mutableStateOf<TermDto?>(null) }

    MoveReviewHeroCard(review = review, badgeCol = badgeCol)

    if (review.alts.isNotEmpty()) {
        TopMovesSection(review = review, actions = actions)
    }

    if (!review.isBest && review.bestSteps.isNotEmpty()) {
        BetterLineSection(review = review, actions = actions)
    }

    val hasWhyDetails = review.terms.isNotEmpty() || review.what.isNotEmpty() ||
        review.why.isNotEmpty() || review.fix.isNotEmpty() || review.idea.isNotEmpty()
    if (hasWhyDetails) {
        AnalysisInsightSection(
            review = review,
            badgeCol = badgeCol,
            onSelectTerm = { selectedTerm = it },
        )
    }

    if (review.threatsBefore.isNotEmpty() || review.threatsAfter.isNotEmpty()) {
        ThreatsSection(review = review)
    }

    if (review.think.isNotBlank()) {
        ThinkSection(review = review)
    }

    if (review.openingName.isNotBlank() || review.openingIdea.isNotBlank() ||
        review.leftBook || review.theoryMoves.isNotEmpty()
    ) {
        OpeningSection(review = review)
    }

    if (review.compare.isNotEmpty()) {
        CompareSection(review = review)
    }

    review.concept?.let { concept ->
        ConceptSection(ply = review.ply, concept = concept)
    }

    selectedTerm?.let { term ->
        GlossaryTermDialog(
            term = term,
            onAsk = {
                selectedTerm = null
                actions.onAskCoach("Explain ${term.title} in this position")
            },
            onDismiss = { selectedTerm = null },
        )
    }
}

@Composable
private fun MoveReviewHeroCard(
    review: ReviewDto,
    badgeCol: Color,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val headerBadge = when {
        review.evalAfter.isNotBlank() -> review.evalAfter
        review.evalAfterPlain.isNotBlank() && review.evalAfterPlain.length <= 18 -> review.evalAfterPlain
        else -> ""
    }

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
    contentPadding: Dp = StudioMetrics.SpaceMd,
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
