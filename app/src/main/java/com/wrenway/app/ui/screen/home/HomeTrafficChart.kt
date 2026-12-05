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
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.proxy.TrafficSample
import java.util.Locale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

private const val CHART_SLOTS = 60

@Composable
internal fun LiveTrafficChart(
    samples: List<TrafficSample>,
    uploadColor: Color,
    downloadColor: Color,
    gridColor: Color,
    labelColor: Color,
    windowLabel: String,
    modifier: Modifier = Modifier,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextStyle(fontSize = 9.sp, color = labelColor)

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val lineWidth = 2.dp.toPx()
        val bottomGutter = 16.dp.toPx()
        val topInset = 2.dp.toPx()
        val plotBottom = height - bottomGutter
        val plotHeight = plotBottom - topInset
        val plotWidth = width
        if (plotHeight <= 0f) return@Canvas

        val peakBytes = samples.maxOfOrNull { max(it.upload, it.download) } ?: 0L
        val axisMaxBits = niceBitrateCeil(peakBytes.coerceAtLeast(0L) * 8.0)
        val axisMaxBytes = (axisMaxBits / 8.0).coerceAtLeast(1.0)

        // Grid lines share the dynamic Y axis, so the top line is the max throughput.
        val gridLevels = 4
        for (level in 0 until gridLevels) {
            val fraction = level / (gridLevels - 1f)
            val y = plotBottom - fraction * plotHeight
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(plotWidth, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        fun pointsOf(selector: (TrafficSample) -> Long): List<Offset> {
            val startSlot = CHART_SLOTS - samples.size
            return samples.mapIndexed { index, sample ->
                val x = plotWidth * (startSlot + index) / (CHART_SLOTS - 1).toFloat()
                val ratio = (selector(sample) / axisMaxBytes).coerceIn(0.0, 1.0)
                Offset(x, plotBottom - (ratio * plotHeight).toFloat())
            }
        }

        if (samples.size >= 2) {
            val downloadPoints = pointsOf { it.download }
            val uploadPoints = pointsOf { it.upload }

            val downloadPath = smoothPath(downloadPoints)
            val downloadFill = Path().apply {
                addPath(downloadPath)
                lineTo(downloadPoints.last().x, plotBottom)
                lineTo(downloadPoints.first().x, plotBottom)
                close()
            }
            drawPath(
                path = downloadFill,
                brush = Brush.verticalGradient(
                    colors = listOf(downloadColor.copy(alpha = 0.24f), Color.Transparent),
                    startY = topInset,
                    endY = plotBottom,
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

            drawPeak(
                samples = samples,
                downloadPoints = downloadPoints,
                uploadPoints = uploadPoints,
                plotWidth = plotWidth,
                plotBottom = plotBottom,
                topInset = topInset,
                textMeasurer = textMeasurer,
                labelColor = labelColor,
            )
        }

        // Max throughput label in the top right corner.
        val maxLabel = formatBitrate(axisMaxBits)
        val maxLayout = textMeasurer.measure(AnnotatedString(maxLabel), labelStyle)
        drawText(
            textLayoutResult = maxLayout,
            topLeft = Offset(plotWidth - maxLayout.size.width, 0f),
        )

        // X axis: oldest window on the left, now on the right.
        val windowLayout = textMeasurer.measure(AnnotatedString(windowLabel), labelStyle)
        drawText(
            textLayoutResult = windowLayout,
            topLeft = Offset(0f, plotBottom + 2.dp.toPx()),
        )
        val zeroLayout = textMeasurer.measure(AnnotatedString("0"), labelStyle)
        drawText(
            textLayoutResult = zeroLayout,
            topLeft = Offset(plotWidth - zeroLayout.size.width, plotBottom + 2.dp.toPx()),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPeak(
    samples: List<TrafficSample>,
    downloadPoints: List<Offset>,
    uploadPoints: List<Offset>,
    plotWidth: Float,
    plotBottom: Float,
    topInset: Float,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    labelColor: Color,
) {
    val peakIndex = samples.indices.maxByOrNull { max(samples[it].upload, samples[it].download) }
        ?: return
    val sample = samples[peakIndex]
    val peak = max(sample.upload, sample.download)
    if (peak <= 0L) return

    val isDownload = sample.download >= sample.upload
    val point = if (isDownload) downloadPoints[peakIndex] else uploadPoints[peakIndex]
    val color = if (isDownload) TrafficDownloadColor else TrafficUploadColor

    drawCircle(color = color, radius = 2.5.dp.toPx(), center = point)

    val label = formatBitrate(peak * 8.0)
    val textLayout = textMeasurer.measure(
        AnnotatedString(label),
        TextStyle(fontSize = 9.sp, color = labelColor),
    )
    val x = (point.x - textLayout.size.width / 2f).coerceIn(0f, (plotWidth - textLayout.size.width).coerceAtLeast(0f))
    val y = (point.y - textLayout.size.height - 4.dp.toPx()).coerceIn(topInset, plotBottom - textLayout.size.height)
    drawText(textLayoutResult = textLayout, topLeft = Offset(x, y))
}

private fun niceBitrateCeil(bitsPerSecond: Double): Double {
    val value = if (bitsPerSecond <= 0.0) 1_000_000.0 else bitsPerSecond
    val exponent = floor(log10(value))
    val base = 10.0.pow(exponent)
    val normalized = value / base
    val nice = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 2.5 -> 2.5
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    return nice * base
}

private fun formatBitrate(bitsPerSecond: Double): String {
    if (bitsPerSecond <= 0.0) return "0 bps"
    val (value, unit) = when {
        bitsPerSecond >= 1_000_000_000.0 -> bitsPerSecond / 1_000_000_000.0 to "Gbps"
        bitsPerSecond >= 1_000_000.0 -> bitsPerSecond / 1_000_000.0 to "Mbps"
        bitsPerSecond >= 1_000.0 -> bitsPerSecond / 1_000.0 to "Kbps"
        else -> bitsPerSecond to "bps"
    }
    val text = if (value >= 10.0 || value % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", value)
    } else {
        String.format(Locale.US, "%.1f", value)
    }
    return "$text $unit"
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
