package com.wrenway.app.ui.navigation3

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

private val PredictiveBackDecelerate = CubicBezierEasing(0f, 0f, 0f, 1f)

/**
 * Slides the top page while leaving the covered page exactly as it is. Miuix's default
 * transition parallaxes the covered page by 25% of the width, which makes the home page look
 * offset/half-sized while a detail page is being dismissed. Returning to the home page must
 * show it full-size immediately.
 */
internal val NoParallaxSlideTransition: NavTransition = navGraphicsTransition(opaqueDepth = 1f) { scope ->
    val depth = scope.relativeDepth
    if (depth <= 0f) {
        val width = scope.layoutSize.width.toFloat()
        val rtl = scope.layoutDirection == LayoutDirection.Rtl
        translationX = ((if (rtl) -1f else 1f) * (-depth).coerceIn(0f, 1f) * width)
            .fastRoundToInt()
            .toFloat()
    }
    // depth > 0: covered pages stay full-size and fully opaque.
}

/**
 * Predictive-back preview following the Android shared-element motion spec:
 *
 * - the surface scales to 90%;
 * - X shift is (screen width / 20) - 8dp, away from the gesture edge;
 * - Y shift follows the gesture start position, capped at (height / 20) - 8dp;
 * - gesture progress is fed through a decelerate curve;
 * - a fast commit first settles at the maximum preview, then pops;
 * - a cancel animates back to the edge-to-edge state.
 */
@Composable
internal fun SharedElementPredictiveBack(
    active: Boolean,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val entryLifecycleOwner = LocalLifecycleOwner.current
    // A fresh entry lifecycle means a newly pushed destination: start from the full-screen state
    // immediately, without waiting for a LaunchedEffect frame.
    val progress = remember(entryLifecycleOwner) { Animatable(0f) }
    var direction by remember { mutableIntStateOf(1) }
    var touchYFraction by remember { mutableFloatStateOf(0.5f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val scope = rememberCoroutineScope()

    // NavDisplay keeps composition identity by contentKey. When the same destination is pushed
    // again, the previous preview state (progress == 1) would otherwise be reused. Reset it when
    // this page becomes the top entry again, or when a fresh entry lifecycle is created.
    LaunchedEffect(active, entryLifecycleOwner) {
        if (active) progress.snapTo(0f)
    }

    PredictiveBackHandler { progressFlow ->
        try {
            progressFlow.collectLatest { backEvent ->
                direction = if (backEvent.swipeEdge == BackEventCompat.EDGE_RIGHT) -1 else 1
                if (containerSize.height > 0) {
                    touchYFraction = (backEvent.touchY / containerSize.height.toFloat())
                        .coerceIn(0f, 1f)
                }
                progress.snapTo(
                    PredictiveBackDecelerate.transform(backEvent.progress).coerceIn(0f, 1f),
                )
            }
            // Let the navigation slide take over immediately; no pre-commit settle or pause.
            onBack()
        } catch (e: CancellationException) {
            scope.launch {
                progress.animateTo(0f, tween(durationMillis = 200, easing = PredictiveBackDecelerate))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .graphicsLayer {
                val preview = progress.value.coerceIn(0f, 1f)
                val scaleValue = 1f - 0.1f * preview
                val widthDp = size.width / density
                val heightDp = size.height / density
                val xShiftDp = (widthDp / 20f - 8f).coerceAtLeast(0f)
                val yShiftDp = (heightDp / 20f - 8f).coerceAtLeast(0f)
                scaleX = scaleValue
                scaleY = scaleValue
                translationX = direction * xShiftDp * density * preview
                translationY = (touchYFraction - 0.5f) * 2f * yShiftDp * density * preview
                shape = RoundedCornerShape((28f * preview).dp)
                clip = true
            }
    ) {
        content()
    }
}
