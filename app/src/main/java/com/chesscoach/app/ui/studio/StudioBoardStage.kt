package com.chesscoach.app.ui.studio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.theme.StudioMetrics
import kotlin.math.min

/**
 * Shared adaptive board layout contract used by Play & Review, Train, Quiz,
 * and Lesson Reader (Phases 2–3).
 *
 * - Compact / portrait windows: crisp board stacked above the panel.
 * - Wide / landscape windows (>= 680 dp): side-by-side Board + Panel split.
 */
@Composable
fun StudioBoardStage(
    modifier: Modifier = Modifier,
    wideBreakpoint: Dp = 680.dp,
    portraitBoardFraction: Float = 0.50f,
    board: @Composable (boardSide: Dp) -> Unit,
    toolbar: (@Composable () -> Unit)? = null,
    panel: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().clipToBounds()) {
        val isWide = maxWidth >= wideBreakpoint
        if (isWide) {
            val boardSide = min(
                (maxWidth.value * 0.56f) - 24f,
                maxHeight.value - 24f,
            ).coerceAtLeast(160f).dp
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(StudioMetrics.SpaceMd),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceLg),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(boardSide),
                    contentAlignment = Alignment.Center,
                ) {
                    board(boardSide)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds(),
                    verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    toolbar?.invoke()
                    Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        panel()
                    }
                }
            }
        } else {
            val boardSide = min(
                maxWidth.value - 24f,
                maxHeight.value * portraitBoardFraction,
            ).coerceAtLeast(140f).dp
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                    contentAlignment = Alignment.Center,
                ) {
                    board(boardSide)
                }
                toolbar?.invoke()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clipToBounds(),
                ) {
                    panel()
                }
            }
        }
    }
}
