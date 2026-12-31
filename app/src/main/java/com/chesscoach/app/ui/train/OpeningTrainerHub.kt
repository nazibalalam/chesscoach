package com.chesscoach.app.ui.train

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.OpeningFamilyDto
import com.chesscoach.app.nativebridge.OpeningHubDto
import com.chesscoach.app.state.OpeningSparStyle
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioSectionHeader
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

private enum class SideFilter(val label: String) {
    ALL("All"),
    WHITE("White"),
    BLACK("Black"),
    DUE("Due"),
    MASTERED("Mastered"),
}

@Composable
internal fun OpeningTrainerHub(
    hub: OpeningHubDto,
    blunderCheckEnabled: Boolean,
    onToggleBlunderCheck: (Boolean) -> Unit,
    onOpenFamily: (OpeningFamilyDto, OpeningSparStyle) -> Unit,
    onStartTraps: (String) -> Unit,
    onStartQuizzes: (String) -> Unit,
    onStartConcepts: (String) -> Unit,
    onResetProgress: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    var sideFilter by rememberSaveable { mutableStateOf(SideFilter.ALL) }
    var categoryFilter by rememberSaveable { mutableStateOf("All") }
    var confirmReset by remember { mutableStateOf(false) }

    val categories = remember(hub.families) {
        listOf("All") + hub.families.map { it.category }.filter { it.isNotBlank() }.distinct()
    }

    val filtered = remember(hub.families, sideFilter, categoryFilter) {
        hub.families.filter { fam ->
            val matchSide = when (sideFilter) {
                SideFilter.ALL -> true
                SideFilter.WHITE -> fam.side == 0
                SideFilter.BLACK -> fam.side == 1
                SideFilter.DUE -> fam.isDue
                SideFilter.MASTERED -> fam.isMastered
            }
            val matchCat = categoryFilter == "All" || fam.category == categoryFilter
            matchSide && matchCat
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset opening progress?") },
            text = { Text("This clears mastery stages, trap streaks, quiz scores, and concept stats stored in your progress file.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        onResetProgress()
                    },
                    modifier = Modifier.testTag("opening_reset_confirm_button"),
                ) { Text("Reset", color = c.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(StudioMetrics.SpaceMd),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
    ) {
        // Summary strip backed strictly by C++17 progress.txt + ECO book stats
        item(key = "summary") {
            StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
                Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Opening Trainer",
                                style = MaterialTheme.typography.titleMedium,
                                color = c.textPrimary,
                            )
                            Text(
                                text = if (hub.bookPositionCount > 0) {
                                    "${hub.bookPositionCount} ECO book positions indexed"
                                } else {
                                    "Pure C++17 ECO book & trap engine"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textMuted,
                            )
                        }
                        if (hub.dueCount > 0) {
                            StudioBadge(text = "${hub.dueCount} due", accentColor = c.warning)
                        } else {
                            StudioBadge(
                                text = "${hub.masteredCount}/${hub.totalFamilies}",
                                highlighted = hub.masteredCount > 0,
                            )
                        }
                    }

                    val progressFrac = if (hub.totalFamilies > 0) {
                        hub.masteredCount.toFloat() / hub.totalFamilies.toFloat()
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progressFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = c.accent,
                        trackColor = c.border.copy(alpha = 0.4f),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    ) {
                        MiniStatTile(
                            label = "Traps",
                            value = "${hub.trapsSolved}/${hub.trapsTotal}",
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatTile(
                            label = "Streak",
                            value = "${hub.trapStreak}",
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatTile(
                            label = "Quiz",
                            value = if (hub.quizAttempts > 0) "${hub.quizAccuracyPct}%" else "—",
                            modifier = Modifier.weight(1f),
                        )
                        MiniStatTile(
                            label = "Concepts",
                            value = if (hub.conceptAttempts > 0) "${hub.conceptAccuracyPct}%" else "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Four brain-teasing mode quick launchers
        item(key = "modes") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                StudioSectionHeader(title = "BRAIN-TEASING MODES")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    ModeLaunchCard(
                        title = "Surprise Spar",
                        subtitle = "ECO branches",
                        icon = Icons.Outlined.Shuffle,
                        badge = "${hub.totalFamilies}",
                        onClick = {
                            val target = hub.families.firstOrNull { it.isDue }
                                ?: hub.families.firstOrNull()
                            if (target != null) onOpenFamily(target, OpeningSparStyle.SURPRISE)
                        },
                        modifier = Modifier.weight(1f).testTag("opening_mode_surprise_spar"),
                    )
                    ModeLaunchCard(
                        title = "Trap Drills",
                        subtitle = "Avoid & punish",
                        icon = Icons.Outlined.Bolt,
                        badge = "${hub.trapsTotal}",
                        onClick = { onStartTraps("") },
                        modifier = Modifier.weight(1f).testTag("opening_mode_traps"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    ModeLaunchCard(
                        title = "Move Quiz",
                        subtitle = "Best vs blunder",
                        icon = Icons.Outlined.Quiz,
                        badge = "${hub.quizTotal}",
                        onClick = { onStartQuizzes("") },
                        modifier = Modifier.weight(1f).testTag("opening_mode_quiz"),
                    )
                    ModeLaunchCard(
                        title = "Concept Check",
                        subtitle = "Why it works",
                        icon = Icons.Outlined.Lightbulb,
                        badge = "${hub.conceptTotal}",
                        onClick = { onStartConcepts("") },
                        modifier = Modifier.weight(1f).testTag("opening_mode_concepts"),
                    )
                }
            }
        }

        // Instant blunder-check toggle & reset
        item(key = "settings_row") {
            StudioCard(role = SurfaceRole.Raised, padding = StudioMetrics.SpaceMd) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = if (blunderCheckEnabled) c.accent else c.textMuted,
                        modifier = Modifier.size(StudioMetrics.IconMd),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Instant blunder & trap checks",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "0ms C++17 SEE, mate & trap detection on every move",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textMuted,
                        )
                    }
                    Switch(
                        checked = blunderCheckEnabled,
                        onCheckedChange = onToggleBlunderCheck,
                        modifier = Modifier.testTag("opening_blunder_check_toggle"),
                    )
                }
            }
        }

        // Filters
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                StudioSectionHeader(
                    title = "OPENING FAMILIES (${filtered.size})",
                    trailing = {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { confirmReset = true }
                                .padding(horizontal = StudioMetrics.SpaceXs)
                                .testTag("opening_reset_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Reset opening progress",
                                    tint = c.textMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.textMuted,
                                )
                            }
                        }
                    },
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    SideFilter.entries.forEach { sf ->
                        FilterChipPill(
                            label = sf.label,
                            selected = sideFilter == sf,
                            onClick = { sideFilter = sf },
                            tag = "opening_side_${sf.name.lowercase()}",
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    categories.forEach { cat ->
                        FilterChipPill(
                            label = cat,
                            selected = categoryFilter == cat,
                            onClick = { categoryFilter = cat },
                            tag = "opening_cat_${cat.lowercase()}",
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item(key = "empty") {
                StudioCard(role = SurfaceRole.Inset, padding = StudioMetrics.SpaceLg) {
                    Text(
                        text = "No opening families match the active filters.",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { fam ->
                OpeningFamilyCard(
                    family = fam,
                    onLearn = { onOpenFamily(fam, OpeningSparStyle.LEARN) },
                    onSpar = { onOpenFamily(fam, OpeningSparStyle.SPAR) },
                    onTraps = if (fam.trapCount > 0) ({ onStartTraps(fam.id) }) else null,
                )
            }
        }

        item(key = "bottom_pad") { Spacer(Modifier.height(StudioMetrics.SpaceSm)) }
    }
}

@Composable
private fun MiniStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    Column(
        modifier = modifier
            .studioSurface(
                role = SurfaceRole.Inset,
                shape = RoundedCornerShape(spec.shapes.sm),
                borderWidth = StudioMetrics.Hairline,
            )
            .padding(vertical = StudioMetrics.SpaceXs, horizontal = StudioMetrics.Space2xs),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = MonoFontFamily,
                fontFeatureSettings = "tnum",
            ),
            color = c.textPrimary,
            maxLines = 1,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = c.textMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun ModeLaunchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badge: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalThemeSpec.current.colors
    StudioCard(
        role = SurfaceRole.Surface,
        padding = StudioMetrics.SpaceMd,
        onClick = onClick,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = c.accent,
                    modifier = Modifier.size(StudioMetrics.IconMd),
                )
                StudioBadge(text = badge, highlighted = true)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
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
            .clickable(onClick = onClick)
            .padding(horizontal = StudioMetrics.SpaceMd)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) c.accent else c.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun OpeningFamilyCard(
    family: OpeningFamilyDto,
    onLearn: () -> Unit,
    onSpar: () -> Unit,
    onTraps: (() -> Unit)?,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val statusBadge = when {
        family.isMastered -> "Mastered" to c.accent
        family.isDue -> "Due" to c.warning
        family.attempts > 0 -> "Stage ${family.stage}/5" to c.accent
        else -> null
    }
    val levelLabel = when (family.difficulty) {
        0 -> "Core"
        1 -> "Club"
        else -> "Sharp"
    }

    StudioCard(
        role = SurfaceRole.Surface,
        padding = StudioMetrics.SpaceMd,
        onClick = onSpar,
        modifier = Modifier.fillMaxWidth().testTag("opening_family_${family.id}"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                val sideFill = if (family.side == 0) {
                    if (spec.isLight) c.surface else c.textPrimary
                } else {
                    if (spec.isLight) c.textPrimary else c.canvas
                }
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(sideFill)
                        .border(1.dp, c.textMuted, CircleShape),
                )
                StudioBadge(text = family.eco, highlighted = true)
                Text(
                    text = family.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (statusBadge != null) {
                    StudioBadge(text = statusBadge.first, accentColor = statusBadge.second)
                }
            }

            Text(
                text = family.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                Text(
                    text = "${if (family.side == 0) "White" else "Black"} · ${family.category} · $levelLabel",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = c.textMuted,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (family.trapCount > 0) {
                    StudioBadge(text = "${family.trapCount} trap${if (family.trapCount == 1) "" else "s"}")
                }
                if (family.sidelines.isNotEmpty()) {
                    StudioBadge(text = "+${family.sidelines.size} var")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                StudioButton(
                    label = "Learn",
                    onClick = onLearn,
                    variant = StudioButtonVariant.Secondary,
                    icon = Icons.Outlined.School,
                    compact = true,
                    modifier = Modifier.weight(1f).testTag("opening_learn_${family.id}"),
                )
                StudioButton(
                    label = "Spar",
                    onClick = onSpar,
                    variant = StudioButtonVariant.Primary,
                    icon = Icons.Outlined.Shuffle,
                    compact = true,
                    modifier = Modifier.weight(1f).testTag("opening_spar_${family.id}"),
                )
                if (onTraps != null) {
                    StudioButton(
                        label = "Traps",
                        onClick = onTraps,
                        variant = StudioButtonVariant.Subtle,
                        icon = Icons.Outlined.Bolt,
                        compact = true,
                        modifier = Modifier.testTag("opening_traps_${family.id}"),
                    )
                }
            }
        }
    }
}
