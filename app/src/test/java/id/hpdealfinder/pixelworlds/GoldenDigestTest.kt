package id.hpdealfinder.pixelworlds

import id.hpdealfinder.pixelworlds.content.vfx.Effects
import id.hpdealfinder.pixelworlds.core.renderer.dither.BayerDither
import id.hpdealfinder.pixelworlds.core.vfx.ParticlePool
import id.hpdealfinder.pixelworlds.core.vfx.ParticleSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies deterministic simulation repeatability across identical seeds & inputs.
 */
class GoldenDigestTest {

    @Test
    fun particleSimulationProducesIdenticalDigestOnRepeatRuns() {
        fun simulate(): Long {
            val fx = Effects.byId("vfx_repulsor_light")!!
            val ps = ParticleSystem(ParticlePool(64))
            ps.spawn(fx, 160f, 90f, "HIGH")
            var digest = 17L
            repeat(12) {
                ps.tick(40)
                ps.pool.forEachActive { p ->
                    digest = digest * 31L + (p.x * 100).toLong() + (p.y * 100).toLong() + p.ageMs
                }
            }
            return digest
        }
        val first = simulate()
        val second = simulate()
        assertEquals(first, second)
        assertTrue(first != 17L)
    }

    @Test
    fun bayerDitherQuantisesHardAlphaSteps() {
        val quarterSteps = setOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val binary = BayerDither.hardAlpha(0.5f, 1, x, y)
                assertTrue(binary == 0f || binary == 1f)
                val stepped = BayerDither.hardAlpha(0.6f, 4, x, y)
                assertTrue(stepped in quarterSteps)
            }
        }
    }
}
