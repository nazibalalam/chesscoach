package com.chesscoach.app.ui.settings

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.ui.components.MiniBoardPreview
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioListRow
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.studio.StudioTopBar
import com.chesscoach.app.ui.theme.AccentOption
import com.chesscoach.app.ui.theme.BackdropSpec
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.SurfaceStyle
import com.chesscoach.app.ui.theme.ThemeRegistry
import com.chesscoach.app.ui.theme.ThemeSpec
import com.chesscoach.app.ui.theme.studioSurface

private fun levelLabel(level: Int): String = when (level) {
    0 -> "Beginner"
    1 -> "Intermediate"
    else -> "Advanced"
}

@Composable
fun SettingsScreen(
    state: SettingsUiState,
    actions: SettingsActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val st = state.settings
    val currentAccent = AccentOption.fromId(st.accentId)
    val currentBoard = BoardPalette.fromId(st.boardPaletteId)
    val activeThemeId = state.activeThemeId
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dynamicPreviewScheme = remember(context, systemDark) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (systemDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }
    val allThemeSpecs = remember(systemDark, dynamicPreviewScheme) {
        ThemeRegistry.allIds.map { id ->
            val base = ThemeRegistry.build(
                rawId = id,
                accent = AccentOption.EMERALD,
                systemDark = systemDark,
                dynamicScheme = dynamicPreviewScheme,
            )
            ThemeRegistry.build(
                rawId = id,
                accent = AccentOption.fromId(base.defaultAccentId),
                systemDark = systemDark,
                dynamicScheme = dynamicPreviewScheme,
            )
        }
    }

    var eloDraft by remember(st.oppElo) { mutableFloatStateOf(st.oppElo.toFloat()) }
    var showImportConfirm by remember { mutableStateOf(false) }

    StudioScaffold(
        topBar = {
            StudioTopBar(
                title = "Settings",
                subtitle = "${levelLabel(st.level)} · ${st.oppElo} Elo · ${spec.label}",
                onBack = actions::onBack,
                backTestTag = "settings_back_button",
            )
        },
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceMd),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            ) {
                // 1. Coaching
                item(key = "coaching") {
                    SettingsGroupCard(
                        title = "Coaching",
                        subtitle = "Tailor feedback depth and hints",
                        icon = Icons.Outlined.School,
                    ) {
                        StudioSegmentedControl(
                            items = listOf(0 to "Beginner", 1 to "Intermediate", 2 to "Advanced"),
                            selected = st.level,
                            onSelect = actions::onSetLevel,
                        )
                        Spacer(Modifier.height(StudioMetrics.Space2xs))
                        SettingsToggleRow(
                            title = "Live coaching after each move",
                            subtitle = "Evaluate each move automatically as you play",
                            checked = st.liveCoaching,
                            onChange = { actions.onUpdateSettings { s -> s.copy(liveCoaching = it) } },
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Show coaching arrows",
                            subtitle = "Highlight stronger moves directly on the board",
                            checked = st.showArrows,
                            onChange = { actions.onUpdateSettings { s -> s.copy(showArrows = it) } },
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Explain chess terms",
                            subtitle = "Include glossary tips inside move explanations",
                            checked = st.explainTerms,
                            onChange = { actions.onUpdateSettings { s -> s.copy(explainTerms = it) } },
                        )
                        StudioDivider()
                        SettingsToggleRow(
                            title = "Confirm move (Play mode)",
                            subtitle = "Ask for confirmation before submitting moves",
                            checked = st.confirmMove,
                            onChange = { actions.onUpdateSettings { s -> s.copy(confirmMove = it) } },
                        )
                    }
                }

                // 2. Opponent
                item(key = "opponent") {
                    val rounded = ((eloDraft / 100f).toInt() * 100).coerceIn(800, 3000)
                    SettingsGroupCard(
                        title = "Opponent",
                        subtitle = "Adjust computer strength for practice games",
                        icon = Icons.Outlined.SportsEsports,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Target strength", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                            StudioBadge(text = "$rounded Elo", highlighted = true)
                        }
                        Slider(
                            value = eloDraft,
                            onValueChange = { eloDraft = it },
                            onValueChangeFinished = {
                                val next = ((eloDraft / 100f).toInt() * 100).coerceIn(800, 3000)
                                actions.onUpdateSettings { s -> s.copy(oppElo = next) }
                            },
                            valueRange = 800f..3000f,
                            colors = SliderDefaults.colors(
                                thumbColor = c.accent,
                                activeTrackColor = c.accent,
                                inactiveTrackColor = c.surfaceHigh,
                            ),
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("800", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            Text("1900", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                            Text("3000", style = MaterialTheme.typography.labelSmall, color = c.textMuted)
                        }
                    }
                }

                // 3. Analysis
                item(key = "analysis") {
                    SettingsGroupCard(
                        title = "Analysis",
                        subtitle = "Search depth for game reviews and hints",
                        icon = Icons.Outlined.Memory,
                    ) {
                        StudioSegmentedControl(
                            items = listOf(10 to "Quick", 12 to "Standard", 16 to "Deep"),
                            selected = st.depth,
                            onSelect = { d -> actions.onUpdateSettings { s -> s.copy(depth = d) } },
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = StudioMetrics.SpaceXs),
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
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (state.engineReady) c.accent else c.warning),
                                )
                                Text(
                                    text = state.engineName.ifBlank { "ChessCoach Core" } +
                                        if (state.engineReady) " · Ready" else " · Starting…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            StudioButton(
                                label = "Restart",
                                compact = true,
                                modifier = Modifier.testTag("settings_restart_engine"),
                                onClick = actions::onRestartEngine,
                            )
                        }
                    }
                }

                // 4. Appearance (declarative live ThemeSpec previews + invariant board skins)
                item(key = "appearance") {
                    SettingsGroupCard(
                        title = "Appearance",
                        subtitle = "Same compact layout across every theme and board skin",
                        icon = Icons.Outlined.Palette,
                    ) {
                        Text("Theme skin", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            allThemeSpecs.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    pair.forEach { previewSpec ->
                                        ThemePreviewTile(
                                            preview = previewSpec,
                                            selected = previewSpec.id == activeThemeId,
                                            onClick = { actions.onSelectTheme(previewSpec.id, previewSpec.defaultAccentId) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("theme_tile_${previewSpec.id}"),
                                        )
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }

                        if (spec.supportsCustomAccent) {
                            Spacer(Modifier.height(StudioMetrics.SpaceXs))
                            Text("Accent color", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                                AccentOption.allowed.chunked(4).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                    ) {
                                        rowItems.forEach { acc ->
                                            val selected = acc == currentAccent
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                                    .studioSurface(
                                                        role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                                        shape = RoundedCornerShape(spec.shapes.md),
                                                        borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                                        overrideBorderColor = if (selected) acc.color else c.border,
                                                    )
                                                    .clickable { actions.onSelectAccent(acc.id) }
                                                    .padding(vertical = StudioMetrics.SpaceSm, horizontal = StudioMetrics.SpaceXs)
                                                    .testTag("accent_tile_${acc.id}"),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(18.dp)
                                                        .clip(CircleShape)
                                                        .background(acc.color)
                                                        .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    acc.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    ),
                                                    color = if (selected) c.textPrimary else c.textSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        repeat(4 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(StudioMetrics.SpaceXs))
                        Text("Board skin", style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm)) {
                            BoardPalette.allowed.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                                ) {
                                    rowItems.forEach { board ->
                                        val selected = board == currentBoard
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 72.dp)
                                                .studioSurface(
                                                    role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                                                    shape = RoundedCornerShape(spec.shapes.md),
                                                    borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                                                    overrideBorderColor = if (selected) c.accent else c.border,
                                                )
                                                .clickable { actions.onSelectBoard(board.id) }
                                                .padding(StudioMetrics.SpaceSm)
                                                .testTag("board_tile_${board.id}"),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                        ) {
                                            MiniBoardPreview(palette = board, modifier = Modifier.size(38.dp))
                                            Spacer(Modifier.height(StudioMetrics.SpaceXs))
                                            Text(
                                                board.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                ),
                                                color = if (selected) c.accent else c.textSecondary,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                    repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }

                // 5. Data
                item(key = "data") {
                    SettingsGroupCard(
                        title = "Data",
                        subtitle = "Back up or restore saved games, drills, and settings",
                        icon = Icons.Outlined.Storage,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                        ) {
                            StudioButton(
                                label = "Export backup",
                                variant = StudioButtonVariant.Primary,
                                modifier = Modifier.weight(1f).testTag("settings_export_backup"),
                                onClick = actions::onExportBackup,
                            )
                            StudioButton(
                                label = "Import backup",
                                modifier = Modifier.weight(1f).testTag("settings_import_backup"),
                                onClick = { showImportConfirm = true },
                            )
                        }
                    }
                }

                // 6. About
                item(key = "about") {
                    SettingsGroupCard(
                        title = "About",
                        subtitle = "Chess Coach 2.0 · Offline coaching core",
                        icon = Icons.Outlined.Info,
                    ) {
                        StudioListRow(
                            title = "Open-source licenses",
                            subtitle = "Engine & chess piece attribution",
                            onClick = actions::onOpenLicenses,
                            modifier = Modifier.testTag("settings_licenses_row"),
                        )
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                }
            }
        }
    }

    if (showImportConfirm) {
        AlertDialog(
            onDismissRequest = { showImportConfirm = false },
            containerColor = c.surfaceRaised,
            shape = RoundedCornerShape(spec.shapes.lg),
            title = { Text("Import backup?", style = MaterialTheme.typography.titleMedium, color = c.textPrimary) },
            text = {
                Text(
                    "Importing a valid backup replaces your saved games, progress, drill decks, and settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showImportConfirm = false
                        actions.onImportBackup()
                    },
                ) {
                    Text("Choose file", color = c.accent, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportConfirm = false }) {
                    Text("Cancel", color = c.textSecondary)
                }
            },
        )
    }
}

/**
 * Live declarative preview tile rendered directly from [ThemeSpec].
 * Automatically previews future themes (Material You, Hacker, Retro 98) with zero screen changes.
 */
@Composable
private fun ThemePreviewTile(
    preview: ThemeSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeSpec = LocalThemeSpec.current
    val c = activeSpec.colors
    val tileShape = RoundedCornerShape(activeSpec.shapes.md)
    Column(
        modifier = modifier
            .heightIn(min = 84.dp)
            .studioSurface(
                role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                shape = tileShape,
                borderWidth = if (selected) 1.5.dp else StudioMetrics.Hairline,
                overrideBorderColor = if (selected) c.accent else c.border,
            )
            .clickable(onClick = onClick)
            .padding(StudioMetrics.SpaceSm),
        verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
    ) {
        // Mini live UI canvas previewing backdrop, surface style, accent, and corner shape
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .clip(RoundedCornerShape(preview.shapes.sm))
                .border(StudioMetrics.Hairline, preview.colors.border, RoundedCornerShape(preview.shapes.sm)),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when (val bg = preview.backdrop) {
                    is BackdropSpec.Solid -> drawRect(color = bg.color)
                    is BackdropSpec.Scanlines -> {
                        drawRect(color = bg.base)
                        val step = bg.spacingDp.dp.toPx().coerceAtLeast(2f)
                        var y = 0f
                        while (y < size.height) {
                            drawLine(bg.lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            y += step
                        }
                    }
                    is BackdropSpec.AmbientBlur -> {
                        drawRect(color = bg.base)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(bg.primaryOrb, Color.Transparent),
                                center = Offset(size.width * 0.22f, size.height * 0.2f),
                                radius = size.width * 0.65f,
                            ),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(bg.secondaryOrb, Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.85f),
                                radius = size.width * 0.6f,
                            ),
                        )
                    }
                }
                val pad = 6.dp.toPx()
                val cw = size.width - pad * 2
                val ch = size.height - pad * 2
                val radiusPx = preview.shapes.sm.toPx().coerceAtMost(6.dp.toPx())
                drawRoundRect(
                    color = preview.colors.surface,
                    topLeft = Offset(pad, pad),
                    size = Size(cw, ch),
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                )
                when (val st = preview.surfaceStyle) {
                    is SurfaceStyle.FrostedGlass -> {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(st.sheenTop, Color.Transparent),
                                startY = pad,
                                endY = size.height * 0.6f,
                            ),
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                        )
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                    is SurfaceStyle.Beveled3D -> {
                        val b = 1.25.dp.toPx()
                        drawLine(st.highlight, Offset(pad, pad + b / 2f), Offset(pad + cw, pad + b / 2f), b)
                        drawLine(st.highlight, Offset(pad + b / 2f, pad), Offset(pad + b / 2f, pad + ch), b)
                        drawLine(st.shadow, Offset(pad, pad + ch - b / 2f), Offset(pad + cw, pad + ch - b / 2f), b)
                        drawLine(st.shadow, Offset(pad + cw - b / 2f, pad), Offset(pad + cw - b / 2f, pad + ch), b)
                    }
                    is SurfaceStyle.Terminal -> {
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = st.lineWidth.toPx()),
                        )
                    }
                    SurfaceStyle.Flat -> {
                        drawRoundRect(
                            color = preview.colors.border,
                            topLeft = Offset(pad, pad),
                            size = Size(cw, ch),
                            cornerRadius = CornerRadius(radiusPx, radiusPx),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
                // Mini accent pill inside preview card
                drawRoundRect(
                    color = preview.colors.accent,
                    topLeft = Offset(size.width - pad - 24.dp.toPx(), size.height * 0.5f - 5.dp.toPx()),
                    size = Size(18.dp.toPx(), 10.dp.toPx()),
                    cornerRadius = CornerRadius(radiusPx * 0.6f, radiusPx * 0.6f),
                )
                // Mini text lines
                drawRoundRect(
                    color = preview.colors.textPrimary.copy(alpha = 0.85f),
                    topLeft = Offset(pad + 6.dp.toPx(), size.height * 0.5f - 5.dp.toPx()),
                    size = Size(size.width * 0.36f, 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
                drawRoundRect(
                    color = preview.colors.textMuted.copy(alpha = 0.7f),
                    topLeft = Offset(pad + 6.dp.toPx(), size.height * 0.5f + 2.dp.toPx()),
                    size = Size(size.width * 0.24f, 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                preview.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) c.accent else c.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StudioBadge(text = preview.category, highlighted = selected)
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceLg) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceMd),
            modifier = Modifier.padding(bottom = StudioMetrics.SpaceSm),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .studioSurface(
                        role = SurfaceRole.AccentSoft,
                        shape = RoundedCornerShape(spec.shapes.sm),
                        borderWidth = StudioMetrics.Hairline,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(StudioMetrics.IconSm))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    val c = LocalThemeSpec.current.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = StudioMetrics.MinTouchTarget)
            .clickable { onChange(!checked) }
            .padding(vertical = StudioMetrics.Space2xs),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = StudioMetrics.SpaceMd)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = c.textPrimary)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = c.textMuted)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textMuted,
                uncheckedTrackColor = c.surfaceHigh,
                uncheckedBorderColor = c.border,
            ),
        )
    }
}

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = { Text("Open-Source Licenses", style = MaterialTheme.typography.titleMedium, color = c.textPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
            ) {
                Text("Chess Coach 2.0 Core", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Built with Kotlin, Jetpack Compose, AndroidX DataStore, and the embedded offline Chess Coach alpha-beta coaching engine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
                Text("Chess Pieces & Attribution", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                Text(
                    "Board piece vector artwork uses the open-source cburnett chess piece set. Original desktop/native core architecture credits the ChessCoach GPLv3 project.",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = c.accent, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
