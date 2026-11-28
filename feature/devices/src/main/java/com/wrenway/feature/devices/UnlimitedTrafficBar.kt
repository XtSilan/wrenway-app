package com.wrenway.feature.devices

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val RainbowColors = listOf(
    Color(0xFFFF5A5F),
    Color(0xFFFFB020),
    Color(0xFFFFD60A),
    Color(0xFF34C759),
    Color(0xFF32ADE6),
    Color(0xFF5E5CE6),
    Color(0xFFAF52DE),
)

// Two complete rainbow cycles (7 intervals each) plus the shared end stop.
// 15 stops over two widths make one cycle exactly one width wide, so a shift
// of one width loops without a visible jump.
private val RainbowBarColors = (RainbowColors + RainbowColors + RainbowColors.first())
    .map { it.copy(alpha = 0.75f) }

/**
 * Stand-in for the progress bar of an unlimited subscription.
 *
 * Unlimited plans have no quota, so a filled bar would read as "100% used".
 * Instead this draws a gently scrolling rainbow line: clearly decorative,
 * never a percentage.
 */
@Composable
fun UnlimitedTrafficBar(
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
) {
    val transition = rememberInfiniteTransition(label = "unlimited-traffic")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
        ),
        label = "unlimited-traffic-shift",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(percent = 50)),
    ) {
        // Move the gradient origin to the right so the stripes travel left to right.
        val offset = shift * size.width
        val startX = offset - size.width
        drawRect(
            brush = Brush.horizontalGradient(
                colors = RainbowBarColors,
                startX = startX,
                endX = startX + size.width * 2f,
            ),
        )
    }
}
