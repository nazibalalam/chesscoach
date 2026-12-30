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


@Composable
fun MiniBoardPreview(palette: BoardPalette, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(LocalThemeSpec.current.shapes.sm)
    Canvas(modifier = modifier.clip(shape)) {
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

/** Compact 2x2 live piece set preview rendering Knight + Queen on the active board palette. */
@Composable
fun MiniPieceSetPreview(
    pieceSet: PieceSet,
    palette: BoardPalette,
    modifier: Modifier = Modifier,
) {
    val painters = rememberPiecePainters(pieceSet)
    val shape = RoundedCornerShape(LocalThemeSpec.current.shapes.sm)
    Canvas(modifier = modifier.clip(shape)) {
        val cs = min(size.width, size.height) / 2f
        val samples = listOf('K' to palette.light, 'n' to palette.dark, 'q' to palette.dark, 'P' to palette.light)
        samples.forEachIndexed { idx, (pc, bg) ->
            val r = idx / 2
            val c = idx % 2
            drawRect(color = bg, topLeft = Offset(c * cs, r * cs), size = Size(cs, cs))
            painters[pc]?.let { painter ->
                val pad = cs * 0.06f
                translate(left = c * cs + pad, top = r * cs + pad) {
                    with(painter) { draw(size = Size(cs - pad * 2f, cs - pad * 2f)) }
                }
            }
        }
    }
}

internal fun DrawScope.drawBoardArrow(
    start: Offset,
    end: Offset,
    cs: Float,
    color: Color,
    style: ArrowLayerStyle,
) {
    val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
    val headLen = cs * style.headLenRatio
    val headHalf = cs * style.headHalfRatio
    val shaftEnd = Offset(
        end.x - (headLen * 0.72f * cos(angle)).toFloat(),
        end.y - (headLen * 0.72f * sin(angle)).toFloat()
    )
    val dashEffect = if (style.dashed) {
        PathEffect.dashPathEffect(floatArrayOf(cs * 0.16f, cs * 0.12f), 0f)
    } else null
    drawLine(
        color = color,
        start = start,
        end = shaftEnd,
        strokeWidth = cs * style.strokeWidthRatio,
        cap = StrokeCap.Round,
        pathEffect = dashEffect,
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
    val spec = LocalThemeSpec.current
    val c = spec.colors
    val painters = rememberPiecePainters(LocalPieceSet.current)
    val options = listOf('q' to "Queen", 'r' to "Rook", 'b' to "Bishop", 'n' to "Knight")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        shape = RoundedCornerShape(spec.shapes.lg),
        title = {
            Text(
                "Promote pawn",
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                color = c.textPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        },
        text = {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (code, name) ->
                    val ch = if (isWhite) code.uppercaseChar() else code
                    val painter = painters[ch]
                    val tileBg = if (isWhite) Color(0xFF47505A) else Color(0xFFE6E3DC)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(spec.shapes.md))
                            .clickable { onSelect(code) }
                            .padding(vertical = 4.dp)
                            .testTag("promo_option_$code"),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            color = tileBg,
                            shape = RoundedCornerShape(spec.shapes.md),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                if (painter != null) {
                                    Image(
                                        painter = painter,
                                        contentDescription = name,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            name,
                            style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = c.textSecondary)
            }
        }
    )
}
