package com.wrenway.feature.devices

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Tap opens the device, long press + release opens the action menu, and long press + drag
 * reorders the grid. The column count is supplied by the caller so the same gesture works for
 * both the phone two-column grid and the adaptive tablet grid.
 *
 * The accumulated offset stays continuous across swaps: when the card moves to a new slot,
 * the offset is corrected by that slot's pixel delta so the card never visually jumps. A
 * short jitter below [menuThreshold] still reads as a long-press menu instead of a reorder.
 */
@Composable
fun Modifier.reorderableDeviceCard(
    deviceId: String,
    index: Int,
    itemCount: Int,
    columnCount: Int,
    itemSpacingPx: Float,
    hapticFeedback: HapticFeedback,
    onOpen: () -> Unit,
    onLongPressMenu: () -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    onDragOffsetChange: (Offset) -> Unit,
): Modifier {
    val density = LocalDensity.current
    val currentIndex by rememberUpdatedState(index)
    val currentCount by rememberUpdatedState(itemCount)
    val menuThreshold = remember(density) { with(density) { 10.dp.toPx() } }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }
    var totalDrag by remember { mutableFloatStateOf(0f) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    return this
        .onSizeChanged { cardSize = it }
        .combinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onOpen,
        )
        .pointerInput(deviceId, cardSize) {
            detectDragGesturesAfterLongPress(
                onDragStart = {
                    totalDrag = 0f
                    dragOffset = Offset.Zero
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDraggingChange(true)
                    onDragOffsetChange(Offset.Zero)
                },
                onDrag = { change, amount ->
                    change.consume()
                    totalDrag += amount.getDistance()
                    if (cardSize.width <= 0 || cardSize.height <= 0) return@detectDragGesturesAfterLongPress
                    dragOffset += amount
                    val cellWidth = cardSize.width + itemSpacingPx
                    val cellHeight = cardSize.height + itemSpacingPx
                    val colShift = (dragOffset.x / cellWidth).roundToInt()
                    val rowShift = (dragOffset.y / cellHeight).roundToInt()
                    val target = (currentIndex + colShift + rowShift * columnCount)
                        .coerceIn(0, (currentCount - 1).coerceAtLeast(0))
                    if (target != currentIndex) {
                        val fromCol = currentIndex % columnCount
                        val fromRow = currentIndex / columnCount
                        val toCol = target % columnCount
                        val toRow = target / columnCount
                        onMove(currentIndex, target)
                        // Keep the visual position continuous: the slot changed, so the
                        // accumulated offset must shrink by the slot's pixel delta.
                        dragOffset -= Offset(
                            x = (toCol - fromCol) * cellWidth,
                            y = (toRow - fromRow) * cellHeight,
                        )
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                    }
                    onDragOffsetChange(dragOffset)
                },
                onDragEnd = {
                    onDraggingChange(false)
                    if (totalDrag < menuThreshold) {
                        onLongPressMenu()
                    }
                },
                onDragCancel = {
                    onDraggingChange(false)
                },
            )
        }
}
