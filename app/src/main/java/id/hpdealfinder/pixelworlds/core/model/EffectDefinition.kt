package id.hpdealfinder.pixelworlds.core.model

enum class VfxLayer {
    CHARGE, CORE, GLOW, TRAIL, PROJECTILE, IMPACT, SHOCKWAVE,
    DEBRIS, DUST, SPARK, LIGHTNING, PORTAL, SHIELD, GROUND_DECAL, AFTERMATH
}

data class TimingBeats(
    val poseMs: Int,
    val chargeMs: Int,
    val shapeMs: Int,
    val motionMs: Int,
    val impactMs: Int,
    val aftermathMs: Int,
    val recoveryMs: Int
) {
    val totalMs: Int
        get() = poseMs + chargeMs + shapeMs + motionMs + impactMs + aftermathMs + recoveryMs
}

/**
 * Shared knobs ported from the Pixel VFX Codex tuning panel (MIT).
 * These are the eleven controls every effect exposes; per-effect knobs stay
 * in EffectDefinition.params.
 */
data class EffectKnobs(
    val mainColor: Int? = null,
    val size: Float = 1f,
    val brightness: Float = 1f,
    val particleDensity: Float = 1f,
    val hitStop: Float = 1f,
    val screenShake: Float = 1f,
    val flash: Float = 1f,
    val pacingContrast: Float = 1f,
    val dither: Boolean = true,
    val outline: Boolean = true,
    val pixelDensity: Int = 1
)

data class EffectDefinition(
    val id: String,
    val frameCount: Int,
    val frameDurationsMs: IntArray,
    val loop: Boolean,
    val pivot: Pivot,
    val layers: List<VfxLayer>,
    val seed: Long,
    val palette: IntArray,
    val densityBase: Int,
    val beats: TimingBeats? = null,
    val impactFrame: Int,
    val environmentEventId: String? = null,
    val params: Map<String, Float> = emptyMap(),
    val knobs: EffectKnobs = EffectKnobs(),
    val qualityDensityCap: Map<String, Int> = mapOf("LOW" to 24, "MEDIUM" to 64, "HIGH" to 128)
) {
    init {
        require(frameDurationsMs.size == frameCount) { "duration mismatch for $id" }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EffectDefinition) return false
        return id == other.id && seed == other.seed && frameCount == other.frameCount
    }

    override fun hashCode(): Int = 31 * id.hashCode() + seed.hashCode()
}
