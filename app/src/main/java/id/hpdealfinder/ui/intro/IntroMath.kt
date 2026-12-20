package id.hpdealfinder.ui.intro

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Waktu & gerak intro pembuka (murni, dites di JVM). Total ±1,9 detik, bisa dilewati dengan ketuk. */
object IntroMath {
    const val TOTAL_MS = 1_900L
    const val REDUCED_MOTION_MS = 450L
    const val ORBIT_DOTS = 14

    /** Progres 0..1 di dalam jendela [startMs, endMs]. */
    fun window(elapsedMs: Long, startMs: Long, endMs: Long): Float =
        ((elapsedMs - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)

    /** Ease-out dengan sedikit lewat (overshoot) untuk logo yang "mendarat". */
    fun backOut(t: Float, overshoot: Float = 1.7f): Float {
        val x = t.coerceIn(0f, 1f) - 1f
        return 1f + x * x * ((overshoot + 1f) * x + overshoot)
    }

    fun easeOutCubic(t: Float): Float {
        val x = 1f - t.coerceIn(0f, 1f)
        return 1f - x * x * x
    }

    /** Logo berputar masuk dari 100° (sumbu Y) ke 0°. */
    fun logoRotationY(elapsedMs: Long): Float = 100f * (1f - easeOutCubic(window(elapsedMs, 0, 700)))
    fun logoScale(elapsedMs: Long): Float = 0.4f + 0.6f * backOut(window(elapsedMs, 0, 700))

    /** Huruf ke-[index] dari [count] muncul bergiliran. */
    fun letterProgress(index: Int, count: Int, elapsedMs: Long): Float {
        val step = 380L / count.coerceAtLeast(1)
        val start = 450L + index * step
        return easeOutCubic(window(elapsedMs, start, start + 360L))
    }

    fun subtitleAlpha(elapsedMs: Long): Float = window(elapsedMs, 950, 1_250)

    /**
     * Titik orbit 3D ke-[index]: (x, y, depth) dengan depth -1 (belakang) .. 1 (depan).
     * Orbit elips miring sehingga titik di depan lebih besar & terang.
     */
    fun orbitPoint(index: Int, elapsedMs: Long, radius: Float): FloatArray {
        val angle = (index.toFloat() / ORBIT_DOTS) * 2f * Math.PI.toFloat() + elapsedMs / 520f
        val depth = sin(angle)
        val x = cos(angle) * radius
        val y = sin(angle) * radius * 0.32f - cos(angle) * radius * 0.08f
        return floatArrayOf(x, y, depth)
    }

    /** Lubang lingkaran yang membesar menyingkap aplikasi di akhir intro. */
    fun revealRadius(elapsedMs: Long, width: Float, height: Float): Float {
        // Dari tengah layar ke sudut = setengah diagonal (+ sedikit agar tepi benar-benar bersih).
        val maxR = hypot(width, height) / 2f * 1.04f
        return maxR * easeOutCubic(window(elapsedMs, 1_450, TOTAL_MS))
    }

    fun isFinished(elapsedMs: Long, reducedMotion: Boolean): Boolean =
        elapsedMs >= if (reducedMotion) REDUCED_MOTION_MS else TOTAL_MS
}
