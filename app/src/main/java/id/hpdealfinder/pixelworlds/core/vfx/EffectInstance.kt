package id.hpdealfinder.pixelworlds.core.vfx

import id.hpdealfinder.pixelworlds.core.model.EffectDefinition
import id.hpdealfinder.pixelworlds.core.vfx.timing.Beat
import id.hpdealfinder.pixelworlds.core.vfx.timing.BeatKind
import id.hpdealfinder.pixelworlds.core.vfx.timing.PxfxTiming
import id.hpdealfinder.pixelworlds.core.vfx.timing.TimingSample
import kotlin.math.abs

/**
 * Runtime metadata for one live effect. Particle integration is centralised in
 * ParticleSystem, so several instances never update the same pool twice.
 */
class EffectInstance(
    val definition: EffectDefinition,
    val startMs: Long,
    private val reducedMotion: Boolean,
    private val flashReduction: Boolean,
    private val screenShakeEnabled: Boolean
) {
    val endMs: Long = startMs + definition.frameDurationsMs.sum()

    private val beatList: List<Beat> = definition.beats?.let { beats ->
        val pose = beats.poseMs / 1_000f
        val charge = pose + beats.chargeMs / 1_000f
        val shape = charge + beats.shapeMs / 1_000f
        val motion = shape + beats.motionMs / 1_000f
        val impact = motion + beats.impactMs / 2_000f
        listOf(
            Beat(charge, BeatKind.CAST, 0.65f),
            Beat(impact, BeatKind.HIT, 1.25f)
        )
    } ?: emptyList()

    private val timing = PxfxTiming(
        beats = beatList,
        tune = PxfxTiming.Tune(
            hitStop = if (reducedMotion) 0.35f else definition.knobs.hitStop,
            shake = 0f,
            flash = if (flashReduction) 0.2f else definition.knobs.flash,
            pacing = if (reducedMotion) 0.35f else definition.knobs.pacingContrast
        ),
        seed = definition.seed
    )

    fun sample(nowMs: Long): TimingSample? {
        if (beatList.isEmpty() || nowMs !in startMs..endMs) return null
        val elapsedMs = nowMs - startMs
        val base = timing.sample(elapsedMs / 1_000f)
        val shake = if (!screenShakeEnabled || reducedMotion) 0 else stableShake(elapsedMs)
        return base.copy(shakePx = shake)
    }

    fun isFinished(nowMs: Long): Boolean = nowMs >= endMs

    private fun stableShake(elapsedMs: Long): Int {
        val impactMs = definition.beats?.let {
            it.poseMs + it.chargeMs + it.shapeMs + it.motionMs
        } ?: return 0
        val distance = abs(elapsedMs - impactMs)
        if (distance > 220L) return 0
        val amplitude = ((1f - distance / 220f) * 3f * definition.knobs.screenShake)
            .toInt()
            .coerceAtLeast(0)
        if (amplitude == 0) return 0
        val bucket = elapsedMs / 16L
        val mixed = mix(definition.seed xor (bucket * -7046029254386353131L))
        return ((mixed and 0x7FFFFFFFL) % (amplitude * 2L + 1L)).toInt() - amplitude
    }

    private fun mix(input: Long): Long {
        var x = input
        x = (x xor (x ushr 30)) * -4658895280553007687L
        x = (x xor (x ushr 27)) * -7723592293110705685L
        return x xor (x ushr 31)
    }
}
