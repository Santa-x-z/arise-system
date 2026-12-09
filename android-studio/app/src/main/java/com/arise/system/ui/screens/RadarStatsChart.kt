package com.arise.system.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import com.arise.system.theme.AriseColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RadarStatsChart(values: List<Pair<String, Float>>) {
    if (values.size < 3) return

    Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(300.dp)) {
            val count = values.size
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val radius = minOf(size.width * 0.31f, size.height * 0.32f)
            val labelPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(165, 190, 215)
                textSize = 10.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
            }
            val valuePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.rgb(91, 224, 255)
                textSize = 10.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            }

            fun point(index: Int, fraction: Float): Pair<Float, Float> {
                val angle = -PI / 2.0 + 2.0 * PI * index / count
                return (centerX + cos(angle).toFloat() * radius * fraction) to
                    (centerY + sin(angle).toFloat() * radius * fraction)
            }

            for (ring in 1..4) {
                val fraction = ring / 4f
                val ringPath = Path()
                values.indices.forEach { index ->
                    val (x, y) = point(index, fraction)
                    if (index == 0) ringPath.moveTo(x, y) else ringPath.lineTo(x, y)
                }
                ringPath.close()
                drawPath(ringPath, AriseColors.BorderSubtle, style = Stroke(width = 1.dp.toPx()))
            }

            values.indices.forEach { index ->
                val (x, y) = point(index, 1f)
                drawLine(AriseColors.BorderSubtle, androidx.compose.ui.geometry.Offset(centerX, centerY), androidx.compose.ui.geometry.Offset(x, y), 1.dp.toPx())
            }

            val dataPath = Path()
            values.forEachIndexed { index, item ->
                val (x, y) = point(index, item.second.coerceIn(0f, 100f) / 100f)
                if (index == 0) dataPath.moveTo(x, y) else dataPath.lineTo(x, y)
            }
            dataPath.close()
            drawPath(dataPath, AriseColors.ElectricBlue.copy(alpha = 0.22f))
            drawPath(dataPath, AriseColors.IcyCyan, style = Stroke(width = 2.5.dp.toPx()))

            values.forEachIndexed { index, item ->
                val (x, y) = point(index, 1.22f)
                drawContext.canvas.nativeCanvas.drawText(item.first, x, y, labelPaint)
                val (vx, vy) = point(index, 0.88f)
                drawContext.canvas.nativeCanvas.drawText(item.second.toInt().toString(), vx, vy, valuePaint)
            }
        }
    }
}
