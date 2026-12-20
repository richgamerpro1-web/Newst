package id.hpdealfinder.pixelworlds.core.vfx.kit

import kotlin.math.roundToInt

/**
 * Structural port of the Codex Armory rules (MIT): design the path first,
 * then draw the energy shape. Jagged strokes change every second frame,
 * colours use hard tiers, and trails break apart rather than softly fading.
 */
object ArmoryPaths {
    data class Point(val x: Float, val y: Float)
    data class TieredPoint(val x: Int, val y: Int, val tier: Int, val visible: Boolean)

    sealed interface Path {
        fun sample(t: Float): Point
    }

    data class Line(val from: Point, val to: Point) : Path {
        override fun sample(t: Float) = Point(
            from.x + (to.x - from.x) * t.coerceIn(0f, 1f),
            from.y + (to.y - from.y) * t.coerceIn(0f, 1f)
        )
    }

    data class Quadratic(val from: Point, val control: Point, val to: Point) : Path {
        override fun sample(t: Float): Point {
            val u = 1f - t.coerceIn(0f, 1f)
            return Point(
                u * u * from.x + 2f * u * t * control.x + t * t * to.x,
                u * u * from.y + 2f * u * t * control.y + t * t * to.y
            )
        }
    }

    fun stroke(
        path: Path,
        samples: Int,
        frameIndex: Int,
        seed: Long,
        breakup: Float = 0f
    ): List<TieredPoint> {
        require(samples >= 2)
        val stableFrame = frameIndex / 2
        return List(samples) { index ->
            val t = index.toFloat() / (samples - 1)
            val p = path.sample(t)
            val hash = mix((seed xor stableFrame.toLong()) shl 32 xor index.toLong())
            val jagX = (((hash ushr 8) and 3L).toInt() - 1)
            val jagY = (((hash ushr 12) and 3L).toInt() - 1)
            val tier = when {
                index % 5 == 0 -> 0 // white core
                index % 2 == 0 -> 1 // main colour
                else -> 2 // dark edge
            }
            val visible = ((hash ushr 20) and 0xFFFFL) / 65535f >= breakup * t
            TieredPoint(
                x = p.x.roundToInt() + jagX,
                y = p.y.roundToInt() + jagY,
                tier = tier,
                visible = visible
            )
        }
    }

    private fun mix(input: Long): Long {
        var x = input
        x = (x xor (x ushr 30)) * -4658895280553007687L
        x = (x xor (x ushr 27)) * -7723592293110705685L
        return x xor (x ushr 31)
    }
}
