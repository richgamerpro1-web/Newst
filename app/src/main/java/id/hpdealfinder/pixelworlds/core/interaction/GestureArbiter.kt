package id.hpdealfinder.pixelworlds.core.interaction

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import kotlin.math.abs
import kotlin.math.hypot

/**
 * One gesture arbiter replaces competing pointerInput blocks.
 * It classifies a complete pointer sequence exactly once.
 */
class GestureArbiter(
    private val dragThresholdPx: Float = 12f,
    private val swipeVelocityThreshold: Float = 650f,
    private val longPressMs: Long = 450L,
    private val doubleTapWindowMs: Long = 280L
) {
    private var lastTapAt = Offset.Unspecified
    private var lastTapMs = Long.MIN_VALUE

    fun classify(
        start: Offset,
        end: Offset,
        startedMs: Long,
        endedMs: Long
    ): Gesture {
        val duration = (endedMs - startedMs).coerceAtLeast(1L)
        val dx = end.x - start.x
        val dy = end.y - start.y
        val distance = hypot(dx, dy)
        val velocity = distance / duration * 1_000f

        if (distance < dragThresholdPx && duration >= longPressMs) {
            return Gesture.LongPress(end, duration)
        }
        if (distance < dragThresholdPx) {
            val isDouble = lastTapMs != Long.MIN_VALUE &&
                endedMs - lastTapMs <= doubleTapWindowMs &&
                lastTapAt.isSpecified &&
                hypot(end.x - lastTapAt.x, end.y - lastTapAt.y) <= dragThresholdPx * 2f
            lastTapAt = end
            lastTapMs = endedMs
            return if (isDouble) Gesture.DoubleTap(end) else Gesture.Tap(end)
        }
        return when {
            velocity >= swipeVelocityThreshold && abs(dx) >= abs(dy) ->
                Gesture.SwipeHorizontal(start, end, velocity)
            velocity >= swipeVelocityThreshold ->
                Gesture.SwipeVertical(start, end, velocity)
            else -> Gesture.Drag(start, end, duration)
        }
    }
}
