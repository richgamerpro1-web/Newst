package id.hpdealfinder.ui.motion

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Matematika murni untuk efek AI (tanpa Compose), supaya bentuk gerakannya bisa diuji di JVM.
 */
object AiFxMath {

    /**
     * Angkat titik "sedang mengetik" ke-[index] pada waktu [timeFraction] (0..1 per siklus).
     * Tiap titik terlambat sedikit dari titik sebelumnya, sehingga terlihat seperti gelombang.
     * @return 0 (diam) .. 1 (paling tinggi)
     */
    fun typingDotLift(timeFraction: Float, index: Int, phaseStep: Float = 0.16f, activeWindow: Float = 0.42f): Float {
        val raw = (timeFraction - index * phaseStep) % 1f
        val phase = if (raw < 0f) raw + 1f else raw
        if (phase >= activeWindow) return 0f
        return sin(phase / activeWindow * PI).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Jumlah huruf yang terlihat untuk efek mesin ketik. Teks panjang dipercepat agar selesai
     * paling lama [maxDurationMs].
     */
    fun typewriterVisibleChars(
        elapsedMs: Long,
        totalChars: Int,
        charsPerSecond: Float = 90f,
        maxDurationMs: Long = 1_600L
    ): Int {
        if (totalChars <= 0) return 0
        if (elapsedMs <= 0L) return 0
        val cps = max(charsPerSecond, totalChars * 1000f / maxDurationMs.coerceAtLeast(1L))
        val shown = (elapsedMs * cps / 1000f).toInt()
        return min(totalChars, shown)
    }

    /** Sisa waktu tunggu 1 (baru mulai) .. 0 (selesai). */
    fun countdownFraction(nowMillis: Long, startMillis: Long, endMillis: Long): Float {
        if (endMillis <= startMillis) return 0f
        val remaining = (endMillis - nowMillis).toFloat() / (endMillis - startMillis).toFloat()
        return remaining.coerceIn(0f, 1f)
    }

    /** "m:ss" untuk sisa waktu tunggu (dibulatkan ke atas, tidak pernah negatif). */
    fun formatCountdown(remainingMs: Long): String {
        val totalSeconds = ((remainingMs.coerceAtLeast(0L) + 999L) / 1000L)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "$minutes:${seconds.toString().padStart(2, '0')}"
    }

    /**
     * Goyangan teredam (efek "ditolak"): mulai kuat lalu mereda ke 0 saat [progress] = 1.
     * @return -1..1, dikali amplitudo di pemanggil.
     */
    fun shakeOffset(progress: Float, cycles: Int = 4): Float {
        val p = progress.coerceIn(0f, 1f)
        return (sin(p * cycles * 2.0 * PI) * (1f - p)).toFloat()
    }

    /** Kemiringan 3D dari posisi sentuh 0..1 → -max..max derajat (tengah = 0). */
    fun tiltDegrees(touchFraction: Float, maxDegrees: Float = 6f): Float =
        (touchFraction.coerceIn(0f, 1f) - 0.5f) * 2f * maxDegrees
}
