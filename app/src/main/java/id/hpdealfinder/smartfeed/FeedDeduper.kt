package id.hpdealfinder.smartfeed

import id.hpdealfinder.core.TextCore
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.intel.UrlCanon

/**
 * Membuang konten kembar lintas sumber: tautan sama, sidik teks sama, atau judul dan isi hampir sama.
 * Yang dipertahankan adalah yang tersimpan, lalu yang dari sumber resmi, lalu yang paling ramai.
 */
class FeedDeduper(private val isOfficial: (PromoItem) -> Boolean) {
    private var lastKey: List<Long> = emptyList()
    private var lastDropped: Set<String> = emptySet()
    private val tokenCache = HashMap<String, Pair<Long, Set<String>>>()

    /** Hasilnya diingat: selama isi feed tidak berubah, pemanggilan berikutnya hanya menyaring. */
    @Synchronized
    fun dedupe(items: List<PromoItem>): List<PromoItem> {
        val key = items.map { it.id.hashCode() * 31L + it.updatedAtMillis }.sorted()
        if (key != lastKey) {
            lastDropped = findDuplicates(items)
            lastKey = key
            if (tokenCache.size > items.size * 2 + 200) tokenCache.keys.retainAll(items.mapTo(HashSet()) { it.id })
        }
        return if (lastDropped.isEmpty()) items else items.filterNot { it.id in lastDropped }
    }

    private fun findDuplicates(items: List<PromoItem>): Set<String> {
        val ordered = items.sortedWith(
            compareByDescending<PromoItem> { it.isSaved }.thenByDescending(isOfficial)
                .thenByDescending { it.likeCount + it.replyCount * 3 + it.repostCount * 2 }.thenBy { it.eventTimestampMillis }.thenBy { it.id }
        )
        val dropped = HashSet<String>()
        val seenIds = HashSet<String>()
        val seenUrls = HashSet<String>()
        val seenSignatures = HashSet<String>()
        val kept = ArrayList<Pair<PromoItem, Set<String>>>()
        val keptByToken = HashMap<String, MutableList<Int>>()
        for (item in ordered) {
            if (!seenIds.add(item.id)) continue
            val urls = item.sourceLinks.map { UrlCanon.canonical(it.url) }.filter { it.isNotBlank() }
            val tokens = tokensOf(item)
            val isDuplicate = urls.any { it in seenUrls } ||
                (item.dedupSignature.isNotBlank() && item.dedupSignature in seenSignatures) ||
                hasNearTwin(item, tokens, kept, keptByToken)
            if (isDuplicate) {
                dropped.add(item.id)
                continue
            }
            seenUrls.addAll(urls)
            if (item.dedupSignature.isNotBlank()) seenSignatures.add(item.dedupSignature)
            tokens.forEach { keptByToken.getOrPut(it) { ArrayList() }.add(kept.size) }
            kept.add(item to tokens)
        }
        return dropped
    }

    private fun hasNearTwin(
        item: PromoItem,
        tokens: Set<String>,
        kept: List<Pair<PromoItem, Set<String>>>,
        keptByToken: Map<String, List<Int>>
    ): Boolean {
        if (tokens.size < MIN_TOKENS) return false
        val shared = HashMap<Int, Int>()
        for (token in tokens) {
            val hits = keptByToken[token] ?: continue
            // Kata yang ada di mana-mana ("promo") tidak membantu dan hanya memperlambat.
            if (hits.size > COMMON_TOKEN) continue
            hits.forEach { shared.merge(it, 1, Int::plus) }
        }
        return shared.any { (index, _) ->
            val (other, otherTokens) = kept[index]
            otherTokens.size >= MIN_TOKENS && sameDealPossible(item, other) && jaccard(tokens, otherTokens) >= SIMILARITY
        }
    }

    /** Promo yang teksnya mirip tetapi mall atau tanggalnya berbeda adalah promo yang berbeda. */
    private fun sameDealPossible(a: PromoItem, b: PromoItem): Boolean =
        (a.mallId == null || b.mallId == null || a.mallId == b.mallId) &&
            (a.regionIds.isEmpty() || b.regionIds.isEmpty() || a.regionIds.any { it in b.regionIds }) &&
            PromoVerifier.isDeal(a) == PromoVerifier.isDeal(b)

    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        val common = a.count { it in b }
        return common.toDouble() / (a.size + b.size - common)
    }

    private fun tokensOf(item: PromoItem): Set<String> {
        tokenCache[item.id]?.takeIf { it.first == item.updatedAtMillis }?.let { return it.second }
        return TextCore.normalizeTokens("${item.namaEvent} ${item.ringkasan}").also { tokenCache[item.id] = item.updatedAtMillis to it }
    }

    private companion object {
        const val MIN_TOKENS = 6
        const val COMMON_TOKEN = 60
        const val SIMILARITY = 0.72
    }
}
