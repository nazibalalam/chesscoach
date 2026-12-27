package com.chesscoach.app.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.ListAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.AskChatItem
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.nativebridge.ReviewDto
import com.chesscoach.app.nativebridge.SessionSnapshot
import com.chesscoach.app.ui.components.EvalGraph
import com.chesscoach.app.ui.components.isFlaggedCls
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.simpleHtmlToAnnotated
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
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
                    Text("Best moves", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    StudioBadge(text = pa.evalText, highlighted = true)
                }
                if (pa.words.isNotBlank()) {
                    Text(pa.words, style = MaterialTheme.typography.bodySmall, color = c.textSecondary)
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

    summary.sides.forEach { sd ->
        StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(sd.playerName, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                StudioBadge(text = "${sd.accuracy.toInt()}% accuracy", highlighted = true)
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

@Composable
private fun MoveReviewContent(
    review: ReviewDto,
    hasSummary: Boolean,
    actions: PlayReviewActions,
) {
    val c = LocalThemeSpec.current.colors
    val badgeCol = moveClassColor(review.cls, review.color)
    val evalLine = when {
        review.evalAfterPlain.isBlank() -> ""
        review.evalBeforePlain.isNotBlank() && review.evalBeforePlain != review.evalAfterPlain && isFlaggedCls(review.cls) ->
            "${review.evalBeforePlain} → ${review.evalAfterPlain}"
        else -> review.evalAfterPlain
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
            Text(
                review.special,
                style = MaterialTheme.typography.labelSmall,
                color = badgeCol,
                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
            )
        }
        if (review.summary.isNotBlank()) {
            Text(
                review.summary,
                style = MaterialTheme.typography.bodyMedium,
                color = c.textPrimary,
                modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
            )
        }

        if (review.what.isNotEmpty() || review.why.isNotEmpty() || review.fix.isNotEmpty() || review.idea.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(top = StudioMetrics.SpaceSm),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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

        if (review.terms.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(top = StudioMetrics.SpaceSm),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                review.terms.forEach { t ->
                    Text("${t.title}: ${t.text}", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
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
            StudioButton(label = "Arrows", compact = true, onClick = actions::onToggleArrows)
            if (hasSummary) {
                StudioButton(label = "Summary", compact = true, variant = StudioButtonVariant.Subtle, onClick = actions::onShowSummary)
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
            icon = Icons.Outlined.ListAlt,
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
