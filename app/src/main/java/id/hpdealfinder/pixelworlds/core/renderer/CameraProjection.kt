package id.hpdealfinder.pixelworlds.core.renderer

import id.hpdealfinder.pixelworlds.core.model.CameraMode
import kotlin.math.roundToInt

/**
 * Ported from Pixel VFX Codex (MIT): one world definition, several cameras.
 * 2D is front-on oblique with flat colour bands and 1 px outlines.
 * 2.5D is a fixed 30 degree oblique with dither and a long shadow.
 * The 3D orbit camera is deliberately NOT ported.
 */
object CameraProjection {
    private const val COS30 = 0.8660254f
    private const val SIN30 = 0.5f

    data class P(val x: Int, val y: Int, val depth: Float)

    fun project(mode: CameraMode, x: Float, y: Float, z: Float): P = when (mode) {
        CameraMode.TWO_D -> P(x.roundToInt(), (y - z * 0.5f).roundToInt(), z)
        CameraMode.TWO_POINT_FIVE_D -> P(
            (x + z * COS30 * 0.5f).roundToInt(),
            (y - z * SIN30 * 0.5f).roundToInt(),
            z
        )
    }

    /** Long hard cast shadow offset for the 2.5D camera, whole pixels only. */
    fun shadowOffset(mode: CameraMode, height: Float): Pair<Int, Int> = when (mode) {
        CameraMode.TWO_D -> 0 to 0
        CameraMode.TWO_POINT_FIVE_D -> (height * 0.6f).roundToInt() to (height * 0.3f).roundToInt()
    }

    /** 2D steps at 12 fps, 2.5D at 20 fps. Returns the quantised time. */
    fun stepTime(mode: CameraMode, ms: Long): Long {
        val stepMs = 1000L / mode.stepFps
        return (ms / stepMs) * stepMs
    }
}
