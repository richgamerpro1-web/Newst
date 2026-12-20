package id.hpdealfinder.pixelworlds.core.model

enum class IdentityStatus { CONFIRMED, PROVISIONAL, UNKNOWN }
enum class AnchorType { GROUND, FLYING, VIRTUAL_GROUND }
enum class AssetAvailability { AVAILABLE, PROCEDURAL_PLACEHOLDER, UNAVAILABLE_ASSET }
enum class PlayMode { LOOP, ONCE, PING_PONG, REVERSE }

enum class AnimationState {
    IDLE, MOVEMENT, ATTACK, SPECIAL, ULTIMATE,
    ENTER, EXIT, HIT_REACTION, RECOVERY, PAUSED, POSTER_FRAME
}

data class Pivot(val x: Int, val y: Int)
data class BoundingBox(val x: Int, val y: Int, val w: Int, val h: Int)

/**
 * Ported from Pixel VFX Codex (MIT): one definition, several cameras.
 * The 3D orbit camera is NOT ported: this APK carries no 3D rasteriser.
 */
enum class CameraMode(
    val logicalW: Int,
    val logicalH: Int,
    val dither: Boolean,
    val outline: Boolean,
    val stepFps: Int
) {
    TWO_D(320, 180, false, true, 12),
    TWO_POINT_FIVE_D(320, 180, true, false, 20)
}
