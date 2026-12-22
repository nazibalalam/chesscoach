package com.chesscoach.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import com.chesscoach.app.ui.theme.TabularMono
import com.chesscoach.app.ui.theme.parseHexColor

@Composable
fun HorizontalEvalBar(
    winPctWhite: Double,
    evalText: String,
    modifier: Modifier = Modifier,
) {
    val whiteFrac = (winPctWhite.toFloat() / 100f).coerceIn(0.03f, 0.97f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF2E2C28)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .weight(whiteFrac)
                .background(Color(0xFFEAE6DC)),
            contentAlignment = Alignment.CenterStart
        ) {
            if (whiteFrac >= 0.45f && evalText.isNotEmpty()) {
                Text(
                    evalText,
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFF1F1E1A),
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .weight(1f - whiteFrac)
                .background(Color(0xFF2C2B28)),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (whiteFrac < 0.45f && evalText.isNotEmpty()) {
                Text(
                    evalText,
                    style = TabularMono.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFEDEAE2),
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CoachColors.Surface)
            .pointerInput(evalGraph.size) {
                detectTapGestures { offset ->
                    if (evalGraph.size <= 1 || size.width <= 0) return@detectTapGestures
                    val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val idx = (frac * (evalGraph.size - 1)).toInt().coerceIn(0, evalGraph.size - 1)
                    onPickPly(idx)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp)) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            // Midline
            drawLine(
                color = CoachColors.Border,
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

            drawPath(areaPath, color = Color(0xFFE6E2D8).copy(alpha = 0.16f))
            drawPath(linePath, color = Color(0xFFE6E2D8).copy(alpha = 0.85f), style = Stroke(width = 2.5f))

            // Cursor line
            val cx = (cursor.coerceIn(0, n).toFloat() / n.toFloat()) * w
            drawLine(
                color = CoachColors.AccentBlue,
                start = Offset(cx, 0f),
                end = Offset(cx, h),
                strokeWidth = 2.5f
            )

            // Notable move markers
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
