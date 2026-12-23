package id.hpdealfinder.music.audio

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface SleepMode {
    /** Berhenti pada waktu [SystemClock.elapsedRealtime] ini. */
    data class At(val elapsedMs: Long) : SleepMode

    /** Berhenti setelah lagu yang sedang diputar selesai. */
    data object EndOfTrack : SleepMode
}

/** Timer tidur. Layar menyetelnya di sini; PlaybackService yang mengecilkan suara lalu menjeda. */
object SleepTimer {
    /** Suara mengecil perlahan selama ini sebelum berhenti. */
    const val FADE_MS = 20_000L

    private val _mode = MutableStateFlow<SleepMode?>(null)
    val mode: StateFlow<SleepMode?> = _mode.asStateFlow()

    fun start(minutes: Int, nowMs: Long = SystemClock.elapsedRealtime()) {
        _mode.value = SleepMode.At(nowMs + minutes * 60_000L)
    }

    fun atEndOfTrack() { _mode.value = SleepMode.EndOfTrack }

    fun cancel() { _mode.value = null }

    /** Volume saat tersisa [leftMs]: penuh, lalu turun halus sampai nol. */
    fun volumeAt(leftMs: Long): Float {
        val t = (leftMs.toFloat() / FADE_MS).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** "12 menit lagi", "45 detik lagi". */
    fun leftText(leftMs: Long): String {
        val s = (leftMs.coerceAtLeast(0L) + 999) / 1000
        return if (s >= 60) "${(s + 59) / 60} menit lagi" else "$s detik lagi"
    }
}
