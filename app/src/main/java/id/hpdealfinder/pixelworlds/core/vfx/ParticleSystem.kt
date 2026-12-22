package id.hpdealfinder.pixelworlds.core.vfx

import id.hpdealfinder.pixelworlds.core.model.EffectDefinition
import id.hpdealfinder.pixelworlds.core.model.VfxLayer
import kotlin.math.cos
import kotlin.math.sin

/**
 * One central particle integrator per scene. No particle owns a coroutine and
 * no particle is Compose state.
 */
class ParticleSystem(val pool: ParticlePool = ParticlePool(256)) {

    /** [mirror] = efek mengarah ke kiri (untuk figur yang menghadap kiri). */
    fun spawn(
        definition: EffectDefinition,
        originX: Float,
        originY: Float,
        quality: String,
        mirror: Boolean = false
    ) {
        val cap = definition.qualityDensityCap[quality] ?: definition.densityBase
        val requested = (definition.densityBase * definition.knobs.particleDensity)
            .toInt()
            .coerceIn(1, cap)
        val random = SeededRandom(definition.seed)
        val layers = definition.layers.ifEmpty { listOf(VfxLayer.SPARK) }
        repeat(requested) { index ->
            val particle = pool.acquire() ?: return
            seedParticle(
                particle = particle,
                layer = layers[index % layers.size],
                definition = definition,
                originX = originX,
                originY = originY,
                random = random
            )
            if (mirror) {
                particle.x = 2f * originX - particle.x
                particle.vx = -particle.vx
                particle.ax = -particle.ax
            }
        }
    }

    fun tick(deltaMs: Int) {
        val tickScale = deltaMs.coerceIn(1, 50) / 16f
        pool.forEachActive { p ->
            p.vx = (p.vx + p.ax * tickScale) * 0.98f
            p.vy = (p.vy + p.ay * tickScale) * 0.98f
            p.x += p.vx * tickScale
            p.y += p.vy * tickScale
            p.ageMs += deltaMs
            if (p.ageMs >= p.lifeMs) pool.release(p)
        }
    }

    fun clear() = pool.clear()

    private fun seedParticle(
        particle: Particle,
        layer: VfxLayer,
        definition: EffectDefinition,
        originX: Float,
        originY: Float,
        random: SeededRandom
    ) {
        particle.x = originX
        particle.y = originY
        particle.ax = 0f
        particle.ay = 0f
        particle.color = definition.palette[random.rangeInt(0, definition.palette.lastIndex)]
        particle.size = random.rangeInt(1, 2)
        particle.tier = random.rangeInt(0, 2)
        when (layer) {
            VfxLayer.CHARGE -> {
                val angle = random.range(0f, 6.28318f)
                particle.x += cos(angle) * random.range(8f, 18f)
                particle.y += sin(angle) * random.range(8f, 18f)
                particle.vx = -cos(angle) * random.range(0.4f, 1.1f)
                particle.vy = -sin(angle) * random.range(0.4f, 1.1f)
                particle.lifeMs = random.rangeInt(180, 440)
            }
            VfxLayer.PROJECTILE -> {
                particle.vx = random.range(1.4f, 3.2f)
                particle.vy = random.range(-0.35f, 0.35f)
                particle.ax = 0.07f
                particle.lifeMs = random.rangeInt(250, 650)
            }
            VfxLayer.DEBRIS -> {
                particle.vx = random.range(-1.8f, 1.8f)
                particle.vy = random.range(-3f, -0.8f)
                particle.ay = 0.12f
                particle.size = random.rangeInt(1, 3)
                particle.lifeMs = random.rangeInt(420, 920)
            }
            VfxLayer.DUST -> {
                particle.vx = random.range(-0.7f, 0.7f)
                particle.vy = random.range(-1.1f, -0.2f)
                particle.ay = 0.025f
                particle.lifeMs = random.rangeInt(350, 780)
            }
            VfxLayer.SHOCKWAVE -> {
                val angle = random.range(0f, 6.28318f)
                particle.vx = cos(angle) * random.range(1.5f, 2.7f)
                particle.vy = sin(angle) * random.range(1.5f, 2.7f)
                particle.lifeMs = random.rangeInt(120, 280)
            }
            VfxLayer.LIGHTNING, VfxLayer.SPARK, VfxLayer.IMPACT -> {
                particle.vx = random.range(-2.3f, 2.3f)
                particle.vy = random.range(-2.3f, 2.3f)
                particle.lifeMs = random.rangeInt(70, 260)
            }
            VfxLayer.TRAIL -> {
                particle.vx = random.range(-0.4f, 0.1f)
                particle.vy = random.range(-0.25f, 0.25f)
                particle.lifeMs = random.rangeInt(100, 260)
            }
            else -> {
                particle.vx = random.range(-0.45f, 0.45f)
                particle.vy = random.range(-0.45f, 0.45f)
                particle.lifeMs = random.rangeInt(140, 380)
            }
        }
    }
}
