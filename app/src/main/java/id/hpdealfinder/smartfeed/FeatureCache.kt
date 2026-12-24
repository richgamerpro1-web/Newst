package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.MallDirectory
import id.hpdealfinder.discovery.SourceRegistry
import java.util.Locale

/**
 * Pencocokan teks (kategori, jenis barang, sumber) hanya dijalankan sekali per item, lalu dipakai ulang tiap kali
 * feed disusun ulang (jam berjalan tiap 15 detik). Ukurannya dibatasi supaya RAM tidak terus bertambah.
 */
class FeatureCache(private val sources: SourceRegistry, private val malls: MallDirectory, private val maxEntries: Int = 4_000) {
    private class Entry(val stamp: Long, val features: ItemFeatures)

    private val entries = LinkedHashMap<String, Entry>()

    @Synchronized
    fun of(item: PromoItem): ItemFeatures {
        val stamp = stampOf(item)
        entries[item.id]?.takeIf { it.stamp == stamp }?.let { return it.features }
        val features = compute(item)
        entries[item.id] = Entry(stamp, features)
        if (entries.size > maxEntries) entries.keys.iterator().run { next(); remove() }
        return features
    }

    private fun compute(item: PromoItem): ItemFeatures {
        val source = sources.match(item)
        val sourceKey = malls[item.mallId]?.id ?: source?.id ?: item.authorHandle.lowercase(Locale.ROOT)
        val hasCounts = item.sourceId == null
        return ItemFeatures(
            labels = ContentClassifier.classify(item, DealTopic.fromName(source?.topic)),
            source = source,
            sourceKey = sourceKey,
            // Item dari RSS tidak punya angka suka/komentar. Itu "tidak diketahui", bukan nol.
            publicEngagement = if (hasCounts) {
                item.likeCount.coerceAtLeast(0) + item.replyCount.coerceAtLeast(0) * 3 + item.repostCount.coerceAtLeast(0) * 2
            } else {
                null
            }
        )
    }

    private fun stampOf(item: PromoItem): Long =
        item.updatedAtMillis * 31 + item.likeCount + item.replyCount * 7L + item.repostCount * 13L + item.regionIds.hashCode()
}
