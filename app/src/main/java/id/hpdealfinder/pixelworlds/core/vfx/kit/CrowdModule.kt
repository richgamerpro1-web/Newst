package id.hpdealfinder.pixelworlds.core.vfx.kit

import id.hpdealfinder.pixelworlds.core.vfx.SeededRandom
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Structural port of Pixel VFX Codex p.crowd (MIT).
 * Used by the VFX Lab and challenge authoring tools.
 * Hit time is start + distance to wave front / wave speed.
 */
object CrowdModule {
    enum class Formation { BLOCK, LINE, COLUMN, WEDGE, RING, CRESCENT, SQUADS, SCATTER }
    enum class Reaction {
        THROWN, LAUNCHED, TOPPLED, FLATTENED, FROZEN_SHATTERED,
        BURNT_TO_ASH, ELECTROCUTED, PULLED_IN, VAPORISED
    }
    enum class Lod { MODEL, PIXEL_SOLDIER, HELMET_PIXEL }

    data class Unit(
        val id: Int,
        val x: Float,
        val y: Float,
        val hitAtMs: Long,
        val reaction: Reaction,
        val lod: Lod
    )

    data class Wave(
        val originX: Float,
        val originY: Float,
        val startMs: Long,
        val speedPxPerSecond: Float
    ) {
        init {
            require(speedPxPerSecond > 0f)
        }
    }

    fun build(
        count: Int,
        formation: Formation,
        wave: Wave,
        reaction: Reaction,
        seed: Long
    ): List<Unit> {
        require(count in 1..10_000)
        val rng = SeededRandom(seed)
        val positions = formationPositions(count, formation, rng)
        val lod = when {
            count <= 60 -> Lod.MODEL
            count <= 1_000 -> Lod.PIXEL_SOLDIER
            else -> Lod.HELMET_PIXEL
        }
        return positions.mapIndexed { index, p ->
            val distance = hypot(p.first - wave.originX, p.second - wave.originY)
            Unit(
                id = index,
                x = p.first,
                y = p.second,
                hitAtMs = wave.startMs + (distance / wave.speedPxPerSecond * 1_000f).toLong(),
                reaction = reaction,
                lod = lod
            )
        }
    }

    fun killedAt(units: List<Unit>, nowMs: Long): Int =
        units.count { nowMs >= it.hitAtMs }

    private fun formationPositions(
        count: Int,
        formation: Formation,
        rng: SeededRandom
    ): List<Pair<Float, Float>> {
        val columns = sqrt(count.toFloat()).toInt().coerceAtLeast(1)
        return List(count) { index ->
            val row = index / columns
            val col = index % columns
            when (formation) {
                Formation.BLOCK -> col * 5f to row * 5f
                Formation.LINE -> index * 3f to 0f
                Formation.COLUMN -> 0f to index * 3f
                Formation.WEDGE -> {
                    val depth = sqrt(index.toFloat()).toInt()
                    val slot = index - depth * depth
                    (slot - depth) * 4f to depth * 5f
                }
                Formation.RING -> {
                    val a = index.toFloat() / count * (PI * 2).toFloat()
                    55f * cos(a) to 55f * sin(a)
                }
                Formation.CRESCENT -> {
                    val a = -1.9f + index.toFloat() / count * 3.8f
                    58f * cos(a) to 34f * sin(a)
                }
                Formation.SQUADS -> {
                    val squad = index / 12
                    val local = index % 12
                    (squad % 4) * 34f + (local % 4) * 5f to
                        (squad / 4) * 28f + (local / 4) * 5f
                }
                Formation.SCATTER ->
                    rng.range(-90f, 90f) to rng.range(-55f, 55f)
            }
        }
    }
}
