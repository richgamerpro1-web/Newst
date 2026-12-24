package id.hpdealfinder.pixelworlds.core.model

enum class IdentityStatus { CONFIRMED, PROVISIONAL, UNKNOWN }
enum class AnchorType { GROUND, FLYING }
enum class PlayMode { LOOP, ONCE, PING_PONG, REVERSE }

/** [rank]: aksi yang sedang berjalan hanya disela oleh yang lebih tinggi. */
enum class AnimationState(val rank: Int) {
    IDLE(0), MOVEMENT(1), ATTACK(2), SPECIAL(3), ULTIMATE(4),

    /** Langkah pertama dari diam, dan berhenti dari langkah kaki yang satu atau yang lain. */
    START(1), STOP(1), STOP_FAR(1);

    val isAction: Boolean get() = rank > 1
}

data class Pivot(val x: Int, val y: Int)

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
