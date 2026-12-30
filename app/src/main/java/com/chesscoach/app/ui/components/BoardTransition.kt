package com.chesscoach.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.nativebridge.ArrowDto
import com.chesscoach.app.ui.theme.BoardPalette
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.parseHexColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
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

@Immutable
internal data class MoveSlide(val piece: Char, val from: Int, val to: Int)

@Immutable
internal data class BoardTransition(
    val slides: List<MoveSlide>,
    val capturedSq: Int = -1,
    val capturedPiece: Char = '.',
) {
    val isCapture: Boolean get() = capturedPiece != '.'
    val destSquares: Set<Int> get() = slides.map { it.to }.toSet()
}

/**
 * Computes a deterministic single-move transition between two 64-char boards.
 * Returns null if more than one move occurred (FEN load, jump, new game) so
 * animations never play wildly across unrelated positions.
 */
internal fun computeSingleMoveTransition(prev: String, next: String): BoardTransition? {
    if (prev.length != 64 || next.length != 64 || prev == next) return null
    val emptied = mutableListOf<Int>()
    val filledOrReplaced = mutableListOf<Int>()
    for (sq in 0 until 64) {
        val a = prev[sq]
        val b = next[sq]
        if (a == b) continue
        if (b == '.') emptied.add(sq) else filledOrReplaced.add(sq)
    }

    // Standard move or capture: 1 emptied square, 1 destination square
    if (emptied.size == 1 && filledOrReplaced.size == 1) {
        val from = emptied[0]
        val to = filledOrReplaced[0]
        val movedPiece = next[to]
        val prevAtTo = prev[to]
        return BoardTransition(
            slides = listOf(MoveSlide(piece = movedPiece, from = from, to = to)),
            capturedSq = if (prevAtTo != '.') to else -1,
            capturedPiece = prevAtTo,
        )
    }

    // En passant capture: 2 emptied (moving pawn + captured pawn), 1 filled
    if (emptied.size == 2 && filledOrReplaced.size == 1) {
        val to = filledOrReplaced[0]
        val movedPiece = next[to]
        val from = emptied.firstOrNull { prev[it] == movedPiece } ?: return null
        val capSq = emptied.firstOrNull { it != from } ?: -1
        return BoardTransition(
            slides = listOf(MoveSlide(piece = movedPiece, from = from, to = to)),
            capturedSq = capSq,
            capturedPiece = if (capSq in 0..63) prev[capSq] else '.',
        )
    }

    // Castling: 2 emptied (king + rook), 2 filled (king + rook)
    if (emptied.size == 2 && filledOrReplaced.size == 2) {
        val slides = mutableListOf<MoveSlide>()
        for (to in filledOrReplaced) {
            val pc = next[to]
            val from = emptied.firstOrNull { prev[it] == pc } ?: return null
            slides.add(MoveSlide(piece = pc, from = from, to = to))
        }
        return if (slides.size == 2) BoardTransition(slides = slides) else null
    }

    return null
}

/**
 * Interactive Compose Canvas chessboard supporting 4 bundled offline piece sets,
 * typed arrow layers (with independent toggles), cancel-safe move/capture/castling
 * animations, subtle ambient check/hint breathing, and optional synthesized sound effects.
 */
