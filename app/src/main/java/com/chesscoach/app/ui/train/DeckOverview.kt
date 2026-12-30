package com.chesscoach.app.ui.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.ThreatsAgainstDto
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

/** Crisp reusable deck overview when no active drill card is running. */

@Composable
internal fun DeckOverviewState(
    icon: ImageVector,
    title: String,
    description: String,
    footnote: String? = null,
    dueCount: Int,
    activeCount: Int,
    onReviewDue: () -> Unit,
    onPractiseAll: () -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(StudioMetrics.SpaceLg),
        contentAlignment = Alignment.Center,
    ) {
        if (activeCount == 0) {
            StudioEmptyState(
                icon = icon,
                title = title,
                description = description,
            )
        } else {
            StudioCard(
                role = SurfaceRole.Surface,
                padding = StudioMetrics.SpaceLg,
                modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                    StudioBadge(
                        text = if (dueCount > 0) "$dueCount due" else "$activeCount active",
                        highlighted = dueCount > 0,
                    )
                }
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                )
                if (!footnote.isNullOrBlank()) {
                    Text(
                        footnote,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        modifier = Modifier.padding(top = StudioMetrics.SpaceXs),
                    )
                }
                Row(
                    modifier = Modifier.padding(top = StudioMetrics.SpaceMd),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    if (dueCount > 0) {
                        StudioButton(
                            label = "Review due ($dueCount)",
                            variant = StudioButtonVariant.Primary,
                            compact = true,
                            onClick = onReviewDue,
                        )
                    }
                    StudioButton(
                        label = "Practise now",
                        variant = if (dueCount == 0) StudioButtonVariant.Primary else StudioButtonVariant.Secondary,
                        compact = true,
                        onClick = onPractiseAll,
                    )
                }
            }
        }
    }
}

/** Mistake deck practice (spaced repetition 1d/3d/7d/retired; never changes rating or streak). */
