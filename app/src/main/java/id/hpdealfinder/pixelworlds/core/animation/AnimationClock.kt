package id.hpdealfinder.pixelworlds.core.animation

import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** One shared frame clock per scene. Stops when the scene is not visible. */
class AnimationClock {
    private var startNanos = 0L
    private var pausedAt = 0L
    private var pausedAccum = 0L
    private var job: Job? = null

    @Volatile
    private var _elapsedMs: Long = 0L
    val elapsedMs: Long get() = _elapsedMs

    private var frameCallback: ((Long) -> Unit)? = null

    fun start(scope: CoroutineScope, onFrame: (elapsedMs: Long) -> Unit) {
        frameCallback = onFrame
        if (job?.isActive == true) return
        pausedAt = 0L
        job = scope.launch {
            while (isActive) {
                withFrameNanos { now ->
                    if (pausedAt != 0L) return@withFrameNanos
                    if (startNanos == 0L) startNanos = now
                    val elapsed = ((now - startNanos - pausedAccum) / 1_000_000L).coerceAtLeast(0L)
                    _elapsedMs = elapsed
                    frameCallback?.invoke(elapsed)
                }
            }
        }
    }

    fun pause() {
        if (pausedAt == 0L) pausedAt = System.nanoTime()
    }

    fun resume() {
        if (pausedAt != 0L) {
            pausedAccum += (System.nanoTime() - pausedAt).coerceAtLeast(0L)
            pausedAt = 0L
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        frameCallback = null
    }

    fun reset() {
        startNanos = 0L
        pausedAt = 0L
        pausedAccum = 0L
        _elapsedMs = 0L
    }
}
