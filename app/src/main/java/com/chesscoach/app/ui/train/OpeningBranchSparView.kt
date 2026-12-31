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
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.nativebridge.BookBranchDto
import com.chesscoach.app.nativebridge.LegalMoveDto
import com.chesscoach.app.nativebridge.OpeningFamilyDto
import com.chesscoach.app.nativebridge.OpeningMoveEvalDto
import com.chesscoach.app.nativebridge.OpeningPositionDto
import com.chesscoach.app.state.OpeningPunishUiState
import com.chesscoach.app.state.OpeningSparStyle
import com.chesscoach.app.ui.components.ChessBoardCanvas
import com.chesscoach.app.ui.components.applyUciToBoard
import com.chesscoach.app.ui.components.isPieceColor
import com.chesscoach.app.ui.components.moveLabelForPly
import com.chesscoach.app.ui.components.parseFenBoard
import com.chesscoach.app.ui.components.sideToMoveFromFen
import com.chesscoach.app.ui.components.sqFromName
import com.chesscoach.app.ui.components.sqToUci
import com.chesscoach.app.ui.studio.StudioBadge
import com.chesscoach.app.ui.studio.StudioBoardStage
import com.chesscoach.app.ui.studio.StudioButton
import com.chesscoach.app.ui.studio.StudioButtonVariant
import com.chesscoach.app.ui.studio.StudioCard
import com.chesscoach.app.ui.studio.StudioIconButton
import com.chesscoach.app.ui.studio.StudioSegmentedControl
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.MonoFontFamily
import com.chesscoach.app.ui.theme.StudioMetrics
import com.chesscoach.app.ui.theme.SurfaceRole
import com.chesscoach.app.ui.theme.studioSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val OPENING_START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"

@Composable
internal fun OpeningBranchSparView(
    family: OpeningFamilyDto,
    style: OpeningSparStyle,
    blunderCheckEnabled: Boolean,
    punishState: OpeningPunishUiState,
    actions: TrainActions,
) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val scope = rememberCoroutineScope()

    var selectedVariationIdx by remember(family.id) { mutableIntStateOf(0) } // 0 = Main line, 1+ = sideline
    val lineMoves = remember(family.id, selectedVariationIdx) {
        if (selectedVariationIdx == 0) family.mainMoves
        else family.sidelines.getOrNull(selectedVariationIdx - 1)?.moves ?: family.mainMoves
    }

    val playedUcis = remember(family.id, selectedVariationIdx) { mutableStateListOf<String>() }
    val playedSans = remember(family.id, selectedVariationIdx) { mutableStateListOf<String>() }

    var currentFen by remember(family.id, selectedVariationIdx) { mutableStateOf(OPENING_START_FEN) }
    var currentBoard by remember(family.id, selectedVariationIdx) { mutableStateOf(parseFenBoard(OPENING_START_FEN)) }
    var legalMoves by remember(family.id, selectedVariationIdx) { mutableStateOf<List<LegalMoveDto>>(emptyList()) }
    var bookInfo by remember(family.id, selectedVariationIdx) { mutableStateOf(OpeningPositionDto()) }
    var flipped by remember(family.id) { mutableStateOf(family.side == 1) }
    var selectedSq by remember(family.id, selectedVariationIdx) { mutableIntStateOf(-1) }
    var showHint by remember(family.id, selectedVariationIdx) { mutableStateOf(style == OpeningSparStyle.LEARN) }
    var lastFrom by remember(family.id, selectedVariationIdx) { mutableIntStateOf(-1) }
    var lastTo by remember(family.id, selectedVariationIdx) { mutableIntStateOf(-1) }
    var lastEval by remember(family.id, selectedVariationIdx) { mutableStateOf<OpeningMoveEvalDto?>(null) }
    var evalPrevFen by remember(family.id, selectedVariationIdx) { mutableStateOf("") }
    var evalPlayedUci by remember(family.id, selectedVariationIdx) { mutableStateOf("") }
    var previewBoard by remember(family.id, selectedVariationIdx) { mutableStateOf<String?>(null) }
    var activePunishStep by remember(family.id, selectedVariationIdx) { mutableIntStateOf(-1) }
    var blunderCount by remember(family.id, selectedVariationIdx) { mutableIntStateOf(0) }
    var userMoveCount by remember(family.id, selectedVariationIdx) { mutableIntStateOf(0) }
    var cleanRunRecorded by remember(family.id, selectedVariationIdx) { mutableStateOf(false) }
    var opponentSurpriseNote by remember(family.id, selectedVariationIdx) { mutableStateOf<String?>(null) }
    var wrongFlashSq by remember(family.id, selectedVariationIdx) { mutableIntStateOf(-1) }

    val ply = playedUcis.size
    val expectedMove = lineMoves.getOrNull(ply)
    val stm = remember(currentFen) { sideToMoveFromFen(currentFen) }
    val isUserTurn = if (style == OpeningSparStyle.LEARN) true else stm == family.side
    val lineCompleted = ply >= lineMoves.size && lineMoves.isNotEmpty() && selectedVariationIdx >= 0

    suspend fun syncPosition() {
        val seq = actions.getLegalMovesForFenAndMoves(OPENING_START_FEN, playedUcis.toList())
        currentFen = seq.fen.ifBlank { OPENING_START_FEN }
        currentBoard = parseFenBoard(currentFen)
        legalMoves = seq.moves
        val exp = lineMoves.getOrNull(playedUcis.size)?.uci.orEmpty()
        bookInfo = actions.inspectOpeningPosition(currentFen, family.id, exp)
    }

    fun resetLine() {
        actions.onCancelOpeningPunish()
        playedUcis.clear()
        playedSans.clear()
        selectedSq = -1
        lastFrom = -1
        lastTo = -1
        lastEval = null
        evalPrevFen = ""
        evalPlayedUci = ""
        previewBoard = null
        activePunishStep = -1
        blunderCount = 0
        userMoveCount = 0
        cleanRunRecorded = false
        opponentSurpriseNote = null
        showHint = style == OpeningSparStyle.LEARN
    }

    LaunchedEffect(style) {
        if (style == OpeningSparStyle.LEARN) showHint = true
    }

    LaunchedEffect(family.id, selectedVariationIdx, playedUcis.size) {
        syncPosition()
    }

    // Auto-record completion when reaching the end of the selected line cleanly.
    LaunchedEffect(lineCompleted, family.id, selectedVariationIdx) {
        if (lineCompleted && !cleanRunRecorded && userMoveCount > 0) {
            cleanRunRecorded = true
            val acc = (((userMoveCount - blunderCount).coerceAtLeast(0)) * 100) / userMoveCount.coerceAtLeast(1)
            actions.onRecordOpeningRun(family.id, acc, blunderCount, blunderCount == 0)
        }
    }

    // Opponent auto-play in Spar / Surprise mode when it's the opponent's turn.
    LaunchedEffect(family.id, selectedVariationIdx, style, ply, currentFen) {
        if (style == OpeningSparStyle.LEARN) return@LaunchedEffect
        if (stm == family.side) return@LaunchedEffect
        if (playedUcis.size >= 14) return@LaunchedEffect
        delay(320L)
        val prefUci = lineMoves.getOrNull(playedUcis.size)?.uci.orEmpty()
        val surprise = style == OpeningSparStyle.SURPRISE && playedUcis.size >= 2
        val reply = actions.pickOpeningSparringReply(
            fen = currentFen,
            familyId = family.id,
            preferredUci = prefUci,
            preferSurprise = surprise,
        ) ?: return@LaunchedEffect
        playedUcis.add(reply.uci)
        playedSans.add(reply.san)
        lastFrom = reply.from
        lastTo = reply.to
        selectedSq = -1
        previewBoard = null
        activePunishStep = -1
        opponentSurpriseNote = if (reply.isSurprise && reply.uci != prefUci) {
            "Surprise book reply: ${reply.san}" + if (reply.nextName.isNotBlank()) " → ${reply.nextName}" else ""
        } else {
            null
        }
    }

    fun applyUserMove(uci: String, from: Int, to: Int) {
        scope.launch {
            actions.onCancelOpeningPunish()
            previewBoard = null
            activePunishStep = -1
            val prevFen = currentFen
            val expUci = lineMoves.getOrNull(playedUcis.size)?.uci.orEmpty()
            val ev = actions.evaluateOpeningMove(prevFen, uci, family.id, expUci)
            if (!ev.legal) return@launch

            userMoveCount += 1
            val isBad = ev.severity == "tactical_blunder" || ev.severity == "trap_blunder" || ev.severity == "mate_blunder"
            if (isBad) {
                blunderCount += 1
                wrongFlashSq = to
                scope.launch {
                    delay(500L)
                    if (wrongFlashSq == to) wrongFlashSq = -1
                }
            }

            if (blunderCheckEnabled || ev.severity != "repertoire") {
                lastEval = ev
                evalPrevFen = prevFen
                evalPlayedUci = uci
            } else {
                lastEval = null
            }

            playedUcis.add(ev.playedUci)
            playedSans.add(ev.playedSan)
            lastFrom = from
            lastTo = to
            selectedSq = -1
            opponentSurpriseNote = null
        }
    }

    fun undoLastPly() {
        actions.onCancelOpeningPunish()
        if (playedUcis.isEmpty()) return
        playedUcis.removeAt(playedUcis.lastIndex)
        playedSans.removeAt(playedSans.lastIndex)
        if (style != OpeningSparStyle.LEARN && playedUcis.isNotEmpty() && sideToMoveFromFen(currentFen) == family.side) {
            playedUcis.removeAt(playedUcis.lastIndex)
            playedSans.removeAt(playedSans.lastIndex)
        }
        selectedSq = -1
        previewBoard = null
        activePunishStep = -1
        lastEval = null
        opponentSurpriseNote = null
        lastFrom = -1
        lastTo = -1
    }

    fun handleSquareTap(sq: Int) {
        if (!isUserTurn) return
        if (selectedSq == sq) {
            selectedSq = -1
            return
        }
        if (selectedSq in 0..63) {
            val match = legalMoves.firstOrNull { it.from == selectedSq && it.to == sq }
            if (match != null) {
                applyUserMove(match.uci, match.from, match.to)
                return
            }
        }
        if (isPieceColor(currentBoard.getOrElse(sq) { '.' }, stm)) {
            selectedSq = sq
        } else {
            selectedSq = -1
        }
    }

    fun previewPunishStep(stepIdx: Int) {
        val res = (punishState as? OpeningPunishUiState.Ready)?.result ?: return
        if (res.afterFen.isBlank() || stepIdx !in res.punishUcis.indices) return
        var b = parseFenBoard(res.afterFen)
        for (i in 0..stepIdx) {
            b = applyUciToBoard(b, res.punishUcis[i])
        }
        previewBoard = b
        activePunishStep = stepIdx
    }

    val legalTargets = remember(selectedSq, legalMoves) {
        if (selectedSq !in 0..63) emptySet()
        else legalMoves.filter { it.from == selectedSq }.map { it.to }.toSet()
    }

    val boardArrows = remember(showHint, expectedMove, lastEval, punishState, activePunishStep, previewBoard) {
        buildList {
            if (previewBoard == null) {
                val ev = lastEval
                if (ev != null && ev.threatFrom in 0..63 && ev.threatTo in 0..63) {
                    add(ArrowDto(ev.threatFrom, ev.threatTo, "", "threat"))
                }
                if (ev != null && ev.bestFrom in 0..63 && ev.bestTo in 0..63 && ev.severity != "repertoire") {
                    add(ArrowDto(ev.bestFrom, ev.bestTo, "", "mistake"))
                }
                if (showHint && expectedMove != null && expectedMove.from in 0..63 && expectedMove.to in 0..63) {
                    add(ArrowDto(expectedMove.from, expectedMove.to, "", if (style == OpeningSparStyle.LEARN) "book" else "hint"))
                }
                val pRes = (punishState as? OpeningPunishUiState.Ready)?.result
                if (pRes != null && pRes.punishFrom in 0..63 && pRes.punishTo in 0..63) {
                    add(ArrowDto(pRes.punishFrom, pRes.punishTo, "", "threat"))
                }
            } else {
                val pRes = (punishState as? OpeningPunishUiState.Ready)?.result
                val stepUci = pRes?.punishUcis?.getOrNull(activePunishStep)
                if (stepUci != null && stepUci.length >= 4) {
                    val f = sqFromName(stepUci.take(2))
                    val t = sqFromName(stepUci.substring(2, 4))
                    if (f in 0..63 && t in 0..63) add(ArrowDto(f, t, "", "preview"))
                }
            }
        }
    }

    val displayBoard = previewBoard ?: currentBoard

    Column(modifier = Modifier.fillMaxSize()) {
        OpeningModeHeader(
            title = family.name,
            eco = bookInfo.eco.ifBlank { family.eco },
            badgeLabel = if (family.side == 0) "White" else "Black",
            onBack = actions::onOpenOpeningHub,
            trailing = {
                StudioIconButton(
                    onClick = { actions.onOpenNextOpeningFamily(family.id) },
                    contentDescription = "Next opening family",
                    icon = Icons.AutoMirrored.Rounded.NavigateNext,
                    modifier = Modifier.testTag("opening_next_family_button"),
                )
            },
        )

        StudioBoardStage(
            modifier = Modifier.weight(1f),
            portraitBoardFraction = 0.48f,
            board = { boardSide ->
                ChessBoardCanvas(
                    board = displayBoard,
                    flipped = flipped,
                    interactive = isUserTurn && previewBoard == null,
                    lastFrom = if (previewBoard == null) lastFrom else -1,
                    lastTo = if (previewBoard == null) lastTo else -1,
                    selectedSq = if (previewBoard == null) selectedSq else -1,
                    legalTargets = if (previewBoard == null) legalTargets else emptySet(),
                    arrows = boardArrows,
                    wrongMoveFlashSq = wrongFlashSq,
                    onSquareTap = ::handleSquareTap,
                    onDragMove = { from, to ->
                        val match = legalMoves.firstOrNull { it.from == from && it.to == to }
                        if (match != null) applyUserMove(match.uci, match.from, match.to)
                    },
                    canStartDrag = { sq ->
                        isUserTurn && previewBoard == null && isPieceColor(currentBoard.getOrElse(sq) { '.' }, stm)
                    },
                    modifier = Modifier.size(boardSide).testTag("opening_spar_board"),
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
                    StudioSegmentedControl(
                        items = OpeningSparStyle.entries.map { it to it.label },
                        selected = style,
                        onSelect = { next -> actions.onSetOpeningSparStyle(next) },
                        modifier = Modifier.weight(1f).testTag("opening_spar_style_control"),
                    )
                    StudioIconButton(
                        onClick = { showHint = !showHint },
                        contentDescription = "Toggle hint arrow",
                        icon = Icons.Outlined.Lightbulb,
                        highlighted = showHint,
                        modifier = Modifier.testTag("opening_hint_button"),
                    )
                    StudioIconButton(
                        onClick = ::undoLastPly,
                        contentDescription = "Undo move",
                        icon = Icons.AutoMirrored.Rounded.Undo,
                        modifier = Modifier.testTag("opening_undo_button"),
                    )
                    StudioIconButton(
                        onClick = { flipped = !flipped },
                        contentDescription = "Flip board",
                        icon = Icons.Outlined.SwapVert,
                        modifier = Modifier.testTag("opening_flip_button"),
                    )
                    StudioIconButton(
                        onClick = ::resetLine,
                        contentDescription = "Reset line",
                        icon = Icons.Outlined.Refresh,
                        modifier = Modifier.testTag("opening_reset_line_button"),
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
                    // Curated variation selector (Main line + Sidelines)
                    if (family.sidelines.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                        ) {
                            VariationChip("Main line", selectedVariationIdx == 0) { selectedVariationIdx = 0 }
                            family.sidelines.forEachIndexed { i, sl ->
                                VariationChip(sl.label, selectedVariationIdx == i + 1) { selectedVariationIdx = i + 1 }
                            }
                        }
                    }

                    // Active ECO opening name & idea
                    StudioCard(role = SurfaceRole.Surface, padding = StudioMetrics.SpaceMd) {
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.Space2xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            ) {
                                Text(
                                    text = bookInfo.name.ifBlank { family.name },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                StudioBadge(
                                    text = if (isUserTurn) "Your move" else "Opponent…",
                                    highlighted = isUserTurn,
                                )
                            }
                            if (opponentSurpriseNote != null) {
                                Text(
                                    text = opponentSurpriseNote!!,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.warning,
                                )
                            }
                            val ideaText = bookInfo.idea.ifBlank { family.idea }
                            if (ideaText.isNotBlank()) {
                                Text(
                                    text = ideaText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            if (playedSans.isNotEmpty()) {
                                Text(
                                    text = playedSans.mapIndexed { idx, s -> moveLabelForPly(idx, s) }.joinToString(" "),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = c.textMuted,
                                )
                            }
                        }
                    }

                    // Instant C++17 evaluation + optional Stockfish punish line
                    val eval = lastEval
                    if (eval != null) {
                        OpeningEvalFeedbackCard(
                            eval = eval,
                            punishState = punishState,
                            activePunishStep = activePunishStep,
                            onAnalyzePunish = if (evalPrevFen.isNotBlank() && evalPlayedUci.isNotBlank()) {
                                { actions.onAnalyzeOpeningPunish(evalPrevFen, evalPlayedUci) }
                            } else null,
                            onSelectPunishStep = ::previewPunishStep,
                            onClearPunishPreview = {
                                previewBoard = null
                                activePunishStep = -1
                            },
                            onUndo = if (eval.severity != "repertoire") ::undoLastPly else null,
                        )
                    }

                    // Completion card
                    if (lineCompleted) {
                        StudioCard(role = SurfaceRole.AccentSoft, padding = StudioMetrics.SpaceMd) {
                            Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                                Text(
                                    text = if (blunderCount == 0) "Clean line complete!" else "Line complete ($blunderCount blunder${if (blunderCount == 1) "" else "s"})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (blunderCount == 0) c.accent else c.accent,
                                )
                                Text(
                                    text = "Saved to your spaced-repetition progress. Try Surprise mode or explore ECO branches below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs)) {
                                    StudioButton(
                                        label = "Replay",
                                        onClick = ::resetLine,
                                        variant = StudioButtonVariant.Secondary,
                                        compact = true,
                                    )
                                    StudioButton(
                                        label = "Next opening",
                                        onClick = { actions.onOpenNextOpeningFamily(family.id) },
                                        variant = StudioButtonVariant.Primary,
                                        compact = true,
                                    )
                                }
                            }
                        }
                    }

                    // Live ECO book branch explorer chips
                    if (bookInfo.branches.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(StudioMetrics.Space2xs)) {
                            Text(
                                text = "ECO BOOK BRANCHES (${bookInfo.branches.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.textMuted,
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(StudioMetrics.SpaceXs),
                            ) {
                                bookInfo.branches.forEach { br ->
                                    BranchMoveChip(
                                        branch = br,
                                        onClick = {
                                            if (isUserTurn) applyUserMove(br.uci, br.from, br.to)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    // Key strategic plans card in Learn mode
                    if (style == OpeningSparStyle.LEARN && family.keyPlans.isNotEmpty()) {
                        StudioCard(role = SurfaceRole.Inset, padding = StudioMetrics.SpaceMd) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "KEY PLANS",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = c.textMuted,
                                )
                                family.keyPlans.forEach { plan ->
                                    Text(
                                        text = "• $plan",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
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

@Composable
private fun VariationChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(32.dp)
            .studioSurface(
                role = if (selected) SurfaceRole.AccentSoft else SurfaceRole.Raised,
                shape = RoundedCornerShape(spec.shapes.sm),
                borderWidth = StudioMetrics.Hairline,
                overrideBorderColor = if (selected) c.accent else c.border,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = StudioMetrics.SpaceSm),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) c.accent else c.textSecondary,
            maxLines = 1,
        )
    }
}

@Composable
private fun BranchMoveChip(branch: BookBranchDto, onClick: () -> Unit) {
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val accentTint = when {
        branch.isMainline -> c.accent
        branch.isCuratedLine -> c.book
        else -> c.warning
    }
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .studioSurface(
                role = SurfaceRole.Raised,
                shape = RoundedCornerShape(spec.shapes.sm),
                borderWidth = StudioMetrics.Hairline,
                overrideBorderColor = accentTint.copy(alpha = 0.55f),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = StudioMetrics.SpaceSm, vertical = StudioMetrics.Space2xs)
            .testTag("opening_branch_${branch.uci}"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = branch.san,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = accentTint,
            )
            if (branch.isSurprise) {
                Text(
                    text = "alt",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted,
                )
            }
        }
        if (branch.nextName.isNotBlank()) {
            Text(
                text = branch.nextName.substringAfter(": ").take(18),
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
            )
        }
    }
}
