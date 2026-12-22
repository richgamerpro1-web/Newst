package id.hpdealfinder.ui.motion

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Menilai kelancaran dari lama tiap frame. Murni, jadi bisa dites tanpa HP. */
internal class JankDetector {
    private var frames = 0
    private var slow = 0
    private var slowWindows = 0

    /** Benar bila tersendat terus di beberapa jendela berurutan, bukan sekali saat memuat data. */
    fun onFrame(durationMs: Long): Boolean {
        frames++
        if (durationMs > SLOW_FRAME_MS) slow++
        if (frames < WINDOW_FRAMES) return false
        slowWindows = if (slow * 100 >= frames * SLOW_PERCENT) slowWindows + 1 else 0
        frames = 0
        slow = 0
        return slowWindows >= WINDOWS_NEEDED
    }

    companion object {
        /** Dua frame layar 60 Hz: jeda sepanjang ini sudah terlihat patah-patah. */
        const val SLOW_FRAME_MS = 32L
        const val WINDOW_FRAMES = 90
        const val SLOW_PERCENT = 20
        const val WINDOWS_NEEDED = 2
    }
}

/**
 * Mengukur frame asli di HP ini. Bila terus tersendat, [struggling] menjadi benar dan diingat untuk
 * peluncuran berikutnya, sehingga blur kaca & hiasan feed dimatikan. Tidak mengirim data ke mana pun.
 */
class SmoothnessMonitor(private val activity: Activity) {
    private val store = activity.getSharedPreferences("newst_smoothness", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())
    private var thread: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null

    var struggling by mutableStateOf(store.getBoolean(KEY, false))
        private set

    fun start() {
        if (struggling || listener != null) return
        val worker = HandlerThread("newst-smoothness").apply { start() }
        val detector = JankDetector()
        // Awal peluncuran selalu berat (intro, kompilasi kode, data pertama): jangan dinilai.
        val measureFrom = SystemClock.uptimeMillis() + WARM_UP_MS
        val onFrame = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (SystemClock.uptimeMillis() >= measureFrom && detector.onFrame(durationMs(metrics))) {
                main.post { if (listener != null) markStruggling() }
            }
        }
        thread = worker
        listener = onFrame
        activity.window.addOnFrameMetricsAvailableListener(onFrame, Handler(worker.looper))
    }

    fun stop() {
        listener?.let { activity.window.removeOnFrameMetricsAvailableListener(it) }
        listener = null
        thread?.quitSafely()
        thread = null
    }

    /** Dipanggil saat pengguna mematikan mode otomatis, supaya nanti dinilai ulang dari awal. */
    fun reset() {
        stop()
        store.edit().remove(KEY).apply()
        struggling = false
    }

    private fun markStruggling() {
        stop()
        store.edit().putBoolean(KEY, true).apply()
        struggling = true
    }

    private fun durationMs(metrics: FrameMetrics): Long {
        val total = metrics.getMetric(FrameMetrics.TOTAL_DURATION)
        val gpu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) metrics.getMetric(FrameMetrics.GPU_DURATION) else 0L
        return maxOf(total, gpu) / 1_000_000L
    }

    private companion object {
        const val KEY = "struggling"
        const val WARM_UP_MS = 12_000L
    }
}
