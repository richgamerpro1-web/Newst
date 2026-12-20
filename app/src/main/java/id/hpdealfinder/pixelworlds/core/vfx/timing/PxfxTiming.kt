package id.hpdealfinder.pixelworlds.core.vfx.timing

import id.hpdealfinder.pixelworlds.core.vfx.SeededRandom
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

/**
 * Ported from Pixel VFX Codex (MIT, (c) 2026 Pixel VFX Codex contributors).
 * Beats (hit / burst / cast / pulse) become a display-time map: it speeds up
 * into an impact, freezes on it, shakes the camera on whole pixels, flashes,
 * then bursts out fast and slows down. Independently written in Kotlin.
 */
class PxfxTiming(
    private val beats: List<Beat>,
    private val tune: Tune = Tune(),
    seed: Long = 0x5DEECE66DL
) {
    data class Tune(
        val hitStop: Float = 1f,
        val shake: Float = 1f,
        val flash: Float = 1f,
        val pacing: Float = 1f
    )

    private val rng = SeededRandom(seed)
    private val approachS = 0.14f
    private val freezeBaseS = 0.05f
    private val shakeS = 0.22f
    private val flashS = 0.16f

    fun sample(effectSeconds: Float): TimingSample {
        var timeScale = 1f
        var shake = 0f
        var flash = 0f
        var frozen = false
        for (b in beats) {
            val dt = effectSeconds - b.tSeconds
            val p = b.power
            if (b.kind != BeatKind.PULSE && dt < 0f && dt > -approachS) {
                val u = 1f - (-dt / approachS)
                timeScale = max(timeScale, 1f + 0.9f * p * (u * u * u) * tune.pacing)
            }
            val freezeLen = freezeBaseS * p * tune.hitStop
            if (dt in 0f..freezeLen) {
                timeScale = 0.02f
                frozen = true
            }
            if (b.kind != BeatKind.CAST && dt > freezeLen && dt < freezeLen + 0.25f) {
                val u = (dt - freezeLen) / 0.25f
                timeScale = max(timeScale, 1.6f - 0.6f * u)
            }
            if (abs(dt) < shakeS) {
                shake = max(shake, 3f * p * exp(-3f * abs(dt) / shakeS) * tune.shake)
            }
            if (dt in 0f..flashS) {
                val decay = 1f - (dt / flashS)
                flash = max(flash, 0.6f * p * decay * decay * tune.flash)
            }
        }
        val shakePx = if (shake <= 0f) 0 else {
            val amp = shake.toInt().coerceAtLeast(1)
            rng.rangeInt(-amp, amp)
        }
        return TimingSample(
            mappedSeconds = effectSeconds,
            timeScale = if (frozen) 0.02f else timeScale,
            shakePx = shakePx,
            flash = flash.coerceIn(0f, 0.6f)
        )
    }
}
