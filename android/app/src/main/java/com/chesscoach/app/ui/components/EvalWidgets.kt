package com.chesscoach.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chesscoach.app.nativebridge.MoveItemDto
import com.chesscoach.app.ui.theme.CoachColors
import com.chesscoach.app.ui.theme.CoachDimens
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.parseHexColor

@Composable
fun HorizontalEvalBar(
    winPctWhite: Double,
    evalText: String,
    modifier: Modifier = Modifier,
) {
    val whiteFrac = (winPctWhite.toFloat() / 100f).coerceIn(0.04f, 0.96f)
    val whiteSide = Color(0xFFEEEBE4)
    val blackSide = Color(0xFF282B30)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(20.dp)
            .clip(RoundedCornerShape(CoachDimens.RadiusSm))
            .border(0.5.dp, CoachColors.Border, RoundedCornerShape(CoachDimens.RadiusSm))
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
            if (whiteFrac >= 0.48f && evalText.isNotEmpty()) {
                Text(
                    evalText,
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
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
            if (whiteFrac < 0.48f && evalText.isNotEmpty()) {
                Text(
                    evalText,
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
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
    val surfaceColor = CoachColors.Surface
    val borderColor = CoachColors.Border
    val accentBlue = CoachColors.AccentBlue
    val isLight = CoachColors.isLight
    val lineColor = if (isLight) Color(0xFF2D333B) else Color(0xFFE6E8EC)
    val areaColor = if (isLight) Color(0xFF2D333B).copy(alpha = 0.14f) else Color(0xFFE6E8EC).copy(alpha = 0.16f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(CoachDimens.RadiusMd))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(CoachDimens.RadiusMd))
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
                strokeWidth = 1.5f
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
            drawPath(linePath, color = lineColor.copy(alpha = 0.85f), style = Stroke(width = 2.5f))

            val cx = (cursor.coerceIn(0, n).toFloat() / n.toFloat()) * w
            drawLine(
                color = accentBlue,
                start = Offset(cx, 0f),
                end = Offset(cx, h),
                strokeWidth = 2.5f
            )

            for (m in moves) {
                if (!m.reviewed) continue
                val notable = m.cls == "Brilliant" || m.cls == "Great" || m.cls == "Inaccuracy" || m.cls == "Mistake" || m.cls == "Blunder"
                if (!notable) continue
                val idx = (m.ply + 1).coerceIn(0, n)
                val wp = evalGraph.getOrNull(idx)?.toFloat() ?: 50f
                val mx = (idx.toFloat() / n.toFloat()) * w
                val my = h - (wp / 100f) * h
                drawCircle(color = parseHexColor(m.color), radius = 5f, center = Offset(mx, my))
            }
        }
    }
}
