package com.chesscoach.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.R
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.parseHexColor
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun parseFenBoard(fen: String): String {
    val placement = fen.substringBefore(' ')
    val ranks = placement.split('/')
    if (ranks.size != 8) return ".".repeat(64)
    val chars = CharArray(64) { '.' }
    for (rFen in 0 until 8) {
        val rank = 7 - rFen
        var file = 0
        for (c in ranks[rFen]) {
            if (c.isDigit()) file += (c - '0')
            else if (file in 0..7) {
                chars[rank * 8 + file] = c
                file++
            }
        }
    }
    return String(chars)
}

fun sqFromName(name: String): Int {
    if (name.length < 2) return -1
    val f = name[0] - 'a'
    val r = name[1] - '1'
    return if (f in 0..7 && r in 0..7) r * 8 + f else -1
}

fun sqToUci(sq: Int): String {
    val f = 'a' + (sq and 7)
    val r = '1' + (sq shr 3)
    return "$f$r"
}

private fun pieceDrawableRes(c: Char): Int = when (c) {
    'P' -> R.drawable.piece_wp
    'N' -> R.drawable.piece_wn
    'B' -> R.drawable.piece_wb
    'R' -> R.drawable.piece_wr
    'Q' -> R.drawable.piece_wq
    'K' -> R.drawable.piece_wk
    'p' -> R.drawable.piece_bp
    'n' -> R.drawable.piece_bn
    'b' -> R.drawable.piece_bb
    'r' -> R.drawable.piece_br
    'q' -> R.drawable.piece_bq
    'k' -> R.drawable.piece_bk
    else -> 0
}

/**
 * Interactive Compose Canvas chessboard rendered with bundled open-source cburnett
 * VectorDrawable textures (100% offline, infinitely crisp at any phone DPI).
 * Uses one unified pointer gesture handler for tap and drag (Task 6).
 */
@Composable
fun ChessBoardCanvas(
    board: String,
    flipped: Boolean,
    interactive: Boolean,
    lastFrom: Int = -1,
    lastTo: Int = -1,
    selectedSq: Int = -1,
    legalTargets: Set<Int> = emptySet(),
    hintSq: Int = -1,
    inCheckSq: Int = -1,
    marks: Set<Int> = emptySet(),
    arrows: List<ArrowDto> = emptyList(),
    badgeSq: Int = -1,
    badgeText: String = "",
    badgeColor: String = "",
    pendingMove: Pair<Int, Int>? = null,     // Task 20 confirm-move visual overlay
    pendingPromoChar: Char? = null,
    wrongMoveFlashSq: Int = -1,
    onSquareTap: (Int) -> Unit = {},
    onDragMove: (from: Int, to: Int) -> Unit = { _, _ -> },
    canStartDrag: (sq: Int) -> Boolean = { true },
    onIllegalAttempt: (from: Int, to: Int) -> Unit = { _, _ -> },
    isMoveAllowed: ((from: Int, to: Int) -> Boolean)? = null,
    modifier: Modifier = Modifier,
) {
    val boardLight = CoachColors.BoardLight
    val boardDark = CoachColors.BoardDark
    val boardLastLight = CoachColors.BoardLastLight
    val boardLastDark = CoachColors.BoardLastDark
    val boardSelect = CoachColors.BoardSelect
    val boardHint = CoachColors.BoardHint
    val warningColor = CoachColors.Warning
    val dangerColor = CoachColors.Danger
    val accentColor = CoachColors.Accent

    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // Bundled open-source cburnett vector painters
    val pWP = painterResource(R.drawable.piece_wp)
    val pWN = painterResource(R.drawable.piece_wn)
    val pWB = painterResource(R.drawable.piece_wb)
    val pWR = painterResource(R.drawable.piece_wr)
    val pWQ = painterResource(R.drawable.piece_wq)
    val pWK = painterResource(R.drawable.piece_wk)
    val pBP = painterResource(R.drawable.piece_bp)
    val pBN = painterResource(R.drawable.piece_bn)
    val pBB = painterResource(R.drawable.piece_bb)
    val pBR = painterResource(R.drawable.piece_br)
    val pBQ = painterResource(R.drawable.piece_bq)
    val pBK = painterResource(R.drawable.piece_bk)

    fun painterFor(c: Char): Painter? = when (c) {
        'P' -> pWP; 'N' -> pWN; 'B' -> pWB; 'R' -> pWR; 'Q' -> pWQ; 'K' -> pWK
        'p' -> pBP; 'n' -> pBN; 'b' -> pBB; 'r' -> pBR; 'q' -> pBQ; 'k' -> pBK
        else -> null
    }

    var draggingFrom by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    // Illegal slide-back animation state
    var snapBackFrom by remember { mutableIntStateOf(-1) }
    var snapBackPiece by remember { mutableStateOf('.') }
    val snapBackPos = remember { Animatable(Offset.Zero, Offset.VectorConverter) }

    // Red flash state for illegal move feedback (300 ms)
    var flashSq by remember { mutableIntStateOf(-1) }
    var flashToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(flashToken) {
        if (flashSq >= 0) {
            delay(300)
            flashSq = -1
        }
    }

    // Cancel any active drag immediately if board changes underneath the user
    LaunchedEffect(board) {
        draggingFrom = -1
    }

    // Trigger external illegal/wrong flash if requested
    LaunchedEffect(wrongMoveFlashSq) {
        if (wrongMoveFlashSq >= 0) {
            flashSq = wrongMoveFlashSq
            flashToken++
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Compute displayed board (if pendingMove is active for Task 20 confirm-move)
    val displayBoard = remember(board, pendingMove, pendingPromoChar) {
        if (pendingMove == null || board.length != 64) board
        else {
            val (pf, pt) = pendingMove
            if (pf in 0..63 && pt in 0..63 && pf != pt && board[pf] != '.') {
                val uci = sqToUci(pf) + sqToUci(pt) + (pendingPromoChar?.lowercaseChar()?.toString() ?: "")
                applyUciToBoard(board, uci)
            } else board
        }
    }

    val coordPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
    }
    val badgeTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            color = android.graphics.Color.WHITE
        }
    }

    fun sqAt(pos: Offset, boardSize: Float): Int {
        if (boardSize <= 0f) return -1
        val cs = boardSize / 8f
        val col = (pos.x / cs).toInt().coerceIn(0, 7)
        val row = (pos.y / cs).toInt().coerceIn(0, 7)
        val file = if (flipped) 7 - col else col
        val rank = if (flipped) row else 7 - row
        return rank * 8 + file
    }

    fun rectTopLeft(sq: Int, cs: Float): Offset {
        val file = sq and 7
        val rank = sq shr 3
        val col = if (flipped) 7 - file else file
        val row = if (flipped) rank else 7 - rank
        return Offset(col * cs, row * cs)
    }

    fun triggerIllegalFeedback(from: Int, to: Int, startPos: Offset?, boardPx: Float) {
        flashSq = to
        flashToken++
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        onIllegalAttempt(from, to)
        if (startPos != null && from in 0..63 && from < displayBoard.length && displayBoard[from] != '.') {
            val cs = boardPx / 8f
            val tl = rectTopLeft(from, cs)
            val dest = Offset(tl.x + cs / 2f, tl.y + cs / 2f)
            snapBackFrom = from
            snapBackPiece = displayBoard[from]
            scope.launch {
                snapBackPos.snapTo(startPos)
                snapBackPos.animateTo(dest, animationSpec = tween(durationMillis = 150))
                snapBackFrom = -1
            }
        }
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .pointerInput(interactive, flipped, displayBoard, isMoveAllowed, canStartDrag, selectedSq) {
                if (!interactive) return@pointerInput
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val boardPx = min(size.width, size.height).toFloat()
                    val startSq = sqAt(down.position, boardPx)
                    if (startSq !in 0..63) return@awaitEachGesture

                    val hasPiece = startSq < displayBoard.length && displayBoard[startSq] != '.'
                    var isDragging = false
                    var curPos = down.position

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        curPos = change.position
                        if (!isDragging && hasPiece && canStartDrag(startSq)) {
                            val dist = (curPos - down.position).getDistance()
                            if (dist > touchSlop) {
                                isDragging = true
                                draggingFrom = startSq
                                dragOffset = curPos
                                onSquareTap(startSq)
                            }
                        }
                        if (isDragging) {
                            change.consume()
                            dragOffset = curPos
                        }
                    }

                    if (isDragging) {
                        val from = draggingFrom
                        val dropPos = curPos
                        draggingFrom = -1
                        val to = sqAt(dropPos, boardPx)
                        if (from >= 0 && to >= 0 && to != from) {
                            val allowed = isMoveAllowed?.invoke(from, to) ?: true
                            if (allowed) {
                                onDragMove(from, to)
                            } else {
                                triggerIllegalFeedback(from, to, dropPos, boardPx)
                            }
                        }
                    } else {
                        // Simple tap
                        if (selectedSq in 0..63 && selectedSq != startSq && isMoveAllowed != null && !isMoveAllowed(selectedSq, startSq)) {
                            val tappingOwn = hasPiece && canStartDrag(startSq)
                            if (tappingOwn) {
                                onSquareTap(startSq)
                            } else {
                                triggerIllegalFeedback(selectedSq, startSq, null, boardPx)
                            }
                        } else {
                            onSquareTap(startSq)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val boardPx = min(size.width, size.height)
            val cs = boardPx / 8f

            for (rank in 0 until 8) {
                for (file in 0 until 8) {
                    val sq = rank * 8 + file
                    val isLight = ((file + rank) and 1) == 1
                    val tl = rectTopLeft(sq, cs)
                    val baseCol = if (isLight) boardLight else boardDark
                    val isPendingSq = pendingMove != null && (sq == pendingMove.first || sq == pendingMove.second)
                    val sqCol = when {
                        isPendingSq -> if (isLight) boardLastLight else boardLastDark
                        sq == lastFrom || sq == lastTo -> if (isLight) boardLastLight else boardLastDark
                        else -> baseCol
                    }
                    drawRect(color = sqCol, topLeft = tl, size = Size(cs, cs))

                    if (sq == inCheckSq) {
                        val c = Offset(tl.x + cs / 2f, tl.y + cs / 2f)
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(dangerColor.copy(alpha = 0.78f), dangerColor.copy(alpha = 0.0f)),
                                center = c,
                                radius = cs * 0.65f,
                            ),
                            topLeft = tl,
                            size = Size(cs, cs),
                        )
                    }
                    if (sq == selectedSq) {
                        drawRect(color = boardSelect.copy(alpha = 0.42f), topLeft = tl, size = Size(cs, cs))
                    } else if (sq == hintSq) {
                        drawRect(color = boardHint.copy(alpha = 0.42f), topLeft = tl, size = Size(cs, cs))
                    } else if (sq in marks) {
                        drawRect(color = warningColor.copy(alpha = 0.36f), topLeft = tl, size = Size(cs, cs))
                    }
                    if (sq == flashSq) {
                        drawRect(color = dangerColor.copy(alpha = 0.48f), topLeft = tl, size = Size(cs, cs))
                    }
                }
            }

            coordPaint.textSize = cs * 0.18f
            for (i in 0 until 8) {
                val file = if (flipped) 7 - i else i
                val rank = if (flipped) i else 7 - i
                coordPaint.color = (if ((i and 1) == 0) boardDark else boardLight).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    (rank + 1).toString(),
                    cs * 0.08f,
                    i * cs + cs * 0.23f,
                    coordPaint
                )
                coordPaint.color = (if ((i and 1) == 0) boardLight else boardDark).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    ('a' + file).toString(),
                    (i + 1) * cs - cs * 0.20f,
                    8 * cs - cs * 0.08f,
                    coordPaint
                )
            }

            for (sq in legalTargets) {
                val tl = rectTopLeft(sq, cs)
                val center = Offset(tl.x + cs / 2f, tl.y + cs / 2f)
                val occupied = sq in displayBoard.indices && displayBoard[sq] != '.'
                if (occupied) {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.28f),
                        radius = cs * 0.44f,
                        center = center,
                        style = Stroke(width = cs * 0.09f)
                    )
                } else {
                    drawCircle(
                        color = Color.Black.copy(alpha = 0.24f),
                        radius = cs * 0.15f,
                        center = center
                    )
                }
            }

            // Draw stationary cburnett vector pieces
            val piecePad = cs * 0.04f
            val pieceSize = cs - piecePad * 2f
            for (sq in 0 until 64) {
                if (sq == draggingFrom || sq == snapBackFrom || sq >= displayBoard.length) continue
                val pc = displayBoard[sq]
                val painter = painterFor(pc) ?: continue
                val tl = rectTopLeft(sq, cs)
                translate(left = tl.x + piecePad, top = tl.y + piecePad) {
                    with(painter) { draw(size = Size(pieceSize, pieceSize)) }
                }
            }

            for (ar in arrows) {
                if (ar.from in 0..63 && ar.to in 0..63 && ar.from != ar.to) {
                    val fTl = rectTopLeft(ar.from, cs)
                    val tTl = rectTopLeft(ar.to, cs)
                    drawBoardArrow(
                        start = Offset(fTl.x + cs / 2f, fTl.y + cs / 2f),
                        end = Offset(tTl.x + cs / 2f, tTl.y + cs / 2f),
                        cs = cs,
                        color = parseHexColor(ar.color, accentColor).copy(alpha = 0.86f)
                    )
                }
            }

            if (badgeSq in 0..63 && badgeText.isNotEmpty()) {
                val tl = rectTopLeft(badgeSq, cs)
                val cx = tl.x + cs * 0.80f
                val cy = tl.y + cs * 0.20f
                val rad = cs * 0.21f
                drawCircle(color = parseHexColor(badgeColor, accentColor), radius = rad, center = Offset(cx, cy))
                drawCircle(color = Color.Black.copy(alpha = 0.35f), radius = rad, center = Offset(cx, cy), style = Stroke(width = cs * 0.025f))
                badgeTextPaint.textSize = cs * 0.22f
                val bm = badgeTextPaint.fontMetrics
                drawContext.canvas.nativeCanvas.drawText(badgeText, cx, cy - (bm.ascent + bm.descent) / 2f, badgeTextPaint)
            }

            // Draw snapping-back piece (150ms illegal drag animation)
            if (snapBackFrom in 0..63 && snapBackPiece != '.') {
                val painter = painterFor(snapBackPiece)
                if (painter != null) {
                    val pos = snapBackPos.value
                    translate(left = pos.x - pieceSize / 2f, top = pos.y - pieceSize / 2f) {
                        with(painter) { draw(size = Size(pieceSize, pieceSize)) }
                    }
                }
            }

            // Draw dragged piece slightly enlarged above pointer
            if (draggingFrom in 0..63 && draggingFrom < displayBoard.length && displayBoard[draggingFrom] != '.') {
                val painter = painterFor(displayBoard[draggingFrom])
                if (painter != null) {
                    val dragSize = cs * 1.12f
                    translate(
                        left = dragOffset.x - dragSize / 2f,
                        top = dragOffset.y - dragSize / 2f - cs * 0.16f
                    ) {
                        with(painter) { draw(size = Size(dragSize, dragSize)) }
                    }
                }
            }
        }
    }
}

/** Compact 4x4 live board preview used inside the Appearance settings picker. */
@Composable
fun MiniBoardPreview(palette: BoardPalette, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.clip(RoundedCornerShape(CoachDimens.RadiusSm))) {
        val cs = min(size.width, size.height) / 4f
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                val isLight = ((r + c) and 1) == 0
                val col = when {
                    r == 2 && c == 1 -> palette.lastLight
                    r == 1 && c == 1 -> palette.lastDark
                    isLight -> palette.light
                    else -> palette.dark
                }
                drawRect(color = col, topLeft = Offset(c * cs, r * cs), size = Size(cs, cs))
            }
        }
    }
}

private fun DrawScope.drawBoardArrow(start: Offset, end: Offset, cs: Float, color: Color) {
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = cs * 0.34f
    val headHalf = cs * 0.20f
    val shaftEnd = Offset(
        end.x - (headLen * 0.72f * cos(angle)).toFloat(),
        end.y - (headLen * 0.72f * sin(angle)).toFloat()
    )
    drawLine(
        color = color,
        start = start,
        end = shaftEnd,
        strokeWidth = cs * 0.13f,
        cap = StrokeCap.Round
    )
    val left = Offset(
        end.x - (headLen * cos(angle) - headHalf * sin(angle)).toFloat(),
        end.y - (headLen * sin(angle) + headHalf * cos(angle)).toFloat()
    )
    val right = Offset(
        end.x - (headLen * cos(angle) + headHalf * sin(angle)).toFloat(),
        end.y - (headLen * sin(angle) - headHalf * cos(angle)).toFloat()
    )
    val path = Path().apply {
        moveTo(end.x, end.y)
        lineTo(left.x, left.y)
        lineTo(right.x, right.y)
        close()
    }
    drawPath(path, color = color)
}

@Composable
fun PromotionPickerDialog(
    isWhite: Boolean,
    onSelect: (Char) -> Unit,
    onDismiss: () -> Unit,
) {
    val options = listOf('q' to "Queen", 'r' to "Rook", 'b' to "Bishop", 'n' to "Knight")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CoachColors.SurfaceElevated,
        shape = RoundedCornerShape(CoachDimens.RadiusLg),
        title = { Text("Promote pawn", color = CoachColors.TextPrimary, fontWeight = FontWeight.SemiBold) },
        text = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (code, name) ->
                    val ch = if (isWhite) code.uppercaseChar() else code
                    val resId = pieceDrawableRes(ch)
                    val tileBg = if (isWhite) Color(0xFF47505A) else Color(0xFFE6E3DC)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(CoachDimens.RadiusMd))
                            .clickable { onSelect(code) }
                            .padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = tileBg,
                            shape = RoundedCornerShape(CoachDimens.RadiusMd),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                if (resId != 0) {
                                    Image(
                                        painter = painterResource(resId),
                                        contentDescription = name,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }
                        Text(name, fontSize = 11.sp, color = CoachColors.TextSecondary, maxLines = 1)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = CoachColors.TextSecondary) }
        }
    )
}
