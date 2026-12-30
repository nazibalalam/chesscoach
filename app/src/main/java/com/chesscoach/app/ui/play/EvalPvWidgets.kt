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
internal fun EvalComparisonCard(
    evalBefore: String,
    evalAfter: String,
    evalBeforePlain: String,
    evalAfterPlain: String,
    wpBefore: Int,
    wpAfter: Int,
    accentColor: Color,
) {
    val c = LocalThemeSpec.current.colors
    val hasBefore = evalBefore.isNotBlank() || evalBeforePlain.isNotBlank()
    val hasAfter = evalAfter.isNotBlank() || evalAfterPlain.isNotBlank()
    if (!hasBefore && !hasAfter) return

    StudioCard(
        role = SurfaceRole.Inset,
        padding = StudioMetrics.SpaceSm,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (hasBefore) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    Text(
                        text = "Before",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.width(44.dp),
                    )
                    if (evalBefore.isNotBlank()) {
                        StudioBadge(text = evalBefore)
                    }
                    val beforeDesc = normalizeSentenceSpacing(evalBeforePlain)
                    if (beforeDesc.isNotBlank() && beforeDesc != evalBefore) {
                        Text(
                            text = beforeDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (hasAfter) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    Text(
                        text = if (hasBefore) "After" else "Eval",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.width(44.dp),
                    )
                    if (evalAfter.isNotBlank()) {
                        StudioBadge(text = evalAfter, accentColor = accentColor)
                    }
                    val afterDesc = normalizeSentenceSpacing(evalAfterPlain)
                    if (afterDesc.isNotBlank() && afterDesc != evalAfter) {
                        Text(
                            text = afterDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (wpBefore >= 0 && wpAfter >= 0 && abs(wpBefore - wpAfter) >= 2) {
                val delta = wpAfter - wpBefore
                val deltaText = if (delta < 0) {
                    "${abs(delta)}% lower win chance"
                } else {
                    "+$delta% higher win chance"
                }
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (delta < 0) accentColor else c.accent,
                    modifier = Modifier.padding(start = 52.dp),
                )
            }
        }
    }
}

@Composable
internal fun PvStepsList(
    steps: List<PvStepDto>,
    accentColor: Color,
    stepTagPrefix: String,
    interactive: Boolean = true,
    onStepClick: (Int) -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        steps.forEachIndexed { idx, step ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = StudioMetrics.MinTouchTarget)
                    .then(if (interactive) Modifier.clickable { onStepClick(idx) } else Modifier)
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs)
                    .testTag("${stepTagPrefix}_$idx"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                if (interactive) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = "Preview ${step.moveLabel} on board",
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    ) {
                        StudioBadge(text = step.moveLabel, accentColor = accentColor)
                    }
                    if (step.note.isNotBlank()) {
                        Text(
                            text = normalizeSentenceSpacing(step.note),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textPrimary,
                        )
                    }
                }
            }
            if (idx < steps.lastIndex) {
                StudioDivider()
            }
        }
    }
}

