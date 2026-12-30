package com.chesscoach.app.ui.play

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.PlayPanelTab
import com.chesscoach.app.data.SavedGameRecord
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.PromotionPickerDialog
import com.chesscoach.app.ui.components.VerticalEvalBar
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioDivider
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioScaffold
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface

/**
 * Ground-up pure Play & Review screen.
 * Driven strictly by [PlayReviewUiState] + [PlayReviewActions] and built on
 * [StudioScaffold] + adaptive [StudioBoardStage] (phone stack / tablet split).
 */
@Composable
fun PlayReviewScreen(
    state: PlayReviewUiState,
    actions: PlayReviewActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val snap = state.snapshot

    var showMenu by remember { mutableStateOf(false) }
    var showModeSheet by remember { mutableStateOf(false) }
    var showDelayDialog by remember { mutableStateOf(false) }
    var showResignConfirm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<SavedGameRecord?>(null) }
    var askSelectedCategory by rememberSaveable { mutableIntStateOf(0) }

    val statusText = remember(
        snap,
        state.engineThinking,
        state.opponentError,
        state.autoPlayEngines,
        state.customMoveForEngine,
    ) {
        playStatusLabel(
            snap = snap,
            engineThinking = state.engineThinking,
            opponentError = state.opponentError,
            autoPlayEngines = state.autoPlayEngines,
            customMoveForEngine = state.customMoveForEngine,
        )
    }
    val subtitle = remember(snap, statusText) {
        buildList {
            if (snap.isVariation) add("Variation")
            add(statusText)
            when {
                state.customMoveForEngine && snap.isEngineTurn -> add("Custom")
                snap.assisted -> add("Assisted")
                snap.whiteIsEngine != snap.blackIsEngine && !snap.gameOver && state.activeFocus != null ->
                    add(state.activeFocus.shortPrompt)
            }
        }.joinToString(" · ")
    }

    val hasSummaryActions = (state.summary?.hasAnyReview == true) ||
        (!snap.allReviewed && snap.totalPlies > 0) ||
        state.gameMistakeCount > 0
    val hasMovesActions = snap.inVariation || (!snap.allReviewed && snap.totalPlies > 0)
    val showBottomBubbles = when (state.panelTab) {
        PlayPanelTab.SUMMARY -> hasSummaryActions
        PlayPanelTab.COACH -> true
        PlayPanelTab.MOVES -> hasMovesActions
        PlayPanelTab.ASK -> true
    }

    StudioScaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Surface, shape = RectangleShape, borderWidth = 0.dp)
                    .statusBarsPadding()
                    .clipToBounds(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = StudioMetrics.TopBarHeight)
                        .padding(start = StudioMetrics.SpaceXs, end = StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = actions::onBack,
                        modifier = Modifier.testTag("play_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = c.textPrimary,
                            modifier = Modifier.size(StudioMetrics.IconMd),
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(spec.shapes.sm))
                            .clickable { actions.onOpenGamesSheet(true) }
                            .padding(horizontal = StudioMetrics.SpaceXs, vertical = 4.dp)
                            .testTag("play_games_title_button"),
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = snap.gameTitle.ifBlank { "Analysis" },
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.opponentError != null) c.danger else if (state.customMoveForEngine) c.accent else c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Sibling in topBar Row so 48dp touch target fits cleanly inside 56dp without colliding with subtitle/banners
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showModeSheet = true }
                            .testTag("mode_switch_chip"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(spec.shapes.xl))
                                .background(if (snap.hasEngineSide) c.accentSoft else c.inset)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = modeBadgeLabel(snap),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (snap.hasEngineSide) c.accent else c.textSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                    StudioIconButton(
                        onClick = { actions.onOpenNewGameSheet(true) },
                        contentDescription = "New game",
                        icon = Icons.Default.Add,
                        highlighted = true,
                        modifier = Modifier.testTag("play_new_game_button"),
                    )
                    Box {
                        StudioIconButton(
                            onClick = { showMenu = true },
                            contentDescription = "Game menu",
                            icon = Icons.Default.MoreVert,
                            modifier = Modifier.testTag("play_menu_button"),
                        )
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = c.surfaceRaised,
                        ) {
                            DropdownMenuItem(
                                text = { Text("Change mode / players", color = c.textPrimary) },
                                onClick = { showMenu = false; showModeSheet = true },
                                modifier = Modifier.testTag("menu_change_mode"),
                            )
                            DropdownMenuItem(
                                text = { Text("Example games", color = c.textPrimary) },
                                onClick = { showMenu = false; actions.onOpenExampleGames() },
                                modifier = Modifier.testTag("menu_example_games"),
                            )
                            StudioDivider()
                            DropdownMenuItem(
                                text = { Text("Save PGN", color = c.textPrimary) },
                                onClick = { showMenu = false; actions.onSavePgn(false) },
                            )
                            DropdownMenuItem(
                                text = { Text("Export annotated PGN", color = c.textPrimary) },
                                onClick = { showMenu = false; actions.onSavePgn(true) },
                            )
                            DropdownMenuItem(
                                text = { Text("Share PGN", color = c.textPrimary) },
                                onClick = { showMenu = false; actions.onSharePgn() },
                            )
                            DropdownMenuItem(
                                text = { Text("Copy FEN", color = c.textPrimary) },
                                onClick = { showMenu = false; actions.onCopyFen() },
                                modifier = Modifier.testTag("menu_copy_fen"),
                            )
                            DropdownMenuItem(
                                text = { Text("Copy PGN", color = c.textPrimary) },
                                onClick = { showMenu = false; actions.onCopyPgn() },
                                modifier = Modifier.testTag("menu_copy_pgn"),
                            )
                            if (state.unfinishedPlay) {
                                StudioDivider()
                                DropdownMenuItem(
                                    text = { Text("Resign", color = c.danger) },
                                    onClick = { showMenu = false; showResignConfirm = true },
                                )
                            }
                            StudioDivider()
                            DropdownMenuItem(
                                text = { Text("Delete game", color = c.danger) },
                                onClick = {
                                    showMenu = false
                                    state.savedGames.firstOrNull { it.id == snap.gameId }?.let { deleteTarget = it }
                                },
                            )
                        }
                    }
                    StudioIconButton(
                        onClick = actions::onOpenSettings,
                        contentDescription = "Settings",
                        icon = Icons.Outlined.Settings,
                        modifier = Modifier.testTag("play_settings_button"),
                    )
                }
                StudioDivider()
            }
        },
        bottomBar = if (showBottomBubbles) {
            {
                if (state.panelTab == PlayPanelTab.ASK) {
                    AskQuestionTray(
                        selectedCategory = askSelectedCategory,
                        onSelectCategory = { askSelectedCategory = it },
                        loading = state.askLoading,
                        onSend = actions::onAskCoach,
                    )
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        StudioDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                        when (state.panelTab) {
                            PlayPanelTab.SUMMARY -> {
                                if (!snap.allReviewed && snap.totalPlies > 0) {
                                    ActionBubblePill(
                                        label = "Review game",
                                        highlighted = true,
                                        testTag = "bubble_review_game",
                                        onClick = actions::onRunFullReview,
                                    )
                                }
                                if (state.summary?.hasAnyReview == true) {
                                    ActionBubblePill(
                                        label = "Guided review",
                                        highlighted = snap.allReviewed,
                                        testTag = "bubble_guided_review",
                                        onClick = actions::onStartGuidedReview,
                                    )
                                }
                                if (state.gameMistakeCount > 0) {
                                    ActionBubblePill(
                                        label = "Practice mistakes (${state.gameMistakeCount})",
                                        testTag = "bubble_practice_mistakes",
                                        onClick = actions::onPractiseMistakes,
                                    )
                                }
                            }

                            PlayPanelTab.COACH -> {
                                val review = snap.review
                                if (review != null) {
                                    ActionBubblePill(
                                        label = "Ask why",
                                        highlighted = true,
                                        testTag = "bubble_ask_why",
                                        onClick = { actions.onAskAboutMove(review) },
                                    )
                                    if (!review.isBest && review.hasBestPv) {
                                        ActionBubblePill(
                                            label = "Better line",
                                            testTag = "bubble_better_line",
                                            onClick = { actions.onStartPreview("best", review.ply) },
                                        )
                                    }
                                    if (review.lesson.isNotBlank()) {
                                        ActionBubblePill(
                                            label = "Related lesson",
                                            testTag = "bubble_related_lesson",
                                            onClick = { actions.onHandleActionLink("lesson", review.lesson) },
                                        )
                                    }
                                }
                                if (state.unfinishedPlay || snap.mode == "free") {
                                    ActionBubblePill(
                                        label = "Hint",
                                        highlighted = review == null && state.unfinishedPlay,
                                        testTag = "bubble_hint",
                                        onClick = actions::onRequestHint,
                                    )
                                }
                                ActionBubblePill(
                                    label = "Top 3 moves",
                                    highlighted = review == null && !state.unfinishedPlay && snap.allReviewed,
                                    testTag = "bubble_top_moves",
                                    onClick = actions::onAnalyzePosition,
                                )
                                ActionBubblePill(
                                    label = "Threats",
                                    testTag = "bubble_threats",
                                    onClick = actions::onShowThreats,
                                )
                                if (!snap.allReviewed && snap.totalPlies > 0 && !state.unfinishedPlay) {
                                    ActionBubblePill(
                                        label = "Review game",
                                        highlighted = review == null,
                                        testTag = "bubble_review_game",
                                        onClick = actions::onRunFullReview,
                                    )
                                }
                                if (state.canOfferCustomMove) {
                                    ActionBubblePill(
                                        label = if (state.customMoveForEngine) "Cancel custom" else "Custom move",
                                        highlighted = state.customMoveForEngine,
                                        testTag = "custom_move_button",
                                        onClick = actions::onToggleCustomMove,
                                    )
                                }
                                if (state.currentMoveReviewed) {
                                    ActionBubblePill(
                                        label = "Play from here",
                                        testTag = "bubble_play_from_here",
                                        onClick = actions::onPlayFromHere,
                                    )
                                }
                            }

                            PlayPanelTab.MOVES -> {
                                if (snap.inVariation) {
                                    ActionBubblePill(
                                        label = "Return to game",
                                        highlighted = true,
                                        testTag = "variation_return_button",
                                        onClick = actions::onReturnToGame,
                                    )
                                    ActionBubblePill(
                                        label = "Delete variation",
                                        accentColor = c.danger,
                                        testTag = "variation_delete_button",
                                        onClick = actions::onDeleteVariation,
                                    )
                                } else if (!snap.allReviewed && snap.totalPlies > 0) {
                                    ActionBubblePill(
                                        label = "Review game",
                                        highlighted = true,
                                        testTag = "bubble_review_game",
                                        onClick = actions::onRunFullReview,
                                    )
                                }
                            }

                            PlayPanelTab.ASK -> Unit
                        }
                        }
                    }
                }
            }
        } else null,
    ) {
        // Full-review progress indicator
        state.reviewProgress?.let { (cur, total) ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioSurface(role = SurfaceRole.Raised, shape = RectangleShape, borderWidth = 0.dp)
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Reviewing game…", style = MaterialTheme.typography.labelMedium, color = c.textPrimary)
                    Text(
                        "$cur / $total",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, fontFeatureSettings = "tnum"),
                        color = c.accent,
                    )
                }
                LinearProgressIndicator(
                    progress = { if (total > 0) cur.toFloat() / total.toFloat() else 0f },
                    color = c.accent,
                    trackColor = c.inset,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                )
            }
            StudioDivider()
        }

        // Engine error banner
        state.engineError?.let { err ->
            StudioCard(
                role = SurfaceRole.Raised,
                padding = StudioMetrics.SpaceSm,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.danger,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = StudioMetrics.SpaceSm),
                    )
                    StudioButton(label = "Retry", compact = true, onClick = actions::onRetryEngines)
                }
            }
        }

        // Subtle thinking shimmer bar when Stockfish is calculating (hidden during full review to avoid stacked bars)
        if (state.engineThinking && state.reviewProgress == null && com.chesscoach.app.ui.components.LocalMotionPreferences.current.ambientAnimationsEnabled) {
            LinearProgressIndicator(
                color = c.accent,
                trackColor = c.inset,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }

        // Opponent error retry banner (only shown when an engine move fails)
        if (state.opponentError != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.Space2xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = state.opponentError,
                    style = MaterialTheme.typography.labelSmall,
                    color = c.danger,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                StudioButton(
                    label = "Retry",
                    variant = StudioButtonVariant.Primary,
                    compact = true,
                    onClick = actions::onRetryOpponentMove,
                )
            }
        }

        // Adaptive Board Stage (stacked on phones, side-by-side on tablets/landscape)
        StudioBoardStage(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            portraitBoardFraction = 0.54f,
            board = { boardSide ->
                val boardShape = RoundedCornerShape(spec.shapes.sm)
                val innerBoard = (boardSide - 34.dp).coerceAtLeast(160.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                ) {
                    VerticalEvalBar(
                        winPctWhite = snap.evalWinPct,
                        evalText = snap.evalText,
                        flipped = snap.flipped,
                        modifier = Modifier.height(innerBoard),
                    )
                    Box(
                        modifier = Modifier
                            .size(innerBoard)
                            .studioSurface(role = SurfaceRole.Inset, shape = boardShape, borderWidth = StudioMetrics.Hairline),
                    ) {
                        ChessBoardCanvas(
                            board = snap.board,
                            flipped = snap.flipped,
                            interactive = !snap.previewing,
                            lastFrom = snap.lastFrom,
                            lastTo = snap.lastTo,
                            selectedSq = state.selectedSq,
                            legalTargets = state.legalFromSelected.map { it.to }.toSet(),
                            hintSq = snap.hintSq,
                            inCheckSq = snap.inCheckSq,
                            arrows = snap.arrows,
                            badgeSq = snap.badgeSq,
                            badgeText = snap.badgeText,
                            badgeColor = snap.badgeColor,
                            pendingMove = state.pendingConfirm?.let { it.from to it.to },
                            pendingPromoChar = state.pendingConfirm?.promoChar,
                            canStartDrag = actions::canStartDrag,
                            isMoveAllowed = actions::isMoveLegal,
                            onSquareTap = actions::onSquareTap,
                            onDragMove = actions::onDragMove,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            },
            toolbar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Contextual banners: Confirm / Safety net / Preview line
                    state.pendingConfirm?.let {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .studioSurface(role = SurfaceRole.Raised, shape = RectangleShape, borderWidth = 0.dp)
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Confirm move?", style = MaterialTheme.typography.titleSmall, color = c.textPrimary, modifier = Modifier.weight(1f))
                            StudioButton(label = "Cancel", compact = true, onClick = actions::onCancelPendingMove)
                            StudioButton(label = "Confirm", variant = StudioButtonVariant.Primary, compact = true, onClick = actions::onConfirmPendingMove)
                        }
                    }

                    state.pendingSafety?.let {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .studioSurface(
                                    role = SurfaceRole.Raised,
                                    shape = RectangleShape,
                                    borderWidth = 0.dp,
                                    overrideBaseColor = c.warningSoft,
                                )
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Check what they can take",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.warning,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            StudioButton(label = "Take back", variant = StudioButtonVariant.Primary, compact = true, onClick = actions::onTakeBackSafetyMove)
                            StudioButton(label = "Play it", compact = true, onClick = actions::onPlayThroughSafetyWarning)
                        }
                    }

                    if (state.customMoveForEngine && snap.isEngineTurn && !snap.gameOver) {
                        val sideName = if (snap.stm == 0) "White" else "Black"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .studioSurface(
                                    role = SurfaceRole.Raised,
                                    shape = RectangleShape,
                                    borderWidth = 0.dp,
                                    overrideBaseColor = c.accentSoft,
                                )
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Custom move — play for $sideName",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.accent,
                                modifier = Modifier.weight(1f),
                            )
                            StudioButton(
                                label = "Let CPU move",
                                compact = true,
                                modifier = Modifier.testTag("cancel_custom_move_button"),
                                onClick = actions::onToggleCustomMove,
                            )
                        }
                    }

                    if (snap.previewing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .studioSurface(role = SurfaceRole.Raised, shape = RectangleShape, borderWidth = 0.dp)
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "Preview ${snap.previewIdx}/${snap.previewMoves.size}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = c.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            StudioButton(label = "Back", compact = true, onClick = { actions.onStepPreview(-1) })
                            StudioButton(label = "Next", compact = true, onClick = { actions.onStepPreview(1) })
                            StudioButton(label = "Done", variant = StudioButtonVariant.Primary, compact = true, onClick = actions::onEndPreview)
                        }
                    }

                    // Move navigation bar (strictly 48 dp touch targets)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = StudioMetrics.SpaceXs),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StudioIconButton(
                            onClick = { actions.onGoToPly(0) },
                            enabled = snap.cursor > 0,
                            contentDescription = "Start of game",
                            icon = Icons.Default.FirstPage,
                        )
                        StudioIconButton(
                            onClick = actions::onStepBack,
                            enabled = snap.cursor > 0,
                            contentDescription = "Previous move",
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        )
                        StudioIconButton(
                            onClick = actions::onStepFwd,
                            enabled = snap.cursor < snap.totalPlies,
                            contentDescription = "Next move",
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        )
                        StudioIconButton(
                            onClick = { actions.onGoToPly(snap.totalPlies) },
                            enabled = snap.cursor < snap.totalPlies,
                            contentDescription = "End of game",
                            icon = Icons.AutoMirrored.Filled.LastPage,
                        )
                        StudioIconButton(
                            onClick = actions::onUndo,
                            enabled = snap.totalPlies > 0,
                            contentDescription = "Undo move",
                            icon = Icons.AutoMirrored.Filled.Undo,
                            modifier = Modifier.testTag("play_undo_button"),
                        )
                        StudioIconButton(
                            onClick = actions::onFlipBoard,
                            contentDescription = "Flip board",
                            icon = Icons.Default.Cached,
                        )
                    }

                    // Slim CvC playback controls (Play/Pause, Move now, Speed)
                    if (snap.isCvC && !snap.gameOver) {
                        val speedLabel = formatDelayLabel(state.engineDelayMs)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StudioIconButton(
                                onClick = actions::onToggleAutoPlay,
                                contentDescription = if (state.autoPlayEngines) "Pause auto-play" else "Resume auto-play",
                                icon = if (state.autoPlayEngines) Icons.Default.Pause else Icons.Default.PlayArrow,
                                highlighted = state.autoPlayEngines,
                                modifier = Modifier.testTag("cvc_play_pause_button"),
                            )
                            StudioButton(
                                label = "Move now",
                                compact = true,
                                icon = Icons.Default.SkipNext,
                                enabled = snap.isEngineTurn && !state.engineThinking && !state.customMoveForEngine,
                                modifier = Modifier.testTag("cvc_move_now_button"),
                                onClick = actions::onManualEngineMove,
                            )
                            Spacer(Modifier.weight(1f))
                            StudioButton(
                                label = "Time: $speedLabel",
                                compact = true,
                                modifier = Modifier.testTag("cvc_speed_button"),
                                onClick = { showDelayDialog = true },
                            )
                        }
                    }

                    // Panel switcher (Summary / Coach / Moves / Ask)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                    ) {
                        StudioSegmentedControl(
                            items = listOf(
                                PlayPanelTab.SUMMARY to "Summary",
                                PlayPanelTab.COACH to "Coach",
                                PlayPanelTab.MOVES to "Moves",
                                PlayPanelTab.ASK to "Ask",
                            ),
                            selected = state.panelTab,
                            onSelect = actions::onSelectPanelTab,
                        )
                    }
                    StudioDivider()
                }
            },
            panel = {
                when (state.panelTab) {
                    PlayPanelTab.SUMMARY -> SummaryPanel(state = state, actions = actions)
                    PlayPanelTab.COACH -> CoachPanel(state = state, actions = actions)
                    PlayPanelTab.MOVES -> MovesPanel(
                        snap = snap,
                        onGoToPly = actions::onGoToPly,
                        onGoToNode = actions::onGoToNode,
                    )
                    PlayPanelTab.ASK -> AskPanel(
                        history = state.askHistory,
                        loading = state.askLoading,
                        onSend = actions::onAskCoach,
                        onHandleAction = actions::onHandleActionLink,
                        onPreviewLine = actions::onStartPreviewLine,
                    )
                }
            },
        )
    }

    state.pendingPromo?.let {
        PromotionPickerDialog(
            isWhite = snap.stm == 0,
            onSelect = actions::onSubmitPromotion,
            onDismiss = actions::onCancelPromotion,
        )
    }

    if (state.showNewGameSheet) {
        NewGameModal(
            safetyNetEnabled = state.safetyNetEnabled,
            initialWhiteIsEngine = snap.whiteIsEngine,
            initialBlackIsEngine = snap.blackIsEngine,
            initialWhiteElo = state.defaultWhiteElo,
            initialBlackElo = state.defaultBlackElo,
            initialWhiteLimitStrength = state.defaultWhiteLimitStrength,
            initialBlackLimitStrength = state.defaultBlackLimitStrength,
            initialDelayMs = state.engineDelayMs,
            onDelayChange = actions::onSetEngineDelayMs,
            onSetSafetyNet = actions::onSetSafetyNet,
            onDismiss = { actions.onOpenNewGameSheet(false) },
            onStartConfigured = actions::onNewGameConfigured,
            onPastePgn = {
                actions.onOpenNewGameSheet(false)
                actions.onPastePgn()
            },
            onOpenPgnFile = {
                actions.onOpenNewGameSheet(false)
                actions.onOpenPgnFile()
            },
            onOpenExampleGames = {
                actions.onOpenNewGameSheet(false)
                actions.onOpenExampleGames()
            },
            onSetFen = {
                actions.onOpenNewGameSheet(false)
                actions.onOpenFen()
            },
        )
    }

    if (showModeSheet) {
        MatchModeModal(
            safetyNetEnabled = state.safetyNetEnabled,
            initialWhiteIsEngine = snap.whiteIsEngine,
            initialBlackIsEngine = snap.blackIsEngine,
            initialWhiteElo = if (snap.whiteIsEngine) snap.whiteElo else state.defaultWhiteElo,
            initialBlackElo = if (snap.blackIsEngine) snap.blackElo else state.defaultBlackElo,
            initialWhiteLimitStrength = if (snap.whiteIsEngine) snap.whiteLimitStrength else state.defaultWhiteLimitStrength,
            initialBlackLimitStrength = if (snap.blackIsEngine) snap.blackLimitStrength else state.defaultBlackLimitStrength,
            initialDelayMs = state.engineDelayMs,
            onDismiss = { showModeSheet = false },
            onApply = { wEng, bEng, wElo, bElo, wLim, bLim, safetyNet, delayMs ->
                showModeSheet = false
                actions.onSetEngineDelayMs(delayMs)
                actions.onUpdateActiveControllers(wEng, bEng, wElo, bElo, wLim, bLim, safetyNet)
            },
        )
    }

    if (showDelayDialog) {
        CvcDelayDialog(
            initialDelayMs = state.engineDelayMs,
            onApply = { delayMs ->
                showDelayDialog = false
                actions.onSetEngineDelayMs(delayMs)
            },
            onDismiss = { showDelayDialog = false },
        )
    }

    if (state.showGamesSheet) {
        SavedGamesModal(
            games = state.savedGames,
            activeGameId = snap.gameId,
            onDismiss = { actions.onOpenGamesSheet(false) },
            onOpenGame = actions::onOpenSavedGame,
            onRequestDelete = { deleteTarget = it },
        )
    }

    if (showResignConfirm) {
        ConfirmResignDialog(
            onConfirm = {
                showResignConfirm = false
                actions.onResign()
            },
            onDismiss = { showResignConfirm = false },
        )
    }

    deleteTarget?.let { target ->
        ConfirmDeleteGameDialog(
            target = target,
            onConfirm = {
                val id = target.id
                deleteTarget = null
                actions.onDeleteSavedGame(id)
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun ActionBubblePill(
    label: String,
    highlighted: Boolean = false,
    accentColor: Color? = null,
    enabled: Boolean = true,
    testTag: String? = null,
    onClick: () -> Unit,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val tint = accentColor ?: c.accent
    val bgColor = when {
        highlighted -> tint
        accentColor != null -> tint.copy(alpha = 0.14f)
        else -> c.surfaceRaised
    }
    val fgColor = when {
        !enabled -> c.textMuted
        highlighted -> if (tint == c.accent) c.onAccent else Color.White
        accentColor != null -> tint
        else -> c.textPrimary
    }
    val borderColor = when {
        highlighted -> tint
        accentColor != null -> tint.copy(alpha = 0.45f)
        else -> c.border
    }
    val shape = RoundedCornerShape(spec.shapes.xl)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clip(shape)
            .background(bgColor)
            .border(StudioMetrics.Hairline, borderColor, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
