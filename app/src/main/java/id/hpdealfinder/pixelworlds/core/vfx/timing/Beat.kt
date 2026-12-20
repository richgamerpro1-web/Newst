package id.hpdealfinder.pixelworlds.core.vfx.timing

/** Ported concept from Pixel VFX Codex PXFX.timing (MIT). */
enum class BeatKind { HIT, BURST, CAST, PULSE }

data class Beat(val tSeconds: Float, val kind: BeatKind, val power: Float = 1f) {
    init {
        require(power in 0.2f..1.6f) { "beat power out of range: $power" }
    }
}

data class TimingSample(
    val mappedSeconds: Float,
    val timeScale: Float,
    val shakePx: Int,
    val flash: Float
)
