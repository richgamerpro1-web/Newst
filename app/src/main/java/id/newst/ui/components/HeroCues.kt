package id.newst.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/** Keadaan feed yang perubahannya ditanggapi hero. [hidden] = pemberitahuan kartu yang baru disembunyikan, null bila tidak ada. */
internal class FeedSignals(
    val tab: String,
    val category: String,
    val sort: String,
    val place: String,
    val filtersOpen: Boolean,
    val hidden: Any?,
    val reading: Boolean,
    /** Daftarnya sudah habis dan sedang dilihat sampai bawah; dibaca di luar penyusunan karena berubah selama menggulir. */
    val atEnd: () -> Boolean,
    val hasMusic: Boolean,
    val musicPlaying: Boolean,
    val song: String?,
)

/**
 * Mengubah tombol yang ditekan dan kejadian di feed menjadi tanggapan hero. Hanya perubahan yang dihitung: keadaan saat layar
 * pertama kali tampil tidak pernah dianggap sebuah kejadian, begitu juga isi database yang baru termuat sebelum [readyAtMs].
 */
@Composable
internal fun HeroCues(stage: HeroStageController, readyAtMs: Long, now: FeedSignals) {
    val latest by rememberUpdatedState(now)
    val readyAt by rememberUpdatedState(readyAtMs)
    fun cue(cue: HeroCue) {
        if (SystemClock.uptimeMillis() > readyAt) stage.emit(HeroStageEvent.Cue(cue))
    }
    // Berpindah tab juga bisa mengganti filternya; itu sudah ditanggapi penjaga tabnya.
    OnChange(now.tab to now.category) { old, new -> if (old.first == new.first) cue(HeroCue.CATEGORY) }
    OnChange(now.sort) { _, _ -> cue(HeroCue.SORT) }
    OnChange(now.place) { _, _ -> cue(HeroCue.PLACE) }
    OnChange(now.filtersOpen) { _, open -> if (open) cue(HeroCue.FILTER) }
    OnChange(now.hidden) { _, notice -> if (notice != null) cue(HeroCue.HIDDEN) }
    OnChange(now.reading) { _, reading -> if (!reading) cue(HeroCue.CAME_BACK) }
    // Lagu yang tersambung lagi saat aplikasi dibuka, atau pemutar yang ditutup, bukan tombol yang ditekan.
    OnChange(Triple(now.hasMusic, now.musicPlaying, now.song)) { old, new ->
        when {
            !new.first -> Unit
            old.first && old.third != new.third && old.third != null -> cue(HeroCue.NEXT_SONG)
            old.second != new.second -> cue(if (new.second) HeroCue.PLAY else HeroCue.PAUSE)
        }
    }
    LaunchedEffect(Unit) {
        var before = true
        snapshotFlow { latest.atEnd() }.collect { end ->
            if (end && !before) cue(HeroCue.FEED_END)
            before = end
        }
    }
}

/** Tombol [spot] ditekan: hero di atasnya terpental, lalu seseorang menanggapi [cue]. */
internal fun HeroStageController.press(spot: HeroSpot, cue: HeroCue) {
    emit(HeroStageEvent.Press(spot))
    emit(HeroStageEvent.Cue(cue))
}

@Composable
private fun <T> OnChange(value: T, change: (old: T, new: T) -> Unit) {
    val seen = remember { arrayOf<Any?>(value) }
    LaunchedEffect(value) {
        @Suppress("UNCHECKED_CAST")
        val old = seen[0] as T
        seen[0] = value
        if (old != value) change(old, value)
    }
}
