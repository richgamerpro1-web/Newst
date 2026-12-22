package id.hpdealfinder.pixelengine.engine

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay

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
                if (deltaNs < minStepNs) {
                    // Tidur sampai langkah berikutnya, bukan meminta frame di setiap vsync.
                    delay(((minStepNs - deltaNs) / 1_000_000L).coerceAtLeast(1L))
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
