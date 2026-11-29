package com.wrenway.app.ui.screen.home

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.wrenway.proxy.TrafficSample
import kotlin.math.max

private const val CHART_SLOTS = 60

@Composable
internal fun LiveTrafficChart(
    samples: List<TrafficSample>,
    uploadColor: Color,
    downloadColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val topPadding = 6.dp.toPx()
        val lineWidth = 2.dp.toPx()

        drawLine(
            color = gridColor,
            start = Offset(0f, height - lineWidth / 2),
            end = Offset(width, height - lineWidth / 2),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = gridColor,
            start = Offset(0f, (height - topPadding) / 2f),
            end = Offset(width, (height - topPadding) / 2f),
            strokeWidth = 1.dp.toPx(),
        )

        if (samples.size < 2) return@Canvas

        val peak = samples.maxOf { max(it.upload, it.download) }.coerceAtLeast(1024L).toFloat()
        val startSlot = CHART_SLOTS - samples.size

        fun pointsOf(selector: (TrafficSample) -> Long): List<Offset> {
            return samples.mapIndexed { index, sample ->
                val x = width * (startSlot + index) / (CHART_SLOTS - 1).toFloat()
                val ratio = (selector(sample) / peak).coerceIn(0f, 1f)
                val y = height - ratio * (height - topPadding)
                Offset(x, y)
            }
        }

        val downloadPoints = pointsOf { it.download }
        val uploadPoints = pointsOf { it.upload }

        val downloadPath = smoothPath(downloadPoints)
        val downloadFill = Path().apply {
            addPath(downloadPath)
            lineTo(width, height)
            lineTo(downloadPoints.first().x, height)
            close()
        }
        drawPath(
            path = downloadFill,
            brush = Brush.verticalGradient(
                colors = listOf(downloadColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = downloadPath,
            color = downloadColor,
            style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        drawPath(
            path = smoothPath(uploadPoints),
            color = uploadColor,
            style = Stroke(width = lineWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path

    path.moveTo(points.first().x, points.first().y)
    for (index in 1 until points.size) {
        val previous = points[index - 1]
        val current = points[index]
        val midX = (previous.x + current.x) / 2f
        path.cubicTo(midX, previous.y, midX, current.y, current.x, current.y)
    }
    return path
}
