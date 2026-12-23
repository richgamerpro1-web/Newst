package id.hpdealfinder.data

import id.hpdealfinder.data.ai.LocalClassificationResult
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.RawThreadPost
import id.hpdealfinder.data.search.PromoSearch
import id.hpdealfinder.data.search.SearchQuery

/** Postingan yang sudah digolongkan di HP dan siap tampil. */
class FeedCandidate(val post: RawThreadPost, val local: LocalClassificationResult, val item: PromoItem)

/**
 * Memilih hasil ambilan yang layak tampil: yang basi, yang sudah lewat, obrolan, dan postingan asing dibuang; sisanya
 * diurutkan dari yang paling dicari lalu paling baru.
 */
object FeedPicker {
    /** Promo dengan tanggal berakhir yang jelas tetap berguna selama masih berlaku, walau pengumumannya sudah lama. */
    const val VALID_MAX_AGE_MILLIS = 45L * MallHuntConstants.MILLIS_PER_DAY

    /** Pencarian dengan hasil lebih sedikit dari ini ditambah yang meragukan, supaya tidak kosong begitu saja. */
    private const val ENOUGH_RESULTS = 3
    private const val MAX_DOUBTFUL = 6

    fun pick(all: List<FeedCandidate>, query: SearchQuery?, nowMillis: Long): List<FeedCandidate> {
        val today = MallHuntConstants.currentWibDateIso(nowMillis)
        val current = all.filter { isCurrent(it.item, nowMillis) && !InstantClassifier.isBotReply(it.post) }
        val tiers = query?.let { PromoSearch.find(current.map(FeedCandidate::item), it, nowMillis).tiers }.orEmpty()
        val (accepted, rejected) = current.partition { InstantClassifier.belongsInFeed(it.post, it.local, matchesSearch = it.item.id in tiers) }
        val (ended, valid) = accepted.partition { PromoPeriod.hasEnded(it.item, today) && it.post.sourceChannel !in MallHuntConstants.PERSONAL_CHANNELS }

        val order = compareBy<FeedCandidate> { if (query == null) 0 else tiers[it.item.id] ?: Int.MAX_VALUE }
            .thenByDescending { it.item.eventTimestampMillis }
            .thenByDescending { it.post.likeCount + it.post.replyCount * 3 }
        val doubtful = if (query == null || valid.count { it.item.id in tiers } >= ENOUGH_RESULTS) {
            emptyList()
        } else {
            (ended + rejected.filter { InstantClassifier.isReadableChatter(it.post) }).filter { it.item.id in tiers }.sortedWith(order).take(MAX_DOUBTFUL)
        }
        return (valid + doubtful).sortedWith(order)
            .distinctBy { it.item.id }
            .distinctBy { it.item.dedupSignature.ifBlank { it.item.id } }
    }

    fun isCurrent(item: PromoItem, nowMillis: Long): Boolean = nowMillis <= staysUntil(item)

    /** Berapa hari lagi kartunya tampil di feed. */
    fun remainingDays(item: PromoItem, nowMillis: Long = System.currentTimeMillis()): Int {
        val left = (staysUntil(item) - nowMillis).coerceAtLeast(0L)
        return ((left + MallHuntConstants.MILLIS_PER_DAY - 1) / MallHuntConstants.MILLIS_PER_DAY).toInt()
    }

    /** Seminggu sejak terbit, atau sampai tanggal berakhirnya bila tertulis dan lebih lama. */
    private fun staysUntil(item: PromoItem): Long {
        val oneWeek = item.eventTimestampMillis + MallHuntConstants.FEED_MAX_AGE_MILLIS
        val end = MallHuntConstants.parseIsoDateToWibStartMillis(item.tanggalBerakhir)?.takeIf { item.cachedSection != "SOSIAL" } ?: return oneWeek
        return maxOf(oneWeek, minOf(end + MallHuntConstants.MILLIS_PER_DAY, item.eventTimestampMillis + VALID_MAX_AGE_MILLIS))
    }
}
