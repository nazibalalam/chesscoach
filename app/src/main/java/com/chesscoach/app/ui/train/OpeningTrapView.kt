package com.chesscoach.app.ui.train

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.OpeningTrapDto
import com.chesscoach.app.state.OpeningPunishUiState
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioEmptyState
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun OpeningTrapView(
    traps: List<OpeningTrapDto>,
    trapStreak: Int,
    punishState: OpeningPunishUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val scope = rememberCoroutineScope()

    if (traps.isEmpty()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OpeningModeHeader(title = "Trap Drills", eco = "", onBack = actions::onOpenOpeningHub)
            StudioEmptyState(
                icon = Icons.Outlined.Bolt,
                title = "Loading trap drills…",
                description = "Pulling verified real-line opening traps from the C++17 core.",
            )
        }
        return
    }

    var idx by remember(traps.size) { mutableIntStateOf(0) }
    val trap = traps[idx.coerceIn(0, traps.lastIndex)]

    var legalMoves by remember(trap.id) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var baseBoard by remember(trap.id) { mutableStateOf(parseFenBoard(trap.setupFen)) }
    var displayBoard by remember(trap.id) { mutableStateOf(parseFenBoard(trap.setupFen)) }
    var flipped by remember(trap.id) { mutableStateOf(trap.side == 1) }
    var selectedSq by remember(trap.id) { mutableIntStateOf(-1) }
    var showHint by remember(trap.id) { mutableStateOf(false) }
    var outcome by remember(trap.id) { mutableStateOf<String?>(null) } // null | "solved" | "trap" | "other"
    var playedUci by remember(trap.id) { mutableStateOf("") }
    var refStep by remember(trap.id) { mutableIntStateOf(-1) }
    var flashSq by remember(trap.id) { mutableIntStateOf(-1) }

    LaunchedEffect(trap.id) {
        actions.onCancelOpeningPunish()
        val seq = actions.getLegalMovesForFenAndMoves(trap.setupFen, emptyList())
        legalMoves = seq.moves
        baseBoard = parseFenBoard(trap.setupFen)
        displayBoard = baseBoard
        refStep = -1
        outcome = null
        playedUci = ""
        showHint = false
        selectedSq = -1
    }

    fun submitMove(uci: String, to: Int) {
        if (outcome == "solved") return
        val u4 = uci.take(4).lowercase()
        val isGood = trap.goodMoves.any { it.uci.take(4).lowercase() == u4 }
        val isTrap = trap.trapMoves.any { it.uci.take(4).lowercase() == u4 }
        playedUci = uci
        displayBoard = applyUciToBoard(baseBoard, uci)
        selectedSq = -1
        refStep = -1
        actions.onCancelOpeningPunish()

        when {
            isGood -> {
                outcome = "solved"
                actions.onRecordOpeningTrapResult(trap.id, true)
            }
            isTrap -> {
                outcome = "trap"
                flashSq = to
                scope.launch { delay(500L); if (flashSq == to) flashSq = -1 }
                actions.onRecordOpeningTrapResult(trap.id, false)
            }
            else -> {
                outcome = "other"
                flashSq = to
                scope.launch { delay(500L); if (flashSq == to) flashSq = -1 }
                actions.onRecordOpeningTrapResult(trap.id, false)
            }
        }
    }

    fun previewRefutationStep(step: Int) {
        if (trap.refutationUcis.isEmpty() || step !in trap.refutationUcis.indices) return
        val start = if (outcome == "trap" && playedUci.isNotBlank()) applyUciToBoard(baseBoard, playedUci) else baseBoard
        var b = start
        for (i in 0..step) {
            b = applyUciToBoard(b, trap.refutationUcis[i])
        }
        displayBoard = b
        refStep = step
    }

    val legalTargets = remember(selectedSq, legalMoves) {
        if (selectedSq !in 0..63) emptySet()
        else legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet()
    }

    val arrows = remember(showHint, outcome, trap, refStep) {
        buildList {
            if (showHint && outcome == null) {
                trap.goodMoves.firstOrNull()?.let { gm ->
                    add(ArrowDto(gm.from, gm.to, "", "hint"))
                }
            }
            if (outcome == "solved") {
                trap.goodMoves.firstOrNull()?.let { gm ->
                    add(ArrowDto(gm.from, gm.to, "", "book"))
                }
            } else if (outcome == "trap" || outcome == "other") {
                trap.goodMoves.firstOrNull()?.let { gm ->
                    add(ArrowDto(gm.from, gm.to, "", "suggestion"))
                }
                val stepUci = trap.refutationUcis.getOrNull(if (refStep >= 0) refStep else 0)
                if (stepUci != null && stepUci.length >= 4) {
                    val f = sqFromName(stepUci.take(2))
                    val t = sqFromName(stepUci.substring(2, 4))
                    if (f in 0..63 && t in 0..63) add(ArrowDto(f, t, "", "threat"))
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OpeningModeHeader(
            title = "${idx + 1}/${traps.size} · ${trap.title}",
            eco = trap.eco,
            badgeLabel = "Streak $trapStreak",
            badgeHighlighted = trapStreak > 0,
            onBack = actions::onOpenOpeningHub,
        )

        StudioBoardStage(
            modifier = Modifier.weight(1f),
            portraitBoardFraction = 0.48f,
            board = { boardSide ->
                ChessBoardCanvas(
                    board = displayBoard,
                    flipped = flipped,
                    interactive = outcome != "solved" && refStep < 0,
                    lastFrom = trap.lastFrom,
                    lastTo = trap.lastTo,
                    selectedSq = selectedSq,
                    legalTargets = legalTargets,
                    arrows = arrows,
                    wrongMoveFlashSq = flashSq,
                    onSquareTap = { sq ->
                        if (outcome == "solved" || refStep >= 0) return@ChessBoardCanvas
                        if (selectedSq == sq) { selectedSq = -1; return@ChessBoardCanvas }
                        if (selectedSq in 0..63) {
                            val mv = legalMoves.firstOrNull { it.from == selectedSq && it.to == sq }
                            if (mv != null) { submitMove(mv.uci, mv.to); return@ChessBoardCanvas }
                        }
                        selectedSq = if (isPieceColor(baseBoard.getOrElse(sq) { '.' }, trap.side)) sq else -1
                    },
                    onDragMove = { from, to ->
                        val mv = legalMoves.firstOrNull { it.from == from && it.to == to }
                        if (mv != null) submitMove(mv.uci, mv.to)
                    },
                    canStartDrag = { sq ->
                        outcome != "solved" && refStep < 0 && isPieceColor(baseBoard.getOrElse(sq) { '.' }, trap.side)
                    },
                    modifier = Modifier.size(boardSide).testTag("opening_trap_board"),
                )
            },
            toolbar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.Space2xs),
                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioBadge(
                        text = if (trap.objective == "punish") "PUNISH BLUNDER" else "AVOID TRAP",
                        accentColor = if (trap.objective == "punish") c.danger else c.warning,
                    )
                    Spacer(Modifier.weight(1f))
                    StudioIconButton(
                        onClick = { showHint = !showHint },
                        contentDescription = "Show hint",
                        icon = Icons.Outlined.Lightbulb,
                        highlighted = showHint,
                        modifier = Modifier.testTag("trap_hint_button"),
                    )
                    StudioIconButton(
                        onClick = {
                            displayBoard = baseBoard
                            outcome = null
                            refStep = -1
                            playedUci = ""
                        },
                        contentDescription = "Retry trap",
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.testTag("trap_retry_button"),
                    )
                    StudioIconButton(
                        onClick = { flipped = !flipped },
                        contentDescription = "Flip board",
                        icon = Icons.Outlined.SwapVert,
                    )
                    StudioIconButton(
                        onClick = { idx = if (idx > 0) idx - 1 else traps.lastIndex },
                        contentDescription = "Previous trap",
                        icon = Icons.AutoMirrored.Rounded.NavigateBefore,
                    )
                    StudioIconButton(
                        onClick = { idx = (idx + 1) % traps.size },
                        contentDescription = "Next trap",
                        icon = Icons.AutoMirrored.Rounded.NavigateNext,
                        modifier = Modifier.testTag("trap_next_button"),
                    )
                }
            },
            panel = {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = StudioMetrics.SpaceMd, vertical = StudioMetrics.SpaceXs),
                    verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceSm),
                ) {
                    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                            Text(
                                text = trap.triggerNote,
                                style = MaterialTheme.typography.labelMedium,
                                color = c.warning,
                            )
                            Text(
                                text = trap.prompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.textPrimary,
                            )
                        }
                    }

                    if (outcome != null) {
                        val solved = outcome == "solved"
                        StudioCard(
                            role = if (solved) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                            padding = StudioMetrics.SpaceMd,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                                ) {
                                    Icon(
                                        imageVector = if (solved) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (solved) c.accent else c.danger,
                                        modifier = Modifier.size(StudioMetrics.IconSm),
                                    )
                                    Text(
                                        text = when (outcome) {
                                            "solved" -> "Trap spotted & handled!"
                                            "trap" -> "Fell into the trap!"
                                            else -> "Not the sharpest reply"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (solved) c.accent else c.danger,
                                    )
                                }
                                Text(
                                    text = trap.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                                Text(
                                    text = "Takeaway: ${trap.takeaway}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textPrimary,
                                )
                                if (trap.refutationSans.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(StudioMetrics.Space2xs),
                                    ) {
                                        trap.refutationSans.forEachIndexed { i, san ->
                                            val active = refStep == i
                                            Box(
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .height(30.dp)
                                                    .studioSurface(
                                                        role = if (active) SurfaceRole.AccentSoft else SurfaceRole.Inset,
                                                        shape = RoundedCornerShape(spec.shapes.sm),
                                                        borderWidth = StudioMetrics.Hairline,
                                                        overrideBorderColor = if (active) c.accent else c.border,
                                                    )
                                                    .clickable { previewRefutationStep(i) }
                                                    .padding(horizontal = StudioMetrics.SpaceSm),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = san,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    color = if (active) c.accent else c.textPrimary,
                                                )
                                            }
                                        }
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                                    if (!solved) {
                                        StudioButton(
                                            label = "Try again",
                                            onClick = {
                                                displayBoard = baseBoard
                                                outcome = null
                                                refStep = -1
                                                playedUci = ""
                                            },
                                            variant = StudioButtonVariant.Secondary,
                                            compact = true,
                                        )
                                        if (playedUci.isNotBlank()) {
                                            StudioButton(
                                                label = if (punishState is OpeningPunishUiState.Loading) "Checking…" else "Engine check",
                                                onClick = { actions.onAnalyzeOpeningPunish(trap.setupFen, playedUci) },
                                                variant = StudioButtonVariant.Subtle,
                                                enabled = punishState !is OpeningPunishUiState.Loading,
                                                compact = true,
                                            )
                                        }
                                    }
                                    StudioButton(
                                        label = "Next trap",
                                        onClick = { idx = (idx + 1) % traps.size },
                                        variant = StudioButtonVariant.Primary,
                                        compact = true,
                                        modifier = Modifier.testTag("trap_next_card_button"),
                                    )
                                }
                                if (punishState is OpeningPunishUiState.Ready) {
                                    Text(
                                        text = "Stockfish: ${punishState.result.evalBeforeText} → ${punishState.result.evalAfterText} (${punishState.result.punishSans.joinToString(" ")})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = c.info,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(StudioMetrics.SpaceSm))
                }
            },
        )
    }
}
