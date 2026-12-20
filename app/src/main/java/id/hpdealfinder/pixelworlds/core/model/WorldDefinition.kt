package id.hpdealfinder.pixelworlds.core.model

enum class InteractionKind { TAP, DOUBLE_TAP, LONG_PRESS, DRAG, SWIPE_H, SWIPE_V, ATTACKABLE, HIDDEN }

data class ParallaxLayer(
    val id: String,
    val speed: Float,
    val paletteHash: Int,
    val amplitudePx: Int = 0,
    val proceduralSeed: Int
)

data class InteractiveObject(
    val id: String,
    val label: String = id.replace('_', ' '),
    val x: Int,
    val y: Int,
    val w: Int,
    val h: Int,
    val kind: InteractionKind,
    val responseEventId: String,
    val attackable: Boolean = false,
    val hidden: Boolean = false
)

data class EnvironmentReaction(
    val id: String,
    val vfxId: String? = null,
    val cameraShakePx: Int = 0,
    val flashIntensity: Float = 0f,
    val resetAfterMs: Int = 1500
)

data class WorldDefinition(
    val id: String,
    val characterId: String,
    val displayName: String,
    val logicalWidth: Int = 320,
    val logicalHeight: Int = 180,
    val palettePrimary: Int,
    val paletteSecondary: Int,
    val paletteAccent: Int,
    val parallaxLayers: List<ParallaxLayer>,
    val interactiveObjects: List<InteractiveObject>,
    val environmentReactions: Map<String, EnvironmentReaction>,
    val foregroundVfxId: String,
    val ambientVfxId: String,
    val ultimateAftermathVfxId: String,
    val resetSequenceId: String,
    val challengeId: String? = null
) {
    init {
        require(parallaxLayers.size >= 3) { "World $id needs >=3 parallax layers" }
        require(interactiveObjects.count { it.kind != InteractionKind.HIDDEN } >= 2)
        require(interactiveObjects.any { it.attackable })
        require(interactiveObjects.any { it.hidden })
    }
}
