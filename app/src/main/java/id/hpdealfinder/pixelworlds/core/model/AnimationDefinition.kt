package id.hpdealfinder.pixelworlds.core.model

data class FrameEvent(
    val frameIndex: Int,
    val kind: String, // HIT, PROJECTILE_SPAWN, ENV_FLASH, STEP, CHARGE, RECOVERY_START, AFTERMATH
    val payload: Map<String, String> = emptyMap()
)

data class AnimationDefinition(
    val id: String,
    val state: AnimationState,
    val spriteSheetKey: String,
    val frameCount: Int,
    val columns: Int,
    val rows: Int,
    val rowOffset: Int = 0,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameDurationsMs: IntArray,
    val nominalFps: Int,
    val playMode: PlayMode,
    val pivot: Pivot,
    val anchor: AnchorType,
    val hitFrames: IntArray = IntArray(0),
    val invulnFrames: IntArray = IntArray(0),
    val events: List<FrameEvent> = emptyList(),
    val vfxId: String? = null,
    val environmentEventId: String? = null,
    val recoveryState: AnimationState? = null,
    val fallbackState: AnimationState = AnimationState.IDLE,
    val availability: AssetAvailability = AssetAvailability.AVAILABLE
) {
    init {
        require(frameDurationsMs.size == frameCount) { "frameDurationsMs != frameCount for $id" }
        require(columns * rows >= frameCount) { "grid too small for $id" }
    }

    val totalDurationMs: Int get() = frameDurationsMs.sum()

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AnimationDefinition) return false
        return id == other.id &&
            state == other.state &&
            spriteSheetKey == other.spriteSheetKey &&
            frameCount == other.frameCount &&
            columns == other.columns &&
            rows == other.rows &&
            rowOffset == other.rowOffset
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + state.hashCode()
        result = 31 * result + spriteSheetKey.hashCode()
        result = 31 * result + frameCount
        result = 31 * result + rowOffset
        return result
    }
}
