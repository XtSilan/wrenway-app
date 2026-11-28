package com.wrenway.feature.devices

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.max

/**
 * A soft area chart without grids or axes. Renders a smooth cubic curve through the
 * points and a vertical fade under it. With all-zero data it draws a gentle flat line.
 */
@Composable
fun UsageAreaChart(
    points: List<Float>,
    lineColor: Color,
    fillColor: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 3f,
) {
    Canvas(modifier = modifier) {
        val count = points.size
        if (count < 2) return@Canvas
        val maxValue = max(points.maxOrNull() ?: 0f, 0.0001f)
        val stepX = size.width / (count - 1f)
        // Keep the zero baseline slightly above the bottom edge so the curve stays visible.
        val bottom = size.height * 0.92f
        val usableHeight = size.height * 0.78f
        val coords = ArrayList<Offset>(count)
        for (i in 0 until count) {
            val ratio = points[i] / maxValue
            coords += Offset(i * stepX, bottom - ratio * usableHeight)
        }

        val linePath = Path().apply {
            moveTo(coords[0].x, coords[0].y)
            for (i in 1 until count) {
                val prev = coords[i - 1]
                val cur = coords[i]
                val midX = (prev.x + cur.x) / 2f
                cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
            }
        }
        val areaPath = Path().apply {
            addPath(linePath)
            lineTo(coords.last().x, bottom)
            lineTo(coords.first().x, bottom)
            close()
        }
        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(fillColor, fillColor.copy(alpha = 0f)),
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = strokeWidth),
        )
    }
}
