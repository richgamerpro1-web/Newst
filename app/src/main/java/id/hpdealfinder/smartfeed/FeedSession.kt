package id.hpdealfinder.smartfeed

/** Susunan feed untuk satu kategori. [freshIds] = konten baru yang seharusnya di atas, menunggu pengguna menyegarkan. */
data class FeedArrangement(val order: List<String>, val freshIds: List<String> = emptyList())

/**
 * Menjaga urutan selama pengguna menggulir: bagian yang sudah tampil tidak pernah diacak ulang, sedangkan bagian yang
 * belum terlihat boleh berubah mengikuti peringkat terbaru.
 */
class FeedSession {
    private var order: List<String> = emptyList()
    private var known: Set<String> = emptySet()

    /** [locked] = banyak item teratas yang tidak boleh bergeser. 0 = susun semuanya dari awal. */
    fun arrange(ranked: List<String>, locked: Int): FeedArrangement {
        if (locked <= 0 || order.isEmpty()) {
            order = ranked
            known = ranked.toHashSet()
            return FeedArrangement(ranked)
        }
        val available = ranked.toHashSet()
        val kept = order.take(locked).filter { it in available }
        val keptSet = kept.toHashSet()
        // `known` hanya diisi saat sesi disusun dari awal, jadi jumlah "konten baru" tidak turun sendiri sebelum disegarkan.
        val fresh = ranked.take(kept.size.coerceAtLeast(1)).filter { it !in known }
        order = kept + ranked.filter { it !in keptSet }
        return FeedArrangement(order, fresh)
    }

    fun reset() {
        order = emptyList()
        known = emptySet()
    }
}
