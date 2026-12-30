package com.chesscoach.app.ui.play

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedGamesModal(
    games: List<SavedGameRecord>,
    activeGameId: String,
    onDismiss: () -> Unit,
    onOpenGame: (String) -> Unit,
    onRequestDelete: (SavedGameRecord) -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(topStart = spec.shapes.xl, topEnd = spec.shapes.xl),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = StudioMetrics.SpaceLg, vertical = StudioMetrics.SpaceSm),
            verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Saved games",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.textPrimary,
                )
                StudioBadge(text = "${games.size}")
            }

            if (games.isEmpty()) {
                StudioEmptyState(
                    icon = Icons.Outlined.History,
                    title = "No saved games yet",
                    description = "Games you play or import will appear here for review anytime.",
                )
            } else {
                StudioCard(role = SurfaceRole.Surface, padding = 0.dp) {
                    games.forEachIndexed { index, rec ->
                        val active = rec.id == activeGameId
                        val meta = buildList {
                            add(fmt.format(Date(rec.updatedAtMs)))
                            if (rec.result.isNotBlank() && rec.result != "*") add(rec.result)
                            if (rec.assisted) add("Assisted")
                        }.joinToString(" · ")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenGame(rec.id) }
                                .padding(
                                    start = StudioMetrics.SpaceLg,
                                    end = StudioMetrics.SpaceXs,
                                    top = StudioMetrics.SpaceSm,
                                    bottom = StudioMetrics.SpaceSm,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    Text(
                                        rec.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (active) c.accent else c.textPrimary,
                                        maxLines = 1,
                                    )
                                    if (active) {
                                        StudioBadge(text = "Open", highlighted = true)
                                    }
                                }
                                Text(
                                    meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                    maxLines = 1,
                                )
                            }
                            IconButton(onClick = { onRequestDelete(rec) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete game",
                                    tint = c.textMuted,
                                    modifier = Modifier.size(StudioMetrics.IconSm),
                                )
                            }
                        }
                        if (index < games.lastIndex) {
                            StudioDivider()
                        }
                    }
                }
            }

            Spacer(Modifier.height(StudioMetrics.SpaceSm))
        }
    }
}
