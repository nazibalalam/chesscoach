package com.chesscoach.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.chesscoach.app.R

/**
 * Bundled offline chess piece styles.
 * CLASSIC uses the original cburnett VectorDrawable set; MODERN_FLAT, HIGH_CONTRAST,
 * and BOLD_CLASSIC render crisp DPI-independent vector silhouettes directly via Compose Canvas.
 */
enum class PieceSet(
    val id: String,
    val label: String,
    val subtitle: String,
) {
    CLASSIC("classic", "Classic", "Traditional cburnett"),
    MODERN_FLAT("modern_flat", "Modern Flat", "Clean geometric"),
    HIGH_CONTRAST("high_contrast", "High-Contrast", "Bold outlined clarity"),
    BOLD_CLASSIC("bold_classic", "Bold Classic", "Heavy Staunton");

    companion object {
        val allowed: List<PieceSet> = entries.toList()
        fun fromId(id: String): PieceSet = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

val LocalPieceSet = staticCompositionLocalOf { PieceSet.CLASSIC }

internal fun classicPieceDrawableRes(c: Char): Int = when (c) {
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
 * Returns a cached map of painters for all 12 chess pieces in the given [PieceSet].
 */
@Composable
fun rememberPiecePainters(pieceSet: PieceSet = LocalPieceSet.current): Map<Char, Painter> {
    if (pieceSet == PieceSet.CLASSIC) {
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
        return remember(pieceSet, pWP, pBP) {
            mapOf(
                'P' to pWP, 'N' to pWN, 'B' to pWB, 'R' to pWR, 'Q' to pWQ, 'K' to pWK,
                'p' to pBP, 'n' to pBN, 'b' to pBB, 'r' to pBR, 'q' to pBQ, 'k' to pBK,
            )
        }
    }

    return remember(pieceSet) {
        val keys = listOf('P', 'N', 'B', 'R', 'Q', 'K', 'p', 'n', 'b', 'r', 'q', 'k')
        keys.associateWith { ch -> StylizedPiecePainter(piece = ch, set = pieceSet) }
    }
}

private class StylizedPiecePainter(
    private val piece: Char,
    private val set: PieceSet,
) : Painter() {
    override val intrinsicSize: Size = Size(100f, 100f)

    override fun DrawScope.onDraw() {
        val w = size.width
        val h = size.height
        val s = minOf(w, h) / 100f
        val ox = (w - 100f * s) / 2f
        val oy = (h - 100f * s) / 2f

        val isWhite = piece.isUpperCase()
        val fillPrimary = when (set) {
            PieceSet.MODERN_FLAT -> if (isWhite) Color(0xFFF6F5F0) else Color(0xFF282D34)
            PieceSet.HIGH_CONTRAST -> if (isWhite) Color(0xFFFFFFFF) else Color(0xFF111317)
            PieceSet.BOLD_CLASSIC -> if (isWhite) Color(0xFFFBF3E2) else Color(0xFF262320)
            PieceSet.CLASSIC -> Color.White
        }
        val fillSecondary = when (set) {
            PieceSet.MODERN_FLAT -> if (isWhite) Color(0xFFE1DFD8) else Color(0xFF1C2026)
            PieceSet.HIGH_CONTRAST -> if (isWhite) Color(0xFFE8EAEE) else Color(0xFF000000)
            PieceSet.BOLD_CLASSIC -> if (isWhite) Color(0xFFE5D2B2) else Color(0xFF181513)
            PieceSet.CLASSIC -> Color.LightGray
        }
        val outline = when (set) {
            PieceSet.MODERN_FLAT -> if (isWhite) Color(0xFF2B3038) else Color(0xFFE5E8EC)
            PieceSet.HIGH_CONTRAST -> if (isWhite) Color(0xFF0D0F12) else Color(0xFFF7F9FC)
            PieceSet.BOLD_CLASSIC -> if (isWhite) Color(0xFF231F1B) else Color(0xFFECE2D0)
            PieceSet.CLASSIC -> Color.Black
        }
        val strokeW = when (set) {
            PieceSet.MODERN_FLAT -> 3.2f * s
            PieceSet.HIGH_CONTRAST -> 5.4f * s
            PieceSet.BOLD_CLASSIC -> 4.2f * s
            PieceSet.CLASSIC -> 3.0f * s
        }
        val detailCol = when (set) {
            PieceSet.MODERN_FLAT -> outline.copy(alpha = 0.55f)
            PieceSet.HIGH_CONTRAST -> outline
            PieceSet.BOLD_CLASSIC -> outline.copy(alpha = 0.85f)
            PieceSet.CLASSIC -> outline
        }

        val brush = Brush.verticalGradient(
            colors = listOf(fillPrimary, fillSecondary),
            startY = oy + 12f * s,
            endY = oy + 92f * s,
        )

        val bold = set == PieceSet.BOLD_CLASSIC
        val flat = set == PieceSet.MODERN_FLAT

        fun sx(x: Float) = ox + x * s
        fun sy(y: Float) = oy + y * s

        fun drawSilhouette(path: Path) {
            if (set == PieceSet.HIGH_CONTRAST) {
                // Thick outer halo ensures contrast even against matching square colors
                val halo = if (isWhite) Color.Black.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.72f)
                drawPath(path, halo, style = Stroke(width = strokeW + 2.8f * s, join = StrokeJoin.Round, cap = StrokeCap.Round))
            }
            drawPath(path, brush)
            drawPath(path, outline, style = Stroke(width = strokeW, join = StrokeJoin.Round, cap = StrokeCap.Round))
        }

        val strokeStyle = Stroke(width = (if (set == PieceSet.HIGH_CONTRAST) 3.4f else 2.6f) * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (piece.uppercaseChar()) {
            'P' -> {
                val baseW = if (bold) 66f else 60f
                val headR = if (flat) 13.5f else if (bold) 14.5f else 13f
                val p = Path().apply {
                    moveTo(sx(50f - baseW / 2f), sy(88f))
                    lineTo(sx(50f + baseW / 2f), sy(88f))
                    lineTo(sx(50f + baseW / 2f - 4f), sy(78f))
                    quadraticTo(sx(64f), sy(64f), sx(58f), sy(48f))
                    lineTo(sx(42f), sy(48f))
                    quadraticTo(sx(36f), sy(64f), sx(50f - baseW / 2f + 4f), sy(78f))
                    close()
                }
                drawSilhouette(p)
                // Collar
                drawRoundRect(
                    color = fillPrimary,
                    topLeft = Offset(sx(36f), sy(42f)),
                    size = Size(28f * s, 8f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                )
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(sx(36f), sy(42f)),
                    size = Size(28f * s, 8f * s),
                    cornerRadius = CornerRadius(4f * s, 4f * s),
                    style = Stroke(width = strokeW * 0.85f),
                )
                // Head
                if (set == PieceSet.HIGH_CONTRAST) {
                    val halo = if (isWhite) Color.Black.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.72f)
                    drawCircle(halo, radius = (headR + 3.2f) * s, center = Offset(sx(50f), sy(30f)))
                }
                drawCircle(brush, radius = headR * s, center = Offset(sx(50f), sy(30f)))
                drawCircle(outline, radius = headR * s, center = Offset(sx(50f), sy(30f)), style = Stroke(width = strokeW))
            }

            'R' -> {
                val p = Path().apply {
                    moveTo(sx(20f), sy(88f))
                    lineTo(sx(80f), sy(88f))
                    lineTo(sx(76f), sy(77f))
                    lineTo(sx(68f), sy(72f))
                    lineTo(sx(65f), sy(40f))
                    lineTo(sx(76f), sy(32f))
                    lineTo(sx(76f), sy(16f))
                    lineTo(sx(64f), sy(16f))
                    lineTo(sx(64f), sy(25f))
                    lineTo(sx(56f), sy(25f))
                    lineTo(sx(56f), sy(16f))
                    lineTo(sx(44f), sy(16f))
                    lineTo(sx(44f), sy(25f))
                    lineTo(sx(36f), sy(25f))
                    lineTo(sx(36f), sy(16f))
                    lineTo(sx(24f), sy(16f))
                    lineTo(sx(24f), sy(32f))
                    lineTo(sx(35f), sy(40f))
                    lineTo(sx(32f), sy(72f))
                    lineTo(sx(24f), sy(77f))
                    close()
                }
                drawSilhouette(p)
                if (!flat) {
                    drawLine(detailCol, Offset(sx(34f), sy(40f)), Offset(sx(66f), sy(40f)), strokeWidth = strokeStyle.width)
                    drawLine(detailCol, Offset(sx(30f), sy(74f)), Offset(sx(70f), sy(74f)), strokeWidth = strokeStyle.width)
                }
            }

            'N' -> {
                val p = Path().apply {
                    moveTo(sx(22f), sy(88f))
                    lineTo(sx(78f), sy(88f))
                    lineTo(sx(74f), sy(74f))
                    cubicTo(sx(79f), sy(52f), sx(76f), sy(24f), sx(54f), sy(15f))
                    lineTo(sx(45f), sy(11f))
                    lineTo(sx(44f), sy(22f))
                    cubicTo(sx(32f), sy(28f), sx(21f), sy(41f), sx(19f), sy(52f))
                    lineTo(sx(29f), sy(58f))
                    cubicTo(sx(37f), sy(52f), sx(43f), sy(48f), sx(46f), sy(46f))
                    cubicTo(sx(41f), sy(58f), sx(29f), sy(68f), sx(22f), sy(77f))
                    close()
                }
                drawSilhouette(p)
                // Eye & mane accent
                drawCircle(detailCol, radius = 3.2f * s, center = Offset(sx(43f), sy(32f)))
                if (!flat) {
                    val mane = Path().apply {
                        moveTo(sx(56f), sy(22f))
                        cubicTo(sx(69f), sy(34f), sx(70f), sy(54f), sx(66f), sy(72f))
                    }
                    drawPath(mane, detailCol, style = strokeStyle)
                }
            }

            'B' -> {
                val p = Path().apply {
                    moveTo(sx(20f), sy(88f))
                    lineTo(sx(80f), sy(88f))
                    lineTo(sx(74f), sy(78f))
                    quadraticTo(sx(64f), sy(72f), sx(62f), sy(60f))
                    cubicTo(sx(70f), sy(48f), sx(68f), sy(30f), sx(50f), sy(18f))
                    cubicTo(sx(32f), sy(30f), sx(30f), sy(48f), sx(38f), sy(60f))
                    quadraticTo(sx(36f), sy(72f), sx(26f), sy(78f))
                    close()
                }
                drawSilhouette(p)
                drawCircle(fillPrimary, radius = 5.5f * s, center = Offset(sx(50f), sy(13f)))
                drawCircle(outline, radius = 5.5f * s, center = Offset(sx(50f), sy(13f)), style = Stroke(width = strokeW * 0.85f))
                // Mitre cut
                drawLine(detailCol, Offset(sx(44f), sy(39f)), Offset(sx(56f), sy(39f)), strokeWidth = strokeStyle.width)
                drawLine(detailCol, Offset(sx(50f), sy(31f)), Offset(sx(50f), sy(49f)), strokeWidth = strokeStyle.width)
                if (!flat) {
                    drawLine(detailCol, Offset(sx(36f), sy(63f)), Offset(sx(64f), sy(63f)), strokeWidth = strokeStyle.width)
                }
            }

            'Q' -> {
                val p = Path().apply {
                    moveTo(sx(18f), sy(88f))
                    lineTo(sx(82f), sy(88f))
                    lineTo(sx(75f), sy(73f))
                    lineTo(sx(85f), sy(32f))
                    lineTo(sx(67f), sy(52f))
                    lineTo(sx(66f), sy(24f))
                    lineTo(sx(50f), sy(48f))
                    lineTo(sx(34f), sy(24f))
                    lineTo(sx(33f), sy(52f))
                    lineTo(sx(15f), sy(32f))
                    lineTo(sx(25f), sy(73f))
                    close()
                }
                drawSilhouette(p)
                listOf(Offset(15f, 27f), Offset(34f, 19f), Offset(66f, 19f), Offset(85f, 27f)).forEach { pt ->
                    drawCircle(fillPrimary, radius = 5.2f * s, center = Offset(sx(pt.x), sy(pt.y)))
                    drawCircle(outline, radius = 5.2f * s, center = Offset(sx(pt.x), sy(pt.y)), style = Stroke(width = strokeW * 0.8f))
                }
                drawCircle(fillPrimary, radius = 5.5f * s, center = Offset(sx(50f), sy(16f)))
                drawCircle(outline, radius = 5.5f * s, center = Offset(sx(50f), sy(16f)), style = Stroke(width = strokeW * 0.8f))
                if (!flat) {
                    drawLine(detailCol, Offset(sx(28f), sy(74f)), Offset(sx(72f), sy(74f)), strokeWidth = strokeStyle.width)
                }
            }

            'K' -> {
                // Crown cross
                drawLine(outline, Offset(sx(50f), sy(9f)), Offset(sx(50f), sy(28f)), strokeWidth = (strokeW + 2.4f * s), cap = StrokeCap.Round)
                drawLine(outline, Offset(sx(40f), sy(17f)), Offset(sx(60f), sy(17f)), strokeWidth = (strokeW + 2.4f * s), cap = StrokeCap.Round)
                drawLine(fillPrimary, Offset(sx(50f), sy(10.5f)), Offset(sx(50f), sy(26.5f)), strokeWidth = 2.8f * s, cap = StrokeCap.Round)
                drawLine(fillPrimary, Offset(sx(41.5f), sy(17f)), Offset(sx(58.5f), sy(17f)), strokeWidth = 2.8f * s, cap = StrokeCap.Round)

                val p = Path().apply {
                    moveTo(sx(19f), sy(88f))
                    lineTo(sx(81f), sy(88f))
                    lineTo(sx(75f), sy(72f))
                    cubicTo(sx(88f), sy(52f), sx(84f), sy(31f), sx(66f), sy(32f))
                    quadraticTo(sx(55f), sy(32f), sx(50f), sy(40f))
                    quadraticTo(sx(45f), sy(32f), sx(34f), sy(32f))
                    cubicTo(sx(16f), sy(31f), sx(12f), sy(52f), sx(25f), sy(72f))
                    close()
                }
                drawSilhouette(p)
                if (!flat) {
                    drawLine(detailCol, Offset(sx(50f), sy(40f)), Offset(sx(50f), sy(73f)), strokeWidth = strokeStyle.width)
                    drawLine(detailCol, Offset(sx(27f), sy(74f)), Offset(sx(73f), sy(74f)), strokeWidth = strokeStyle.width)
                }
            }
        }
    }
}
