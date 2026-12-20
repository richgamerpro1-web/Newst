package id.hpdealfinder.pixelworlds.core.interaction

import androidx.compose.ui.geometry.Offset
import id.hpdealfinder.pixelworlds.core.model.InteractiveObject

sealed interface Gesture {
    val at: Offset

    data class Tap(override val at: Offset) : Gesture
    data class DoubleTap(override val at: Offset) : Gesture
    data class LongPress(override val at: Offset, val durationMs: Long) : Gesture
    data class Drag(
        val from: Offset,
        override val at: Offset,
        val durationMs: Long
    ) : Gesture

    data class SwipeHorizontal(
        val from: Offset,
        override val at: Offset,
        val velocity: Float
    ) : Gesture

    data class SwipeVertical(
        val from: Offset,
        override val at: Offset,
        val velocity: Float
    ) : Gesture
}

data class RoutedEvent(val gesture: Gesture, val hitObject: InteractiveObject?)

class InteractionRouter(private val objects: List<InteractiveObject>) {
    fun route(
        gesture: Gesture,
        toLogical: (Offset) -> Offset
    ): RoutedEvent {
        val point = toLogical(gesture.at)
        val hit = objects.asReversed().firstOrNull { obj ->
            point.x >= obj.x &&
                point.x <= obj.x + obj.w &&
                point.y >= obj.y &&
                point.y <= obj.y + obj.h
        }
        return RoutedEvent(gesture, hit)
    }
}
