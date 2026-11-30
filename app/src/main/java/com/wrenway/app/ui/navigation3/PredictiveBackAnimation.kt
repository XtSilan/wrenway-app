package com.wrenway.app.ui.navigation3

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.animate
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Predictive-back animation from the official Android sample.
 *
 * The page scales down with gesture progress and moves away from the edge the gesture started
 * from: a right-edge swipe moves it left, a left-edge swipe moves it right. A cancelled gesture
 * springs back to its resting transform.
 */
@Composable
internal fun PredictiveBackAnimation(
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var xOffset by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collectLatest { backEvent ->
                scale = 1f - backEvent.progress
                xOffset = when (backEvent.swipeEdge) {
                    BackEventCompat.EDGE_RIGHT -> -backEvent.progress * 100f
                    else -> backEvent.progress * 100f
                }
            }
            // User completed the gesture.
            onBack()
        } catch (e: CancellationException) {
            // User cancelled the gesture: animate scale and offset back to rest.
            scope.launch {
                animate(scale, 1f) { value, _ -> scale = value }
            }
            scope.launch {
                animate(xOffset, 0f) { value, _ -> xOffset = value }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .scale(scale)
            .offset { IntOffset(x = xOffset.dp.roundToPx(), y = 0) }
    ) {
        content()
    }
}
