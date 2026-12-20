package id.hpdealfinder.pixelworlds.core.vfx

data class Particle(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var ax: Float = 0f,
    var ay: Float = 0f,
    var lifeMs: Int = 0,
    var ageMs: Int = 0,
    var color: Int = -1,
    var size: Int = 1,
    var tier: Int = 1, // 0 white core, 1 main colour, 2 dark edge
    var active: Boolean = false
)

/** Fixed pool, allocation free. acquire() returns null when full; effects spawn fewer. */
class ParticlePool(private val capacity: Int = 256) {
    private val pool = Array(capacity) { Particle() }

    fun acquire(): Particle? {
        for (p in pool) {
            if (!p.active) {
                p.active = true
                p.ageMs = 0
                return p
            }
        }
        return null
    }

    fun release(p: Particle) {
        p.active = false
    }

    inline fun forEachActive(block: (Particle) -> Unit) {
        for (p in all()) {
            if (p.active) block(p)
        }
    }

    fun all(): Array<Particle> = pool

    fun clear() {
        for (p in pool) p.active = false
    }

    val active: Int get() = pool.count { it.active }
}
