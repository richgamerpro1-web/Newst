package id.hpdealfinder.ui

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import id.hpdealfinder.smartfeed.FeedCategory
import kotlin.math.roundToInt

/**
 * Header kaca menyingkir saat feed digulir ke bawah dan kembali saat digulir ke atas (seperti aplikasi Threads), jadi
 * ruang baca jauh lebih lega. Bagian paling bawahnya setinggi [pinnedPx] (filter kategori) tidak pernah ikut hilang.
 */
@Stable
internal class CollapsingHeader {
    var heightPx by mutableIntStateOf(0)
        private set
    var offsetPx by mutableFloatStateOf(0f)
        private set
    private var pinnedPx by mutableIntStateOf(0)

    private val limitPx: Float get() = (heightPx - pinnedPx).coerceAtLeast(0).toFloat()

    /** 0 = terbuka penuh, 1 = tinggal bagian yang menempel. */
    val collapsedFraction: Float get() = if (limitPx == 0f) 0f else -offsetPx / limitPx

    val scrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (limitPx > 0f) offsetPx = (offsetPx + available.y).coerceIn(-limitPx, 0f)
            return Offset.Zero
        }
    }

    /** Tinggi berubah (mis. banner muncul): yang sudah tertutup tetap tertutup, yang terbuka tetap terbuka. */
    fun onMeasured(heightPx: Int, pinnedPx: Int) {
        val wasClosed = limitPx > 0f && offsetPx <= -limitPx
        this.heightPx = heightPx
        this.pinnedPx = pinnedPx
        offsetPx = if (wasClosed) -limitPx else offsetPx.coerceIn(-limitPx, 0f)
    }

    fun expand() {
        offsetPx = 0f
    }

    /** Daftar yang baru tampil mulai tepat di bawah header, juga saat header sedang tertutup. */
    fun align(list: LazyListState) {
        val hidden = -offsetPx.roundToInt()
        if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < hidden) list.requestScrollToItem(0, hidden)
    }

    /**
     * Header yang bertambah tinggi saat berpindah daftar (mis. ada banner) menyisakan celah di bawah filter: isinya naik
     * dulu, dan header baru turun bila isinya terlalu pendek untuk digulir sejauh itu.
     */
    suspend fun closeGap(list: LazyListState) {
        if (gapAbove(list) > 0f) list.scrollBy(gapAbove(list))
        val gap = gapAbove(list)
        if (gap > 0f) animate(offsetPx, offsetPx + gap) { value, _ -> offsetPx = value.coerceIn(-limitPx, 0f) }
    }

    private fun gapAbove(list: LazyListState): Float =
        if (list.firstVisibleItemIndex > 0) 0f else -offsetPx - list.firstVisibleItemScrollOffset
}

/** Posisi gulir tiap daftar (per filter, per mode AI, dan Tersimpan), bertahan saat layar diputar. */
internal class FeedScrollStates(
    private val lists: MutableMap<String, LazyListState> = mutableMapOf(),
    private val sessions: MutableMap<String, Int> = mutableMapOf()
) {
    fun of(key: String): LazyListState = lists.getOrPut(key) { LazyListState() }

    /** true bila daftar ini disusun ulang dari atas sejak terakhir ditampilkan. */
    fun isRestarted(key: String, sessionId: Int): Boolean {
        val previous = sessions.put(key, sessionId)
        return previous != null && previous != sessionId
    }

    companion object {
        val Saver: Saver<FeedScrollStates, Any> = listSaver(
            save = { all ->
                all.lists.flatMap { (key, list) ->
                    listOf<Any>(key, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, all.sessions[key] ?: 0)
                }
            },
            restore = { flat ->
                val rows = flat.chunked(4)
                FeedScrollStates(
                    lists = rows.associateTo(mutableMapOf()) { (key, index, offset) -> key as String to LazyListState(index as Int, offset as Int) },
                    sessions = rows.associateTo(mutableMapOf()) { (key, _, _, session) -> key as String to session as Int }
                )
            }
        )
    }
}

/** Cara terakhir pengguna berpindah daftar: menentukan arah geser isinya dan apakah header tetap tertutup. */
internal class FeedNavigation {
    /** Dipilih dari baris filter di header, bukan dari bar bawah atau tombol kembali. */
    var isFromStrip = false
    private var tab = AppTab.ALL
    private var category = FeedCategory.FOR_YOU
    private var position = 0

    /** Naik saat bergerak ke kanan, turun saat ke kiri: menurut baris filter, atau menurut bar bawah. */
    fun positionOf(tab: AppTab, category: FeedCategory): Int {
        if (tab == this.tab && category == this.category) return position
        val forward = if (isFromStrip) category > this.category else tab > this.tab
        position += if (forward) 1 else -1
        this.tab = tab
        this.category = category
        return position
    }
}
