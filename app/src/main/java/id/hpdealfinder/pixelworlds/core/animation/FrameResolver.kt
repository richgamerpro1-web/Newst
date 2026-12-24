package id.hpdealfinder.pixelworlds.core.animation

import id.hpdealfinder.pixelworlds.core.model.AnimationDefinition
import id.hpdealfinder.pixelworlds.core.model.PlayMode

object FrameResolver {
    data class Resolved(val frameIndex: Int, val finished: Boolean)

    fun resolve(def: AnimationDefinition, elapsedMs: Long): Resolved {
        val total = def.totalDurationMs
        if (total <= 0 || def.frameCount <= 0) return Resolved(0, true)
        val safeElapsed = elapsedMs.coerceAtLeast(0L)
        val t = when (def.playMode) {
            PlayMode.LOOP -> (safeElapsed % total).toInt()
            PlayMode.ONCE -> safeElapsed.coerceAtMost(total.toLong()).toInt()
            PlayMode.PING_PONG -> {
                val cycle = (safeElapsed % (total * 2L)).toInt()
                if (cycle < total) cycle else total - (cycle - total)
            }
            PlayMode.REVERSE -> (total - 1 - (safeElapsed % total).toInt()).coerceAtLeast(0)
        }
        var acc = 0
        for (i in def.frameDurationsMs.indices) {
            acc += def.frameDurationsMs[i]
            if (t < acc) {
                val finished = def.playMode == PlayMode.ONCE && safeElapsed >= total
                return Resolved(i, finished)
            }
        }
        return Resolved(def.frameCount - 1, def.playMode == PlayMode.ONCE)
    }

    fun firedEvents(def: AnimationDefinition, previousFrame: Int, currentFrame: Int): List<Int> {
        if (previousFrame == currentFrame) return emptyList()
        // Animasi yang berulang bisa saja baru kembali ke gambar-gambar awalnya.
        val wrapped = currentFrame < previousFrame
        return def.events.map { it.frameIndex }.filter { at ->
            if (wrapped) at > previousFrame || at <= currentFrame else at in previousFrame + 1..currentFrame
        }
    }
}
