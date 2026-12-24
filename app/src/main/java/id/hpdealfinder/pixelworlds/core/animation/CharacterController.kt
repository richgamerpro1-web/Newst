package id.hpdealfinder.pixelworlds.core.animation

import id.hpdealfinder.pixelworlds.core.model.AnimationDefinition
import id.hpdealfinder.pixelworlds.core.model.AnimationState
import id.hpdealfinder.pixelworlds.core.model.CharacterDefinition
import id.hpdealfinder.pixelworlds.core.model.FrameEvent
import id.hpdealfinder.pixelworlds.core.model.PlayMode
import id.hpdealfinder.pixelworlds.core.model.SpriteFrame
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** One controller per character. A character's state never changes another's. */
class CharacterController(
    val definition: CharacterDefinition,
    private var onEvent: (characterId: String, event: FrameEvent) -> Unit = { _, _ -> }
) {
    data class Snapshot(val animation: AnimationDefinition, val frameIndex: Int) {
        val state: AnimationState get() = animation.state
        val frame: SpriteFrame get() = animation.frames[frameIndex]
    }

    private val idle = definition.animations.getValue(AnimationState.IDLE)
    private val _snapshot = MutableStateFlow(Snapshot(idle, 0))
    val snapshot: StateFlow<Snapshot> = _snapshot

    private var startMs = 0L
    private var lastMs = 0L
    private var lastFrame = -1

    /** Menunggu hero selesai melangkah dan pose diamnya kembali ke gambar pertama, gambar yang juga mengawali semua aksi. */
    private var queued: AnimationState? = null
    val waiting: Boolean get() = queued != null

    fun setEventSink(sink: (String, FrameEvent) -> Unit) {
        onEvent = sink
    }

    fun requestState(state: AnimationState, clockMs: Long) {
        val (now, frame) = _snapshot.value
        val fromIdle = state.isAction || state == AnimationState.START
        when {
            now.state.isAction && clockMs - startMs < now.totalDurationMs -> {
                if (state.rank <= now.state.rank) return
                // Baru saja mulai (tap pertama dari tap ganda): langsung diganti. Selain itu ditunggu sampai selesai.
                if (clockMs - startMs <= CUT_MS) enter(state, clockMs) else queued = state
            }
            fromIdle && !(now.frames === idle.frames && frame == 0) -> if (state.rank >= (queued?.rank ?: 0)) queued = state
            else -> enter(state, clockMs)
        }
    }

    fun tick(clockMs: Long) {
        val now = _snapshot.value.animation
        val dt = (clockMs - lastMs).coerceAtLeast(0L)
        lastMs = clockMs
        if (queued != null && !now.state.isAction) {
            // Sisa napas dan langkah berhentinya diputar lebih cepat supaya sentuhan terasa langsung dijawab.
            startMs -= dt * (if (now.frames === idle.frames) BREATH_RUSH else STEP_RUSH)
        }
        val resolved = FrameResolver.resolve(now, clockMs - startMs)
        for (fi in FrameResolver.firedEvents(now, lastFrame, resolved.frameIndex)) {
            now.events.filter { it.frameIndex == fi }.forEach { onEvent(definition.id, it) }
        }
        val again = resolved.frameIndex < lastFrame
        lastFrame = resolved.frameIndex
        val upcoming = queued
        when {
            resolved.finished -> enter(now.next, clockMs)
            again && upcoming != null && now.frames === idle.frames -> enter(upcoming, clockMs)
            else -> _snapshot.value = Snapshot(now, resolved.frameIndex)
        }
    }

    private fun enter(state: AnimationState, clockMs: Long) {
        val upcoming = queued
        val target = if (state == AnimationState.IDLE && upcoming != null) upcoming else state
        val next = definition.animations[target] ?: idle
        if (target == upcoming || target.isAction) queued = null
        // Melayang di tempat dan melayang ke samping memakai gambar yang sama: ayunannya tidak diulang dari awal.
        if (next.frames !== _snapshot.value.animation.frames || next.playMode == PlayMode.ONCE) {
            startMs = clockMs
            lastFrame = -1
        }
        lastMs = clockMs
        _snapshot.value = Snapshot(next, lastFrame.coerceAtLeast(0))
    }

    private companion object {
        const val CUT_MS = 330L
        const val BREATH_RUSH = 11
        const val STEP_RUSH = 1
    }
}
