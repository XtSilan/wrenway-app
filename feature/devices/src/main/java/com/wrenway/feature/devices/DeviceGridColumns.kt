package com.wrenway.feature.devices

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp

private const val TabletMinCardWidthDp = 160f
private const val GridGapDp = 12f

/**
 * Phones keep the existing two-column layout. Tablets (sw600dp) use as many columns as fit with
 * a ~160dp minimum card width, so cards stay close to phone-sized instead of stretching across
 * the screen. The same count is passed to the drag-reorder logic, which must not assume 2 columns.
 */
@Composable
internal fun rememberDeviceGridColumnCount(availableWidth: Dp): Int {
    val smallestWidthDp = LocalConfiguration.current.smallestScreenWidthDp
    return remember(smallestWidthDp, availableWidth) {
        if (smallestWidthDp < 600) {
            2
        } else {
            ((availableWidth.value + GridGapDp) / (TabletMinCardWidthDp + GridGapDp))
                .toInt()
                .coerceIn(2, 6)
        }
    }
}
