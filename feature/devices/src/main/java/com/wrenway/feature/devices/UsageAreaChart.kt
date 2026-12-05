package com.wrenway.feature.devices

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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.model.TrafficPoint
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * Traffic history area chart with horizontal grid lines, a Y axis with automatic
 * KB/MB/GB units and a thinned set of X axis time labels that never overlaps.
 */
@Composable
fun UsageAreaChart(
    points: List<TrafficPoint>,
    range: UsageRange,
    uploadColor: Color,
    downloadColor: Color,
    gridColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 8.sp, color = labelColor)

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas

        val yGutter = 40.dp.toPx()
        val bottomGutter = 16.dp.toPx()
        val topInset = 4.dp.toPx()
        val left = yGutter
        val right = size.width
        val top = topInset
        val bottom = size.height - bottomGutter
        val plotWidth = right - left
        val plotHeight = bottom - top
        if (plotWidth <= 0f || plotHeight <= 0f) return@Canvas

        val maxBytes = points.maxOfOrNull { max(it.uploadBytes, it.downloadBytes) } ?: 0L
        val yAxis = ByteAxis.of(maxBytes)

        val gridLevels = 4
        for (level in 0 until gridLevels) {
            val fraction = level / (gridLevels - 1f)
            val y = bottom - fraction * plotHeight
            drawLine(
                color = gridColor,
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.dp.toPx(),
            )
            val label = formatAxisValue(yAxis.maxBytes * fraction, yAxis)
            val layout = textMeasurer.measure(AnnotatedString(label), labelStyle)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    x = left - layout.size.width - 4.dp.toPx(),
                    y = (y - layout.size.height / 2f).coerceIn(0f, size.height - layout.size.height),
                ),
            )
        }

        // Axis lines: vertical Y axis and horizontal X axis.
        val axisColor = labelColor.copy(alpha = 0.35f)
        drawLine(
            color = axisColor,
            start = Offset(left, top),
            end = Offset(left, bottom),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = axisColor,
            start = Offset(left, bottom),
            end = Offset(right, bottom),
            strokeWidth = 1.dp.toPx(),
        )

        drawTimeLabels(
            points = points,
            range = range,
            textMeasurer = textMeasurer,
            labelStyle = labelStyle,
            left = left,
            right = right,
            plotWidth = plotWidth,
            y = bottom + 2.dp.toPx(),
        )

        if (points.size < 2 || maxBytes <= 0L) return@Canvas

        fun series(selector: (TrafficPoint) -> Long): List<Offset> =
            points.mapIndexed { index, point ->
                val x = left + plotWidth * index / (points.size - 1f)
                val ratio = (selector(point).toDouble() / yAxis.maxBytes).coerceIn(0.0, 1.0).toFloat()
                Offset(x, bottom - ratio * plotHeight)
            }

        val downloadPoints = series { it.downloadBytes }
        val uploadPoints = series { it.uploadBytes }
        val lineWidth = 2.dp.toPx()

        val downloadPath = smoothPath(downloadPoints)
        val downloadFill = Path().apply {
            addPath(downloadPath)
            lineTo(downloadPoints.last().x, bottom)
            lineTo(downloadPoints.first().x, bottom)
            close()
        }
        drawPath(
            path = downloadFill,
            brush = Brush.verticalGradient(
                colors = listOf(downloadColor.copy(alpha = 0.20f), Color.Transparent),
                startY = top,
                endY = bottom,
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTimeLabels(
    points: List<TrafficPoint>,
    range: UsageRange,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    labelStyle: TextStyle,
    left: Float,
    right: Float,
    plotWidth: Float,
    y: Float,
) {
    if (points.isEmpty()) return
    val candidates = xLabelIndices(points.size, range)
    if (candidates.isEmpty()) return

    val labels = candidates.map { formatTimeLabel(points[it].timestamp, range) }
    val widest = labels.maxOf { textMeasurer.measure(AnnotatedString(it), labelStyle).size.width }
    val maxLabels = (plotWidth / (widest + 10.dp.toPx())).toInt().coerceAtLeast(2)
    val stride = ceil(candidates.size / maxLabels.toFloat()).toInt().coerceAtLeast(1)
    val kept = candidates.filterIndexed { index, _ -> index % stride == 0 }
    val indices = if (kept.lastOrNull() != candidates.last() && kept.size < maxLabels) {
        kept + candidates.last()
    } else {
        kept
    }

    indices.forEach { index ->
        val layout = textMeasurer.measure(
            AnnotatedString(formatTimeLabel(points[index].timestamp, range)),
            labelStyle,
        )
        val x = left + plotWidth * index / (points.size - 1f) - layout.size.width / 2f
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                x = x.coerceIn(left, (right - layout.size.width).coerceAtLeast(left)),
                y = y,
            ),
        )
    }
}

private fun xLabelIndices(count: Int, range: UsageRange): List<Int> {
    val step = when (range) {
        UsageRange.DAY -> 6
        UsageRange.WEEK -> 4
        UsageRange.MONTH -> 5
    }
    val result = ArrayList<Int>()
    var index = 0
    while (index < count) {
        result += index
        index += step
    }
    return result
}

private fun formatTimeLabel(timestamp: String, range: UsageRange): String {
    val time = runCatching { OffsetDateTime.parse(timestamp) }.getOrNull() ?: return ""
    val pattern = when (range) {
        UsageRange.DAY -> "HH:mm"
        UsageRange.WEEK, UsageRange.MONTH -> "M/d"
    }
    return time.format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}

private data class ByteAxis(
    val unitBytes: Double,
    val unitLabel: String,
    val maxBytes: Double,
) {
    companion object {
        private val units = listOf(
            1024.0 * 1024.0 * 1024.0 * 1024.0 to "TB",
            1024.0 * 1024.0 * 1024.0 to "GB",
            1024.0 * 1024.0 to "MB",
            1024.0 to "KB",
            1.0 to "B",
        )

        fun of(rawMaxBytes: Long): ByteAxis {
            val value = rawMaxBytes.coerceAtLeast(1024L).toDouble()
            val (unitBytes, unitLabel) = units.firstOrNull { value >= it.first } ?: units.last()
            val scaled = value / unitBytes
            val exponent = floor(log10(scaled))
            val base = 10.0.pow(exponent)
            val normalized = scaled / base
            val niceNormalized = when {
                normalized <= 1.0 -> 1.0
                normalized <= 2.0 -> 2.0
                normalized <= 2.5 -> 2.5
                normalized <= 5.0 -> 5.0
                else -> 10.0
            }
            return ByteAxis(
                unitBytes = unitBytes,
                unitLabel = unitLabel,
                maxBytes = niceNormalized * base * unitBytes,
            )
        }
    }
}

private fun formatAxisValue(bytes: Double, axis: ByteAxis): String {
    if (bytes <= 0.0) return "0"
    val value = bytes / axis.unitBytes
    val text = when {
        value >= 10.0 -> String.format(Locale.US, "%.0f", value)
        value >= 1.0 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }.trimEnd('0').trimEnd('.')
    return "$text ${axis.unitLabel}"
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
