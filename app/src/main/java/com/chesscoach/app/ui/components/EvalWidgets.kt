package com.chesscoach.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.ui.theme.LocalThemeSpec
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.moveClassColor

/**
 * Classic vertical evaluation bar docked right beside the chessboard.
 * Always displays a clear numeric score (defaults to "0.0" before engine evaluation).
 */
@Composable
fun VerticalEvalBar(
    winPctWhite: Double,
    evalText: String,
    flipped: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val label = evalText.ifBlank { "0.0" }
    val rawWhiteFrac = (winPctWhite.toFloat() / 100f).coerceIn(0.05f, 0.95f)
    val animate = LocalMotionPreferences.current.moveAnimationsEnabled
    val whiteFrac by animateFloatAsState(
        targetValue = rawWhiteFrac,
        animationSpec = tween(durationMillis = if (animate) 280 else 0, easing = FastOutSlowInEasing),
        label = "vertical_eval_bar",
    )
    val blackFrac = 1f - whiteFrac
    val whiteSide = Color(0xFFEEEBE4)
    val blackSide = Color(0xFF23272C)
    val whiteWinning = winPctWhite >= 50.0

    val topIsWhite = flipped
    val topFrac = if (topIsWhite) whiteFrac else blackFrac
    val bottomFrac = 1f - topFrac
    val topColor = if (topIsWhite) whiteSide else blackSide
    val bottomColor = if (topIsWhite) blackSide else whiteSide

    val spec = LocalThemeSpec.current
    val barShape = RoundedCornerShape(spec.shapes.sm)
    Column(
        modifier = modifier
            .width(30.dp)
            .clip(barShape)
            .border(0.75.dp, spec.colors.border, barShape)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(topFrac)
                .background(topColor),
            contentAlignment = Alignment.TopCenter
        ) {
            if ((topIsWhite && whiteWinning) || (!topIsWhite && !whiteWinning)) {
                Text(
                    label,
                    style = TabularMono.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = if (topIsWhite) Color(0xFF1A1C1E) else Color(0xFFEEEBE4),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp, start = 1.dp, end = 1.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(bottomFrac)
                .background(bottomColor),
            contentAlignment = Alignment.BottomCenter
        ) {
            if ((!topIsWhite && whiteWinning) || (topIsWhite && !whiteWinning)) {
                Text(
                    label,
                    style = TabularMono.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                    color = if (!topIsWhite) Color(0xFF1A1C1E) else Color(0xFFEEEBE4),
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 4.dp, start = 1.dp, end = 1.dp)
                )
            }
        }
    }
}

@Composable
fun HorizontalEvalBar(
    winPctWhite: Double,
    evalText: String,
    modifier: Modifier = Modifier,
) {
    val label = evalText.ifBlank { "0.0" }
    val rawWhiteFrac = (winPctWhite.toFloat() / 100f).coerceIn(0.05f, 0.95f)
    val animate = LocalMotionPreferences.current.moveAnimationsEnabled
    val whiteFrac by animateFloatAsState(
        targetValue = rawWhiteFrac,
        animationSpec = tween(durationMillis = if (animate) 280 else 0, easing = FastOutSlowInEasing),
        label = "horizontal_eval_bar",
    )
    val whiteSide = Color(0xFFEEEBE4)
    val blackSide = Color(0xFF23272C)
    val spec = LocalThemeSpec.current
    val barShape = RoundedCornerShape(spec.shapes.sm)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(barShape)
            .border(0.75.dp, spec.colors.border, barShape)
            .background(blackSide),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .weight(whiteFrac)
                .background(whiteSide),
            contentAlignment = Alignment.CenterStart
        ) {
            if (whiteFrac >= 0.48f) {
                Text(
                    label,
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFF1A1C1E),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f - whiteFrac)
                .background(blackSide),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (whiteFrac < 0.48f) {
                Text(
                    label,
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = Color(0xFFEEEBE4),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}

@Composable
fun EvalGraph(
    evalGraph: List<Double?>,
    moves: List<MoveItemDto>,
    cursor: Int,
    onPickPly: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val spec = LocalThemeSpec.current
    val surfaceColor = spec.colors.surface
    val borderColor = spec.colors.border
    val cursorColor = spec.colors.info
    val isLight = spec.isLight
    val lineColor = if (isLight) Color(0xFF2D333B) else Color(0xFFE6E8EC)
    val areaColor = if (isLight) Color(0xFF2D333B).copy(alpha = 0.14f) else Color(0xFFE6E8EC).copy(alpha = 0.16f)

    // Resolve all move colors in Composable scope before Canvas DrawScope
    val dotColors: Map<Int, Color> = moves.filter { it.reviewed }.associate { m ->
        m.ply to moveClassColor(m.cls, m.color)
    }

    val graphShape = RoundedCornerShape(spec.shapes.md)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(72.dp)
            .clip(graphShape)
            .background(surfaceColor)
            .border(1.dp, borderColor, graphShape)
            .pointerInput(evalGraph.size) {
                detectTapGestures { offset ->
                    if (evalGraph.size <= 1 || size.width <= 0) return@detectTapGestures
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val idx = (frac * (evalGraph.size - 1)).toInt().coerceIn(0, evalGraph.size - 1)
                    onPickPly(idx)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            drawLine(
                color = borderColor,
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx()
            )

            if (evalGraph.size < 2) return@Canvas
            val n = evalGraph.size - 1
            val linePath = Path()
            val areaPath = Path()
            var started = false
            var lastVal = 50f

            for (i in evalGraph.indices) {
                val wp = evalGraph[i]?.toFloat() ?: lastVal
                lastVal = wp
                val x = (i.toFloat() / n.toFloat()) * w
                val y = h - (wp / 100f) * h
                if (!started) {
                    linePath.moveTo(x, y)
                    areaPath.moveTo(x, h)
                    areaPath.lineTo(x, y)
                    started = true
                } else {
                    linePath.lineTo(x, y)
                    areaPath.lineTo(x, y)
                }
            }
            areaPath.lineTo(w, h)
            areaPath.close()

            drawPath(areaPath, color = areaColor)
            drawPath(linePath, color = lineColor.copy(alpha = 0.85f), style = Stroke(width = 1.5.dp.toPx()))

            val cx = (cursor.coerceIn(0, n).toFloat() / n.toFloat()) * w
            drawLine(
                color = cursorColor,
                start = Offset(cx, 0f),
                end = Offset(cx, h),
                strokeWidth = 1.5.dp.toPx()
            )

            val dotR = 2.5.dp.toPx()
            for (m in moves) {
                val dotCol = dotColors[m.ply] ?: continue
                val idx = (m.ply + 1).coerceIn(0, n)
                val wp = evalGraph.getOrNull(idx)?.toFloat() ?: 50f
                val mx = (idx.toFloat() / n.toFloat()) * w
                val my = h - (wp / 100f) * h
                drawCircle(color = dotCol, radius = dotR, center = Offset(mx, my))
            }
        }
    }
}
