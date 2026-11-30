package com.wrenway.app.ui.navigation3

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.fastRoundToInt
import top.yukonga.miuix.kmp.nav.transition.NavSettlePhase
import top.yukonga.miuix.kmp.nav.transition.NavSwipeEdge
import top.yukonga.miuix.kmp.nav.transition.NavTransition
import top.yukonga.miuix.kmp.nav.transition.navGraphicsTransition

/**
 * Predictive-back transition matching the official Android demo: the leaving page scales down
 * and shifts toward the side the gesture started from.
 *
 * Miuix drives predictive back through [top.yukonga.miuix.kmp.nav.transition.NavTransitionScope.gesture].
 * A gesture from the right edge moves the page left; a gesture from the left edge moves it right.
 * Push/pop without a gesture keeps the default Miuix slide.
 */
internal val PredictiveBackScaleTransition: NavTransition = run {
    // The settle after a released gesture no longer carries the edge; remember the last one so
    // the page keeps moving in the same direction while it finishes animating. Only one top page
    // is leaving at a time, so a single slot is enough.
    var lastEdge = NavSwipeEdge.None

    navGraphicsTransition(opaqueDepth = 1f) { scope ->
        val gesture = scope.gesture
        if (gesture != null) {
            lastEdge = gesture.swipeEdge
        }

        val settle = scope.settle
        val predictive = gesture != null ||
            settle?.phase == NavSettlePhase.Commit ||
            settle?.phase == NavSettlePhase.Cancel
        val depth = scope.relativeDepth
        val rtl = scope.layoutDirection == LayoutDirection.Rtl

        if (predictive && depth <= 0f) {
            val progress = (gesture?.progress ?: -depth).coerceIn(0f, 1f)
            val edge = gesture?.swipeEdge ?: lastEdge
            val direction = when (edge) {
                NavSwipeEdge.Right -> -1f
                NavSwipeEdge.Left -> 1f
                // In-content swipe has no edge; follow the layout direction.
                NavSwipeEdge.None -> if (rtl) -1f else 1f
            }
            val offset = direction * progress * 100f * scope.density.density
            scaleX = 1f - progress
            scaleY = 1f - progress
            translationX = offset
        } else {
            val width = scope.layoutSize.width.toFloat()
            if (depth <= 0f) {
                translationX = ((if (rtl) -1f else 1f) * (-depth).coerceIn(0f, 1f) * width)
                    .fastRoundToInt()
                    .toFloat()
            } else {
                val covered = depth.coerceIn(0f, 1f)
                translationX = (if (rtl) 1f else -1f) * covered * width * 0.25f
                alpha = 1f - 0.1f * covered
            }
        }
    }
}
