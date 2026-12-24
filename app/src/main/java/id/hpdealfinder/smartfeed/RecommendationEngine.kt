package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.MallDirectory
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.SourceMatch
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.location.GeoPoint
import id.hpdealfinder.location.RegionCatalog
import kotlin.math.ln
import kotlin.math.pow

/** Yang tersimpan di HP tentang satu item: pernah tampil, dibuka, atau disembunyikan. */
data class ItemHistory(
    val seenCount: Int = 0,
    val openedCount: Int = 0,
    val hidden: Boolean = false,
    val reported: Boolean = false
)

/** Semua yang diketahui mesin tentang pengguna saat menyusun feed. Tidak ada koordinat, hanya kode wilayah. */
data class FeedContext(
    val regionId: String = "",
    val district: String? = null,
    val prefs: SmartFeedPrefs = SmartFeedPrefs(),
    val profile: InterestProfile = InterestProfile.EMPTY,
    val history: Map<String, ItemHistory> = emptyMap()
)

/** Ciri item yang mahal dihitung (pencocokan teks). Disimpan di [FeatureCache] dan hanya dihitung ulang bila item berubah. */
data class ItemFeatures(
    val labels: ContentLabels,
    val source: SourceMatch?,
    val sourceKey: String,
    /** Popularitas publik (suka, balasan, repost) atau null bila sumbernya memang tidak punya angka itu. */
    val publicEngagement: Int?
)

/** Nilai tiap faktor 0..1. null = datanya tidak ada, jadi faktornya tidak ikut dihitung. */
data class RankingSignals(
    val location: Float?,
    val freshness: Float,
    val interest: Float?,
    val quality: Float,
    val popularity: Float?,
    val category: Float?,
    val validity: Float?,
    val engagement: Float?
)

data class RankedItem(val item: PromoItem, val score: Float, val signals: RankingSignals, val reasons: List<String>)

/**
 * Mesin peringkat feed. Kotlin murni tanpa UI, tanpa jaringan, tanpa AI: skor = rata-rata berbobot faktor yang
 * datanya ada, dikali pengurang untuk yang sudah pernah dilihat. Alasan tiap item bisa ditampilkan apa adanya.
 */
class RecommendationEngine(
    private val config: RankingConfig,
    private val regions: RegionCatalog,
    private val malls: MallDirectory
) {

    fun rank(
        items: List<PromoItem>,
        features: (PromoItem) -> ItemFeatures,
        category: FeedCategory,
        context: FeedContext,
        nowMillis: Long
    ): List<RankedItem> {
        val weights = context.prefs.emphasis.adjust(config.weights)
        val popularityCeiling = popularityCeiling(items, features)
        val userPoint = regions.centerOf(context.regionId, context.district)
        val scored = items.map { item -> score(item, features(item), category, context, weights, popularityCeiling, userPoint, nowMillis) }
            .sortedWith(compareByDescending<RankedItem> { it.score }.thenByDescending { it.item.eventTimestampMillis }.thenBy { it.item.id })
        return diversify(scored, features, category)
    }

    private fun score(
        item: PromoItem,
        f: ItemFeatures,
        category: FeedCategory,
        context: FeedContext,
        weights: RankingWeights,
        popularityCeiling: Float,
        userPoint: GeoPoint?,
        now: Long
    ): RankedItem {
        val status = PromoVerifier.currentStatus(item, now)
        val isDeal = PromoVerifier.isDeal(item)
        val history = context.history[item.id]
        val signals = RankingSignals(
            location = locationScore(item, context, userPoint),
            freshness = freshness(item, f, isDeal, status, now),
            interest = interest(f.labels, context),
            quality = quality(item, f, status, history),
            popularity = f.publicEngagement?.let { (ln(1f + it) / popularityCeiling).coerceIn(0f, 1f) },
            category = categoryMatch(f.labels, category),
            validity = if (isDeal) validity(item, status, now) else null,
            engagement = context.profile.affinityTo(f.sourceKey)
        )
        var score = weightedAverage(signals, weights)
        if (history != null) score *= historyPenalty(history)
        if (item.isSaved) score *= config.savedPenalty
        return RankedItem(item, score, signals, reasons(item, f, signals, status, context, now))
    }

    private fun weightedAverage(s: RankingSignals, w: RankingWeights): Float {
        var sum = s.freshness * w.freshness + s.quality * w.quality
        var total = w.freshness + w.quality
        fun add(value: Float?, weight: Float) {
            if (value == null) return
            sum += value * weight
            total += weight
        }
        add(s.location, w.location)
        add(s.interest, w.interest)
        add(s.popularity, w.popularity)
        add(s.category, w.category)
        add(s.validity, w.validity)
        add(s.engagement, w.engagement)
        return if (total <= 0f) 0f else sum / total
    }

    // ------------------------------------------------------------------ faktor

    /** null bila pengguna belum memilih wilayah. Lokasi yang tidak disebut dinilai rendah, tidak dianggap dekat. */
    internal fun locationScore(item: PromoItem, context: FeedContext, userPoint: GeoPoint? = regions.centerOf(context.regionId, context.district)): Float? {
        val home = context.regionId
        if (home.isEmpty()) return null
        if (item.regionIds.isEmpty()) return 0.30f
        val mall = malls[item.mallId]
        return item.regionIds.maxOf { regionId -> regionScore(regionId, home, context, userPoint, mall?.district, mall?.point) }
    }

    private fun regionScore(
        regionId: String,
        home: String,
        context: FeedContext,
        userPoint: GeoPoint?,
        mallDistrict: String?,
        mallPoint: GeoPoint?
    ): Float {
        if (regionId == RegionCatalog.NATIONAL) return 0.60f
        if (regionId == home) return if (mallDistrict != null && mallDistrict == context.district) 1f else 0.95f
        if (regions.isWithin(regionId, home)) return 0.95f
        if (regionId in context.prefs.preferredRegionIds) return 0.85f
        val point = mallPoint ?: regions.centerOf(regionId)
        val km = if (userPoint != null && point != null) RegionCatalog.distanceKm(userPoint, point) else null
        val radius = context.prefs.radius.km
        return when {
            // "Jakarta" untuk pengguna di Jakarta Selatan: kotanya benar, letak pastinya tidak disebut.
            regions.isWithin(home, regionId) -> 0.70f
            km == null -> 0.05f
            radius == null -> (0.75f - (km / 100.0).toFloat()).coerceIn(0.10f, 0.75f)
            km <= radius -> (0.90f - 0.45f * (km / radius).toFloat())
            else -> 0.05f
        }
    }

    private fun freshness(item: PromoItem, f: ItemFeatures, isDeal: Boolean, status: VerificationStatus, now: Long): Float {
        val hours = (now - item.eventTimestampMillis).coerceAtLeast(0L).toDouble() / MallHuntConstants.MILLIS_PER_HOUR
        val halfLife = when {
            f.labels.primary == FeedCategory.NEWS -> config.newsHalfLifeHours
            item.kategori == KategoriPromo.EVENT -> config.eventHalfLifeHours
            else -> config.dealHalfLifeHours
        }
        val value = 0.5.pow(hours / halfLife).toFloat()
        val stillRunning = isDeal && status == VerificationStatus.VERIFIED && (PromoDateParser.daysUntil(item.tanggalBerakhir, now) ?: -1) >= 0
        return if (stillRunning) maxOf(value, config.activeDealFreshnessFloor) else value
    }

    /** Pilihan pengguna langsung berlaku; hasil belajar ikut hanya bila datanya cukup. */
    private fun interest(labels: ContentLabels, context: FeedContext): Float? {
        val prefs = context.prefs
        val chosen = labels.categories.any { it in prefs.preferredCategories } || labels.topics.any { it in prefs.preferredTopics }
        val hasChoice = prefs.preferredCategories.isNotEmpty() || prefs.preferredTopics.isNotEmpty()
        val learned = if (prefs.learnFromActivity) context.profile.interestIn(labels) else null
        return when {
            chosen -> maxOf(0.95f, learned ?: 0f)
            learned != null -> if (hasChoice) learned * 0.8f else learned
            hasChoice -> 0.25f
            else -> null
        }
    }

    private fun quality(item: PromoItem, f: ItemFeatures, status: VerificationStatus, history: ItemHistory?): Float = when {
        history?.reported == true -> 0.05f
        status == VerificationStatus.VERIFIED -> 1f
        f.labels.primary == FeedCategory.NEWS -> 0.80f
        f.source?.official == true -> 0.90f
        item.isAuthorVerified -> 0.65f
        f.source?.isCurator == true -> 0.55f
        f.labels.categories.isEmpty() -> 0.25f
        else -> 0.40f
    }

    private fun categoryMatch(labels: ContentLabels, category: FeedCategory): Float? = when {
        category == FeedCategory.FOR_YOU -> null
        labels.primary == category -> 1f
        category in labels.categories -> 0.70f
        else -> 0f
    }

    private fun validity(item: PromoItem, status: VerificationStatus, now: Long): Float {
        val daysLeft = PromoDateParser.daysUntil(item.tanggalBerakhir, now)
        return when {
            !status.isActive -> 0f
            daysLeft == null -> 0.45f
            daysLeft in 0..2 -> 1f
            else -> 0.90f
        }
    }

    private fun historyPenalty(history: ItemHistory): Float {
        var penalty = 1f
        if (history.seenCount > 0) penalty *= config.seenPenalty.pow(history.seenCount).coerceAtLeast(config.seenPenaltyFloor)
        if (history.openedCount > 0) penalty *= config.openedPenalty
        return penalty
    }

    /** Persentil ke-95, supaya satu postingan viral tidak membuat yang lain terlihat tidak populer. */
    private fun popularityCeiling(items: List<PromoItem>, features: (PromoItem) -> ItemFeatures): Float {
        val counts = items.mapNotNull { features(it).publicEngagement }.sorted()
        if (counts.isEmpty()) return 1f
        return ln(1f + counts[((counts.size - 1) * 0.95).toInt()]).coerceAtLeast(ln(21f))
    }

    // ------------------------------------------------------------------ keragaman

    /**
     * Mengambil yang skornya tertinggi, tetapi melewati item bila sumber atau jenisnya baru saja muncul berturut-turut.
     * Hanya mengintip [RankingConfig.diversityLookahead] item ke depan supaya tetap ringan untuk feed panjang.
     */
    private fun diversify(sorted: List<RankedItem>, features: (PromoItem) -> ItemFeatures, category: FeedCategory): List<RankedItem> {
        if (sorted.size < 3) return sorted
        val remaining = ArrayList(sorted)
        val out = ArrayList<RankedItem>(sorted.size)
        var head = 0
        val window = ArrayDeque<RankedItem>()
        val limitCategory = category == FeedCategory.FOR_YOU
        while (window.isNotEmpty() || head < remaining.size) {
            while (window.size < config.diversityLookahead && head < remaining.size) window.addLast(remaining[head++])
            fun repeats(limit: Int, same: (ItemFeatures) -> Boolean): Boolean =
                out.size >= limit && out.subList(out.size - limit, out.size).all { same(features(it.item)) }
            // Bila tidak ada yang memenuhi keduanya (mis. semua isinya promo), sumber yang berbeda tetap diutamakan.
            var pick = -1
            var otherSource = -1
            for (i in window.indices) {
                val f = features(window[i].item)
                if (repeats(config.maxSameSourceInRow) { it.sourceKey == f.sourceKey }) continue
                if (otherSource < 0) otherSource = i
                if (limitCategory && repeats(config.maxSameCategoryInRow) { it.labels.primary == f.labels.primary }) continue
                pick = i
                break
            }
            out.add(window.removeAt(if (pick >= 0) pick else otherSource.coerceAtLeast(0)))
        }
        return out
    }

    // ------------------------------------------------------------------ alasan

    /** Alasan yang bisa dibuktikan dari datanya, paling banyak tiga. */
    private fun reasons(
        item: PromoItem,
        f: ItemFeatures,
        s: RankingSignals,
        status: VerificationStatus,
        context: FeedContext,
        now: Long
    ): List<String> = buildList {
        if (status == VerificationStatus.VERIFIED && PromoVerifier.isDeal(item)) add("Sumber resmi")
        if (s.location != null && s.location >= 0.45f && item.regionIds.isNotEmpty()) {
            val nearest = item.regionIds.firstOrNull { regions.isWithin(it, context.regionId) || regions.isWithin(context.regionId, it) }
                ?: item.regionIds.first()
            add(if (nearest == RegionCatalog.NATIONAL) "Berlaku nasional atau online" else "Di ${regions.nameOf(nearest)}")
        }
        val daysLeft = PromoDateParser.daysUntil(item.tanggalBerakhir, now)
        if (PromoVerifier.isDeal(item) && daysLeft != null && daysLeft in 0..3) {
            add(if (daysLeft == 0) "Berakhir hari ini" else "Berakhir $daysLeft hari lagi")
        }
        val prefs = context.prefs
        val chosen = f.labels.categories.firstOrNull { it in prefs.preferredCategories }?.label
            ?: f.labels.topics.firstOrNull { it in prefs.preferredTopics }?.label
        when {
            chosen != null -> add("Pilihanmu: $chosen")
            (s.interest ?: 0f) > 0.65f -> add("Mirip yang sering kamu buka")
        }
        if ((s.popularity ?: 0f) > 0.75f) add("Ramai di Threads")
        if (now - item.eventTimestampMillis in 0..FRESH_MS) add("Baru muncul")
    }.take(3)

    private companion object {
        const val FRESH_MS = 3 * MallHuntConstants.MILLIS_PER_HOUR
    }
}
