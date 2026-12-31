package com.chesscoach.app.ui.train

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.OpeningMoveEvalDto
import com.chesscoach.app.state.OpeningPunishUiState
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioColorTokens
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

internal fun severityColor(severity: String, c: StudioColorTokens): Color = when (severity) {
    "repertoire", "best" -> c.accent
    "book", "ok" -> c.book
    "sound" -> c.info
    "inaccuracy" -> c.warning
    "tactical_blunder", "trap_blunder", "mate_blunder", "blunder" -> c.danger
    else -> c.textSecondary
}

internal fun severityIcon(severity: String): ImageVector = when (severity) {
    "repertoire", "best" -> Icons.Outlined.CheckCircle
    "book", "ok" -> Icons.AutoMirrored.Outlined.MenuBook
    "sound" -> Icons.Outlined.Info
    "inaccuracy" -> Icons.Outlined.WarningAmber
    "tactical_blunder", "trap_blunder", "mate_blunder", "blunder" -> Icons.Outlined.ErrorOutline
    else -> Icons.Outlined.Info
}

internal fun severityBadgeLabel(severity: String): String = when (severity) {
    "repertoire" -> "REPERTOIRE"
    "book" -> "BOOK"
    "sound" -> "DEVIATION"
    "inaccuracy" -> "INACCURACY"
    "tactical_blunder" -> "BLUNDER"
    "trap_blunder" -> "TRAP"
    "mate_blunder" -> "MATE!"
    "best" -> "BEST"
    "ok" -> "PLAYABLE"
    "blunder" -> "BLUNDER"
    else -> severity.uppercase()
}

@Composable
internal fun OpeningModeHeader(
    title: String,
    eco: String,
    badgeLabel: String? = null,
    badgeHighlighted: Boolean = false,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    val c = LocalThemeSpec.current.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = StudioMetrics.SpaceXs, vertical = StudioMetrics.Space2xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
    ) {
        StudioIconButton(
            onClick = onBack,
            contentDescription = "Back to Opening Trainer hub",
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            modifier = Modifier.testTag("opening_back_to_hub"),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                if (eco.isNotBlank()) {
                    StudioBadge(text = eco, highlighted = true)
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!badgeLabel.isNullOrBlank()) {
            StudioBadge(text = badgeLabel, highlighted = badgeHighlighted)
        }
        trailing?.invoke()
    }
}

@Composable
internal fun OpeningEvalFeedbackCard(
    eval: OpeningMoveEvalDto,
    punishState: OpeningPunishUiState,
    activePunishStep: Int,
    onAnalyzePunish: (() -> Unit)? = null,
    onSelectPunishStep: (Int) -> Unit = {},
    onClearPunishPreview: () -> Unit = {},
    onStepRefutation: (() -> Unit)? = null,
    onUndo: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val tint = severityColor(eval.severity, c)

    StudioCard(
        role = SurfaceRole.Raised,
        padding = StudioMetrics.SpaceMd,
        modifier = modifier
            .fillMaxWidth()
            .testTag("opening_eval_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                Icon(
                    imageVector = severityIcon(eval.severity),
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(StudioMetrics.IconSm),
                )
                Text(
                    text = eval.title.ifBlank { severityBadgeLabel(eval.severity) },
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                StudioBadge(
                    text = severityBadgeLabel(eval.severity),
                    accentColor = tint,
                )
            }

            if (eval.explanation.isNotBlank()) {
                Text(
                    text = eval.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }

            if (eval.bestSan.isNotBlank() && eval.severity != "repertoire") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    Text(
                        text = "Main move:",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                    )
                    StudioBadge(text = eval.bestSan, accentColor = c.accent)
                    if (eval.threatSan.isNotBlank()) {
                        Text(
                            text = "Threat:",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                        StudioBadge(text = eval.threatSan, accentColor = c.danger)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onUndo != null) {
                    StudioButton(
                        label = "Take back",
                        onClick = onUndo,
                        variant = StudioButtonVariant.Secondary,
                        compact = true,
                        modifier = Modifier.testTag("opening_take_back_button"),
                    )
                }
                if (onStepRefutation != null && eval.refutationUcis.isNotEmpty()) {
                    StudioButton(
                        label = "Show trap line",
                        onClick = onStepRefutation,
                        variant = StudioButtonVariant.Danger,
                        icon = Icons.Outlined.Bolt,
                        compact = true,
                        modifier = Modifier.testTag("opening_show_trap_line_button"),
                    )
                }
                if (onAnalyzePunish != null && eval.severity != "repertoire") {
                    val isLoading = punishState is OpeningPunishUiState.Loading
                    StudioButton(
                        label = if (isLoading) "Analyzing…" else "Punish line",
                        onClick = onAnalyzePunish,
                        variant = StudioButtonVariant.Subtle,
                        icon = if (isLoading) null else Icons.Outlined.Psychology,
                        enabled = !isLoading,
                        compact = true,
                        modifier = Modifier.testTag("opening_analyze_punish_button"),
                    )
                }
            }

            when (punishState) {
                OpeningPunishUiState.Idle -> Unit
                is OpeningPunishUiState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                        modifier = Modifier.padding(top = StudioMetrics.Space2xs),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = c.accent,
                        )
                        Text(
                            text = "Checking Stockfish refutation…",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                    }
                }
                OpeningPunishUiState.EngineWarming -> {
                    Text(
                        text = "Stockfish is still warming up—instant C++17 check shown above.",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                    )
                }
                is OpeningPunishUiState.Error -> {
                    Text(
                        text = punishState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.danger,
                    )
                }
                is OpeningPunishUiState.Ready -> {
                    val res = punishState.result
                    Column(
                        verticalArrangement = Arrangement.spacedBy(StudioMetrics.Space2xs),
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioSurface(
                                role = SurfaceRole.Inset,
                                shape = RoundedCornerShape(spec.shapes.sm),
                                borderWidth = StudioMetrics.Hairline,
                            )
                            .padding(StudioMetrics.SpaceSm),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                        ) {
                            Text(
                                text = "Stockfish:",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textPrimary,
                            )
                            StudioBadge(
                                text = "${res.evalBeforeText} → ${res.evalAfterText}",
                                accentColor = if (res.cpSwing >= 150) c.danger else if (res.cpSwing >= 60) c.warning else c.info,
                            )
                            if (res.bestAltSan.isNotBlank()) {
                                Text(
                                    text = "Best: ${res.bestAltSan}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = c.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (res.punishSans.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.Space2xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                res.punishSans.forEachIndexed { idx, san ->
                                    val selected = activePunishStep == idx
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(30.dp)
                                            .studioSurface(
                                                role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                                shape = RoundedCornerShape(spec.shapes.sm),
                                                borderWidth = StudioMetrics.Hairline,
                                                overrideBorderColor = if (selected) c.accent else c.border,
                                            )
                                            .clickable { onSelectPunishStep(idx) }
                                            .padding(horizontal = StudioMetrics.SpaceSm)
                                            .testTag("opening_punish_step_$idx"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = san,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (selected) c.accent else c.textPrimary,
                                        )
                                    }
                                }
                                if (activePunishStep >= 0) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(30.dp)
                                            .studioSurface(
                                                role = SurfaceRole.High,
                                                shape = RoundedCornerShape(spec.shapes.sm),
                                                borderWidth = StudioMetrics.Hairline,
                                            )
                                            .clickable { onClearPunishPreview() }
                                            .padding(horizontal = StudioMetrics.SpaceSm),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Live",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = c.textSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
