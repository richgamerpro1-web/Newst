package id.hpdealfinder.pixelworlds.core.renderer.dither

/**
 * Technique ported from pixel-plays (MIT, (c) Amir Mushich) as used by
 * Pixel VFX Codex: 4x4 ordered dither plus hard ramp quantisation.
 * Written from scratch in Kotlin; no file copied.
 */
object BayerDither {
    private val MATRIX = floatArrayOf(
        0f, 8f, 2f, 10f,
        12f, 4f, 14f, 6f,
        3f, 11f, 1f, 9f,
        15f, 7f, 13f, 5f
    ).map { (it + 0.5f) / 16f }.toFloatArray()

    fun threshold(x: Int, y: Int): Float = MATRIX[(y and 3) * 4 + (x and 3)]

    /** Resolve an emissive intensity to a hard ramp index. -1 means draw nothing. */
    fun rampIndex(intensity: Float, rampSize: Int, x: Int, y: Int): Int {
        if (rampSize <= 1) return if (intensity > 0f) 0 else -1
        val scaled = intensity * rampSize
        val base = scaled.toInt()
        val lit = (scaled - base) > threshold(x, y)
        return ((if (lit) base + 1 else base) - 1).coerceIn(-1, rampSize - 1)
    }

    /** Alpha snapped to whole dither steps so pixels stay hard, never a soft fade. */
    fun hardAlpha(alpha: Float, steps: Int, x: Int, y: Int): Float {
        if (alpha <= 0f || steps <= 0) return 0f
        val s = (alpha * steps).toInt()
        val on = (alpha * steps - s) > threshold(x, y)
        return ((if (on) s + 1 else s).toFloat() / steps).coerceIn(0f, 1f)
    }
}
