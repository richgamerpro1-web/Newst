package id.hpdealfinder.pixelworlds.core.interaction

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Behavioural ports from Animated-DesignsP1 (MIT). No HTML, CSS, JavaScript,
 * DOM structure, fonts or branding are copied.
 */
object InteractionPatterns {

    /** Scroll reveal with a per-item stagger, returned as a 0..1 value. */
    fun reveal(
        scrollProgress: Float,
        itemIndex: Int,
        itemCount: Int,
        staggerFraction: Float = 0.06f
    ): Float {
        if (itemCount <= 0) return 0f
        val start = itemIndex * staggerFraction
        val end = (start + 0.35f).coerceAtMost(1f)
        if (end <= start) return if (scrollProgress >= end) 1f else 0f
        return ((scrollProgress - start) / (end - start)).coerceIn(0f, 1f)
    }

    /** Press feedback replacing web hover. Always whole logical pixels. */
    fun pressOffset(isPressed: Boolean): Int = if (isPressed) 1 else 0

    /** A deterministic, whole-pixel UI glitch. Never applied to character art. */
    fun uiGlitchOffset(elapsedMs: Long, seed: Long): Pair<Int, Int> {
        val frame = elapsedMs / 50L
        val hash = mix(seed xor frame)
        return (((hash ushr 8) and 3L).toInt() - 1) to
            (((hash ushr 12) and 3L).toInt() - 1)
    }

    /** Loading strip inspired by staged loading animations. */
    fun loadingCell(cell: Int, cellCount: Int, elapsedMs: Long): Boolean {
        val active = ((elapsedMs / 90L) % cellCount.coerceAtLeast(1)).toInt()
        return cell == active || cell == (active - 1).coerceAtLeast(0)
    }

    /** Snapped slider output used by the VFX Lab. */
    fun snappedSlider(value: Float, min: Float, max: Float, steps: Int): Float {
        if (steps <= 0 || max <= min) return value.coerceIn(min, max)
        val step = (max - min) / steps
        return (min + ((value - min) / step).roundToInt() * step).coerceIn(min, max)
    }

    /** Physics-free toggle position matching a short, readable touch response. */
    fun togglePosition(checked: Boolean, progress: Float): Float {
        val target = if (checked) 1f else 0f
        return target + (progress.coerceIn(0f, 1f) - 1f) *
            abs(target - if (checked) 0f else 1f) * 0.08f
    }

    private fun mix(input: Long): Long {
        var x = input
        x = (x xor (x ushr 30)) * -4658895280553007687L
        x = (x xor (x ushr 27)) * -7723592293110705685L
        return x xor (x ushr 31)
    }
}
