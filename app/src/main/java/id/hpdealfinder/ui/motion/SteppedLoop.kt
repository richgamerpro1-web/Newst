package id.hpdealfinder.ui.motion

import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay

/** Benar saat isi tertutup layar lain: hiasan yang tidak terlihat berhenti meminta frame. */
internal val LocalAmbientPaused = compositionLocalOf { false }

/** Aurora sangat lembut & lambat: 12 fps tidak terlihat beda, tetapi feed + blur kaca tidak digambar tiap vsync. */
internal const val AMBIENT_FPS = 12

/** Hiasan kecil di kartu (kilau, api, denyut). */
internal const val ACCENT_FPS = 24

/**
 * Fase 0..1 yang berulang tiap [periodMs], diperbarui paling banyak [fps] kali per detik.
 *
 * rememberInfiniteTransition meminta frame di setiap vsync (60-120 per detik) selama elemen tampil.
 * Untuk hiasan yang selalu ada di layar, itu membuat HP tidak pernah istirahat. Baca nilainya di fase draw /
 * graphicsLayer supaya tidak memicu recomposition.
 */
@Composable
internal fun rememberSteppedPhase(periodMs: Int, fps: Int): State<Float> {
    val paused = LocalAmbientPaused.current
    return produceState(initialValue = 0f, periodMs, fps, paused) {
        if (paused) return@produceState
        val stepMs = 1000L / fps
        while (true) {
            val now = withInfiniteAnimationFrameMillis { it }
            value = loopPhase(now, periodMs)
            delay(msToNextStep(now, stepMs))
        }
    }
}

internal fun loopPhase(nowMs: Long, periodMs: Int): Float = (nowMs % periodMs) / periodMs.toFloat()

/** Langkah mengikuti kelipatan waktu yang sama, supaya beberapa hiasan berbagi frame. Selalu 1..stepMs. */
internal fun msToNextStep(nowMs: Long, stepMs: Long): Long = stepMs - nowMs % stepMs

/** Fase 0..1 menjadi naik-turun 0 -> 1 -> 0 (pengganti RepeatMode.Reverse). */
internal fun pingPong(phase: Float): Float = if (phase < 0.5f) phase * 2f else 2f - phase * 2f
