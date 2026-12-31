package com.chesscoach.app.ui.train

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.state.TrainSection
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

@Composable
fun TrainScreen(
    state: TrainUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors

    StudioScaffold(
        topBar = {
            StudioTopBar(
                title = "Train",
                subtitle = "Puzzles, openings, quiz & drills",
                onBack = actions::onBack,
                actions = {
                    StudioIconButton(
                        onClick = actions::onOpenSettings,
                        contentDescription = "Settings",
                        icon = Icons.Outlined.Settings,
                        modifier = Modifier.testTag("train_settings_button"),
                    )
                },
            )
        },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Section selector strip (invariant compact visuals, >= 48 dp hit targets)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.Space2xs),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                state.tabs.forEach { tab ->
                    val selected = state.section == tab.section
                    val text = if (tab.badgeCount > 0) "${tab.label} (${tab.badgeCount})" else tab.label
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(34.dp)
                            .studioSurface(
                                role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                shape = RoundedCornerShape(spec.shapes.sm),
                                borderWidth = StudioMetrics.Hairline,
                                overrideBorderColor = if (selected) c.accent.copy(alpha = 0.7f) else c.border,
                            )
                            .clickable { actions.onSelectSection(tab.section) }
                            .padding(horizontal = StudioMetrics.SpaceMd)
                            .testTag("train_tab_${tab.section.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) c.accent else c.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
            StudioDivider()

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (state.section) {
                    TrainSection.PUZZLES -> PuzzlesPanel(state = state, actions = actions)
                    TrainSection.REPERTOIRE -> RepertoirePanel(state = state, actions = actions)
                    TrainSection.QUIZ -> QuizPanel(state = state, actions = actions)
                    TrainSection.MISTAKES -> MistakeDeckPanel(state = state, actions = actions)
                    TrainSection.THREATS -> ThreatDeckPanel(state = state, actions = actions)
                    TrainSection.OPENINGS -> OpeningRepairPanel(state = state, actions = actions)
                }
            }
        }
    }
}
