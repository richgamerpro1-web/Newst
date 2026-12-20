package id.hpdealfinder.pixelworlds.core.animation

import id.hpdealfinder.pixelworlds.core.model.AnimationDefinition
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.AssetAvailability
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.FrameEvent
import id.hpdealfinder.pixelworlds.core.model.PlayMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One controller per character. A character's state never changes another's. */
class CharacterController(
    val definition: CharacterDefinition,
    private var onEvent: (characterId: String, event: FrameEvent) -> Unit = { _, _ -> }
) {
    data class Snapshot(
        val state: AnimationState,
        val animation: AnimationDefinition?,
        val frameIndex: Int,
        val stateStartMs: Long,
        val availability: AssetAvailability
    )

    private var _state: AnimationState = AnimationState.IDLE
    private var stateStartMs: Long = 0L
    private var lastFrame: Int = -1

    private val _snapshot = MutableStateFlow(
        Snapshot(
            AnimationState.IDLE,
            definition.animations[AnimationState.IDLE],
            0,
            0L,
            definition.animations[AnimationState.IDLE]?.availability
                ?: AssetAvailability.UNAVAILABLE_ASSET
        )
    )
    val snapshot: StateFlow<Snapshot> = _snapshot

    fun setEventSink(sink: (String, FrameEvent) -> Unit) {
        onEvent = sink
    }

    fun requestState(state: AnimationState, clockMs: Long) {
        val current = definition.animations[_state]
        if (current != null && current.playMode == PlayMode.ONCE) {
            val localMs = clockMs - stateStartMs
            if (localMs < current.totalDurationMs && !isHigherPriority(state, _state)) {
                return
            }
        }
        val target = definition.animations[state]
        val resolved = if (target == null || target.availability == AssetAvailability.UNAVAILABLE_ASSET) {
            target?.fallbackState ?: AnimationState.IDLE
        } else {
            state
        }
        _state = resolved
        stateStartMs = clockMs
        lastFrame = -1
        val nextDef = definition.animations[resolved]
        _snapshot.value = Snapshot(
            resolved,
            nextDef,
            0,
            stateStartMs,
            nextDef?.availability ?: AssetAvailability.UNAVAILABLE_ASSET
        )
    }

    fun tick(clockMs: Long) {
        val def = definition.animations[_state] ?: return
        val localMs = (clockMs - stateStartMs).coerceAtLeast(0L)
        val resolved = FrameResolver.resolve(def, localMs)
        for (fi in FrameResolver.firedEvents(def, lastFrame, resolved.frameIndex)) {
            def.events.filter { it.frameIndex == fi }.forEach { onEvent(definition.id, it) }
        }
        lastFrame = resolved.frameIndex
        _snapshot.value = Snapshot(_state, def, resolved.frameIndex, stateStartMs, def.availability)
        if (resolved.finished && def.recoveryState != null) {
            requestState(def.recoveryState, clockMs)
        } else if (resolved.finished && def.playMode == PlayMode.ONCE) {
            requestState(def.fallbackState, clockMs)
        }
    }

    private fun isHigherPriority(a: AnimationState, b: AnimationState): Boolean {
        val order = listOf(
            AnimationState.IDLE,
            AnimationState.MOVEMENT,
            AnimationState.RECOVERY,
            AnimationState.HIT_REACTION,
            AnimationState.ATTACK,
            AnimationState.SPECIAL,
            AnimationState.ULTIMATE
        )
        return order.indexOf(a) > order.indexOf(b)
    }
}
