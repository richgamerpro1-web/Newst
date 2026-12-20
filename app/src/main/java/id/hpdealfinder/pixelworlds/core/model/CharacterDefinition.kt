package id.hpdealfinder.pixelworlds.core.model

data class CharacterDefinition(
    val id: String,
    val provisionalName: String,
    val identityStatus: IdentityStatus,
    val sourceFile: String,
    val sourceBoundingBox: BoundingBox,
    val originalPosition: Pair<Int, Int>,
    val frameWidth: Int,
    val frameHeight: Int,
    val anchorType: AnchorType,
    val paletteHash: Int,
    val outlineIntegrityStatus: String,
    val animations: Map<AnimationState, AnimationDefinition>,
    val missingFrames: List<AnimationState>
) {
    init {
        require(animations.keys.containsAll(CoreStates)) {
            "Character $id must declare all five core states, even as UNAVAILABLE_ASSET"
        }
    }

    companion object {
        val CoreStates = listOf(
            AnimationState.IDLE,
            AnimationState.MOVEMENT,
            AnimationState.ATTACK,
            AnimationState.SPECIAL,
            AnimationState.ULTIMATE
        )
    }
}
