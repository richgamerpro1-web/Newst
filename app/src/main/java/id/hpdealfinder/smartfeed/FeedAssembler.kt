package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.SortMode
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.SmartCatalog
import id.hpdealfinder.discovery.VerificationStatus

/** Banyak item yang sudah dibuka oleh pagination pada satu sesi. Sesi lain mulai lagi dari satu halaman. */
data class RevealedPage(val sessionId: Int, val count: Int)

/** Satu layar feed yang diminta. */
data class FeedRequest(
    /** Kunci posisi gulir dan sesi, mis. "FOOD" atau "AI_NEWS". */
    val key: String,
    val category: FeedCategory,
    val sortMode: SortMode,
    /** Feed mulai lagi dari atas bila ini berubah: pencarian, filter, wilayah, preferensi, atau penyegaran. */
    val identity: Any,
    val regionId: String = "",
    val district: String? = null,
    val prefs: SmartFeedPrefs = SmartFeedPrefs(),
    val profile: InterestProfile = InterestProfile.EMPTY,
    val history: Map<String, ItemHistory> = emptyMap(),
    val revealed: RevealedPage? = null,
    /** Pengguna sudah menggulir pada sesi dengan id ini, jadi isinya tidak boleh bergeser lagi. */
    val touchedSessionId: Int = 0,
    /** Saat mencari: tingkat kecocokan per id, 0 = persis yang diminta. Kosong = tidak sedang mencari. */
    val searchTiers: Map<String, Int> = emptyMap()
)

data class FeedPage(
    /** Semua item yang lolos, sudah urut. */
    val items: List<PromoItem>,
    /** Yang sudah dibuka oleh pagination, selalu potongan awal [items]. */
    val visible: List<PromoItem>,
    val freshCount: Int,
    val sessionId: Int,
    /** Alasan peringkat untuk item yang tampil. */
    val reasons: Map<String, List<String>>
)

/**
 * Menyusun feed dari semua sumber: gabung, buang yang kembar, saring, beri peringkat, lalu potong per halaman.
 * Tidak tahu apa-apa tentang UI. Peringkat hanya dihitung ulang bila isinya atau minat pengguna berubah, bukan tiap
 * detak jam, supaya hemat CPU dan urutannya tidak bergeser sendiri.
 */
class FeedAssembler(val catalog: SmartCatalog) {
    private val features = FeatureCache(catalog.sources, catalog.malls)
    private val deduper = FeedDeduper { it.sourceId != null }
    private val engine = RecommendationEngine(catalog.ranking, catalog.regions, catalog.malls)
    private val slots = HashMap<String, Slot>()
    private var lastSessionId = 0

    val pageSize: Int get() = catalog.ranking.pageSize

    private class Slot {
        val session = FeedSession()
        var identity: Any? = null
        var id = 0
        var startedAtMillis = 0L
        var history: Map<String, ItemHistory> = emptyMap()
        var items: List<PromoItem>? = null
        var profile: InterestProfile? = null
        var searchTiers: Map<String, Int> = emptyMap()
        var ranked: List<String> = emptyList()
        var reasons: Map<String, List<String>> = emptyMap()
    }

    fun featuresOf(item: PromoItem): ItemFeatures = features.of(item)

    fun profileFrom(events: List<FeedEvent>, nowMillis: Long): InterestProfile = InterestProfile.from(events, catalog.ranking, nowMillis)

    /** Promo dan berita dalam satu daftar tanpa kembaran. Berita yang disimpan ikut ditandai tersimpan. */
    fun merge(feed: List<PromoItem>, news: List<PromoItem>, savedIds: Set<String>): List<PromoItem> =
        deduper.dedupe(feed + news.map { if (it.id in savedIds && !it.isSaved) it.copy(isSaved = true) else it })

    /** Buang yang disembunyikan, sudah berakhir, atau di luar jangkauan wilayah. Info AI tidak terikat wilayah. */
    fun eligible(
        items: List<PromoItem>,
        regionId: String,
        district: String?,
        prefs: SmartFeedPrefs,
        history: Map<String, ItemHistory>,
        nowMillis: Long
    ): List<PromoItem> {
        val scope = LocationScope(catalog.regions, catalog.malls, regionId, district, prefs)
        return items.filter { item ->
            history[item.id]?.hidden != true &&
                !(PromoVerifier.isDeal(item) && PromoVerifier.currentStatus(item, nowMillis) == VerificationStatus.EXPIRED) &&
                (item.cachedSection == "AI" || scope.includes(item))
        }
    }

    /** Isi satu kategori. Kategori yang dibisukan hanya hilang dari For You; filternya sendiri tetap bisa dibuka. */
    fun inCategory(items: List<PromoItem>, category: FeedCategory, muted: Set<FeedCategory> = emptySet()): List<PromoItem> = when {
        category != FeedCategory.FOR_YOU -> items.filter { category in features.of(it).labels.categories }
        muted.isEmpty() -> items
        else -> items.filter { item -> features.of(item).labels.categories.none { it in muted } }
    }

    /** [sorted] dipakai untuk urutan selain "Relevan" (terbaru, paling ramai, dan seterusnya). */
    @Synchronized
    fun arrange(
        request: FeedRequest,
        items: List<PromoItem>,
        nowMillis: Long,
        sorted: (List<PromoItem>) -> List<PromoItem>
    ): FeedPage {
        val slot = slots.getOrPut(request.key) { Slot() }
        if (slot.identity != request.identity) {
            slot.session.reset()
            slot.identity = request.identity
            slot.id = ++lastSessionId
            slot.startedAtMillis = nowMillis
            // Yang dilihat selama sesi ini baru dihitung pada sesi berikutnya, supaya feed tidak bergeser saat dibaca.
            slot.history = request.history
            slot.items = null
        }
        if (slot.items != items || slot.profile !== request.profile || slot.searchTiers != request.searchTiers) {
            rank(slot, request, items, nowMillis, sorted)
            slot.items = items
            slot.profile = request.profile
            slot.searchTiers = request.searchTiers
        }

        val revealed = request.revealed?.takeIf { it.sessionId == slot.id }?.count ?: pageSize
        // Saat baru dibuka, sumber selesai diambil satu per satu. Selama belum digulir, semuanya langsung ikut disusun.
        val settling = request.touchedSessionId != slot.id && nowMillis - slot.startedAtMillis < SETTLE_MILLIS
        val arrangement = slot.session.arrange(slot.ranked, locked = if (settling) 0 else revealed)
        val byId = items.associateBy { it.id }
        val ordered = arrangement.order.mapNotNull(byId::get)
        val visible = if (ordered.size > revealed) ordered.subList(0, revealed) else ordered
        return FeedPage(
            items = ordered,
            visible = visible,
            freshCount = arrangement.freshIds.size,
            sessionId = slot.id,
            reasons = if (slot.reasons.isEmpty()) emptyMap() else visible.mapNotNull { v -> slot.reasons[v.id]?.let { v.id to it } }.toMap()
        )
    }

    private fun rank(slot: Slot, request: FeedRequest, items: List<PromoItem>, nowMillis: Long, sorted: (List<PromoItem>) -> List<PromoItem>) {
        if (request.sortMode != SortMode.RECOMMENDED) {
            slot.ranked = sorted(items).map { it.id }
            slot.reasons = emptyMap()
            return
        }
        // Yang habis tetap ada (bisa ditandai tersedia lagi), tetapi selalu paling bawah.
        val (soldOut, open) = items.partition { PromoVerifier.currentStatus(it, nowMillis) == VerificationStatus.UNAVAILABLE }
        val context = FeedContext(request.regionId, request.district, request.prefs, request.profile, slot.history)
        val ranked = engine.rank(open, features::of, request.category, context, nowMillis)
        // Yang persis dicari selalu di atas yang cuma mirip; di dalam tiap tingkat urutannya tetap peringkat Relevan.
        slot.ranked = ranked.map { it.item.id }.sortedBy { request.searchTiers[it] ?: 0 } +
            soldOut.sortedByDescending { it.eventTimestampMillis }.map { it.id }
        slot.reasons = ranked.filter { it.reasons.isNotEmpty() }.associate { it.item.id to it.reasons }
    }

    private companion object {
        const val SETTLE_MILLIS = 90_000L
    }
}
