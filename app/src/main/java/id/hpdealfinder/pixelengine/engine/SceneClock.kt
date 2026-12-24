package id.hpdealfinder.pixelengine.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

/** Vsync yang datang sedikit lebih awal dari jadwal tetap dihitung sebagai langkah berikutnya. */
private const val EARLY_NS = 4_000_000L

/** Cadangan waktu untuk bangun dari tidur sebelum vsync yang dituju. */
private const val WAKE_EARLY_MS = 7L

/**
 * Satu clock terpusat untuk seluruh scene 13 karakter, berhenti saat app di background.
 */
@Composable
fun SceneClock(
    states: List<CharacterAnimState>,
    running: Boolean = true,
    targetFps: Int = 24,
    onTick: (dtMs: Float) -> Unit = {},
) {
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(states, running, targetFps, lifecycleOwner) {
        if (!running) return@LaunchedEffect
        val minStepNs = (1_000_000_000L / targetFps.coerceIn(10, 60))
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var prev = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val deltaNs = now - prev
                val leftNs = minStepNs - deltaNs
                if (leftNs > EARLY_NS) {
                    // Tidur sampai mendekati langkah berikutnya, bukan meminta frame di setiap vsync. Bangun lebih awal
                    // sedikit: bila terlewat satu vsync saja, langkah 33 ms menjadi 50 ms dan geraknya tersendat.
                    val sleepMs = leftNs / 1_000_000L - WAKE_EARLY_MS
                    if (sleepMs > 0L) delay(sleepMs)
                    continue
                }
                val dtMs = (deltaNs / 1_000_000f).coerceIn(0f, 100f)
                prev = now
                for (i in states.indices) {
                    states[i].advance(dtMs)
                }
                onTick(dtMs)
            }
        }
    }
}
