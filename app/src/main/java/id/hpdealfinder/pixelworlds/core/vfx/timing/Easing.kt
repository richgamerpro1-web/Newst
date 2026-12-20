package id.hpdealfinder.pixelworlds.core.vfx.timing

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/** Ported from the Pixel VFX Codex authoring guide (MIT). Never move at constant speed. */
object Easing {
    fun easeInCubic(t: Float) = t * t * t
    fun easeOutCubic(t: Float): Float {
        val u = 1f - t
        return 1f - u * u * u
    }
    fun easeInExpo(t: Float) = if (t <= 0f) 0f else 2f.pow(10f * (t - 1f))
    fun easeOutExpo(t: Float) = if (t >= 1f) 1f else 1f - 2f.pow(-10f * t)
    fun easeInBack(t: Float, s: Float = 1.70158f) = t * t * ((s + 1f) * t - s)
    fun easeOutBack(t: Float, s: Float = 1.70158f): Float {
        val u = t - 1f
        return 1f + u * u * ((s + 1f) * u + s)
    }
    fun spring(t: Float, freq: Float = 10f, damp: Float = 6f) =
        1f - exp(-damp * t) * sin(freq * t + (PI / 2).toFloat())
    fun drag(v0: Float, k: Float, t: Float) =
        if (k <= 0f) v0 * t else (v0 / k) * (1f - exp(-k * t))
    fun env(t: Float, a: Float, b: Float, c: Float, d: Float): Float = when {
        t < a || t > d -> 0f
        t < b -> (t - a) / (b - a)
        t <= c -> 1f
        else -> (d - t) / (d - c)
    }
}
