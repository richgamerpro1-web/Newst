package id.hpdealfinder.pixelworlds.core.model

data class CharacterDefinition(
    val id: String,
    val provisionalName: String,
    val identityStatus: IdentityStatus,
    val anchorType: AnchorType,
    /** Tinggi pusat badannya di atas titik pijak (px), saat berdiri atau saat melayang. */
    val bodyHeight: Int,
    val paletteHash: Int,
    val animations: Map<AnimationState, AnimationDefinition>
) {
    init {
        require(animations.keys.containsAll(CoreStates)) { "Character $id must declare all five core states" }
    }

    /** Pose diamnya, yang juga mengawali dan mengakhiri semua aksinya. */
    val poster: SpriteFrame get() = animations.getValue(AnimationState.IDLE).frames.first()

    /** Semua sheet yang dipakai animasinya; sheet pose diamnya yang pertama. */
    val sheets: Set<SpriteSource> by lazy {
        animations.values.flatMapTo(linkedSetOf(poster.sheet)) { animation -> animation.frames.map { it.sheet } }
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
