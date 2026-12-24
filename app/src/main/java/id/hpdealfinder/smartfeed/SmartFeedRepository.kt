package id.hpdealfinder.smartfeed

import android.content.Context
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.PromoDateParser
import id.hpdealfinder.data.local.ActivityDao
import id.hpdealfinder.data.local.ActivityDatabase
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.PromoDao
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.PromotionVerificationEntity
import id.hpdealfinder.data.local.RecommendationEventEntity
import id.hpdealfinder.data.local.VerificationDao
import id.hpdealfinder.data.local.toDomain
import id.hpdealfinder.data.local.toEntity
import id.hpdealfinder.discovery.OfficialFeedMapper
import id.hpdealfinder.discovery.PromoStore
import id.hpdealfinder.discovery.SmartCatalog
import id.hpdealfinder.intel.IntelArticle
import id.hpdealfinder.intel.IntelCategory
import id.hpdealfinder.intel.IntelCollector
import id.hpdealfinder.intel.IntelDao
import id.hpdealfinder.intel.IntelDatabase
import id.hpdealfinder.intel.SyncSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Data feed pintar: riwayat interaksi, konten tersembunyi, berita, dan promo dari situs resmi. */
class SmartFeedRepository(
    private val promoDao: PromoDao,
    private val verifications: VerificationDao,
    private val dao: ActivityDao,
    private val intelDao: IntelDao,
    private val catalog: suspend () -> SmartCatalog,
    private val collect: suspend (maxAgeMinutes: Int?) -> SyncSummary
) {
    constructor(context: Context) : this(
        promoDao = AppDatabase.getInstance(context).promoDao(),
        verifications = AppDatabase.getInstance(context).verificationDao(),
        dao = ActivityDatabase.getInstance(context).dao(),
        intelDao = IntelDatabase.getInstance(context).dao(),
        catalog = { SmartCatalog.get(context) },
        collect = { maxAge -> IntelCollector(context).syncDue("FEED", localOnly = true, maxAgeMinutes = maxAge) }
    )

    val store = PromoStore(promoDao, verifications, catalog)

    // ------------------------------------------------------------------ berita

    private val newsCache = HashMap<String, Pair<Int, PromoItem>>()

    /** Berita beberapa hari terakhir. Tidak disalin ke tabel promo kecuali pengguna menyimpannya. */
    fun observeNews(sinceMillis: Long): Flow<List<PromoItem>> =
        intelDao.observeLocal(IntelCategory.LOCAL_NEWS.name, sinceMillis, MAX_NEWS)
            .map(::toNews)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    private suspend fun toNews(articles: List<IntelArticle>): List<PromoItem> {
        val current = catalog()
        val news = articles.mapNotNull { article ->
            val stamp = article.titleOriginal.hashCode() * 31 + article.summaryOriginal.hashCode()
            newsCache[article.id]?.takeIf { it.first == stamp }?.let { return@mapNotNull it.second }
            val feed = current.sources.feed(article.sourceId) ?: return@mapNotNull null
            val item = current.annotator.annotate(
                OfficialFeedMapper.toItem(article, feed, null, null, article.updatedMillis), article.updatedMillis
            ).item
            newsCache[article.id] = stamp to item
            item
        }
        if (newsCache.size > MAX_NEWS * 2) newsCache.keys.retainAll(articles.mapTo(HashSet()) { it.id })
        return news
    }

    // ------------------------------------------------------------------ promo dari situs resmi

    @Volatile private var lastSyncMillis = 0L

    /**
     * Ambil RSS resmi yang jatuh tempo, lalu masukkan promonya ke feed. Tidak memakai lokasi sama sekali.
     * null = dilewati karena baru saja dijalankan kurang dari [minGapMillis] lalu. [maxAgeMinutes] memperpendek jadwal
     * saat pengguna sendiri yang meminta, tetapi jeda yang diminta server tetap dihormati.
     */
    suspend fun syncOfficialFeeds(maxAgeMinutes: Int? = null, minGapMillis: Long = 0L): SyncSummary? = syncLock.withLock {
        val now = System.currentTimeMillis()
        if (now - lastSyncMillis < minGapMillis) return null
        lastSyncMillis = now
        val summary = collect(maxAgeMinutes)
        importOfficialDeals()
        summary
    }

    /** Ambil lagi satu sumber resmi. false bila situsnya tidak menjawab, jadi hasil lama tidak boleh dianggap baru diperiksa. */
    suspend fun refreshSource(sourceId: String): Boolean {
        val startedAt = System.currentTimeMillis()
        syncOfficialFeeds(maxAgeMinutes = 1)
        val checkedAt = intelDao.allSources().firstOrNull { it.id == sourceId }?.lastSuccessMillis ?: 0L
        return checkedAt >= startedAt - MallHuntConstants.MILLIS_PER_MINUTE
    }

    suspend fun importOfficialDeals(nowMillis: Long = System.currentTimeMillis()) {
        val current = catalog()
        val articles = intelDao.localSeenSince(
            IntelCategory.LOCAL_DEALS.name, nowMillis - LOOKBACK_DAYS * MallHuntConstants.MILLIS_PER_DAY, MAX_DEALS
        )
        if (articles.isEmpty()) return
        val newestFetch = articles.groupBy { it.sourceId }.mapValues { (_, list) -> list.maxOf { it.updatedMillis } }
        val sourceChecked = intelDao.allSources().associate { it.id to it.lastSuccessMillis }
        val today = MallHuntConstants.currentWibDateIso(nowMillis)
        val cutoff = nowMillis - MallHuntConstants.FEED_MAX_AGE_MILLIS

        val mapped = articles.mapNotNull { article ->
            val feed = current.sources.feed(article.sourceId) ?: return@mapNotNull null
            // Feed yang tidak berubah (HTTP 304) tetap berarti promonya masih terlihat di sana.
            val stillListed = article.updatedMillis >= (newestFetch[article.sourceId] ?: 0L) - MallHuntConstants.MILLIS_PER_MINUTE
            val lastSeen = if (stillListed) maxOf(article.updatedMillis, sourceChecked[article.sourceId] ?: 0L) else article.updatedMillis
            val mall = current.malls[feed.mallId]
            OfficialFeedMapper.toItem(article, feed, mall, mall?.let { current.tenantsOf(it.id) }, lastSeen)
        }.filter { it.eventTimestampMillis >= cutoff || isRunning(it, today) }

        val stored = mapped.map { it.id }.chunked(400).flatMap { promoDao.getByIds(it) }.associate { it.id to it.toDomain() }
        val changed = mapped.mapNotNull { item ->
            val old = stored[item.id] ?: return@mapNotNull item
            if (old.lastCheckedAtMillis >= item.lastCheckedAtMillis && old.eventTimestampMillis == item.eventTimestampMillis) return@mapNotNull null
            item.copy(
                isSaved = old.isSaved,
                savedAtMillis = old.savedAtMillis,
                expiresAtMillis = old.expiresAtMillis,
                statusStok = old.statusStok,
                verification = old.verification
            )
        }
        changed.groupBy { it.lastCheckedAtMillis }.forEach { (checkedAt, group) -> store.save(group, nowMillis = checkedAt) }
    }

    private fun isRunning(item: PromoItem, today: String) =
        item.tanggalBerakhir != PromoDateParser.NOT_MENTIONED && item.tanggalBerakhir >= today

    // ------------------------------------------------------------------ interaksi

    fun observeHistory(): Flow<Map<String, ItemHistory>> = dao.observeStates().map { rows ->
        rows.associate { it.itemId to ItemHistory(it.seenCount, it.openedCount, it.hidden, it.reported) }
    }.flowOn(Dispatchers.Default)

    fun observeEvents(sinceMillis: Long): Flow<List<FeedEvent>> = dao.observeEvents(sinceMillis, MAX_EVENTS).map { rows ->
        rows.mapNotNull { row ->
            FeedEvent(
                itemId = row.itemId,
                action = FeedAction.fromCode(row.action) ?: return@mapNotNull null,
                category = FeedCategory.fromName(row.category),
                topics = row.topics.split(',').mapNotNullTo(LinkedHashSet(), DealTopic::fromName),
                sourceKey = row.sourceKey,
                atMillis = row.atMillis
            )
        }
    }.flowOn(Dispatchers.Default)

    suspend fun record(item: PromoItem, action: FeedAction, features: ItemFeatures, nowMillis: Long = System.currentTimeMillis()) {
        dao.insertEvent(
            RecommendationEventEntity(
                itemId = item.id,
                action = action.name,
                category = features.labels.primary.takeIf { it != FeedCategory.FOR_YOU }?.name.orEmpty(),
                topics = features.labels.topics.joinToString(",") { it.name },
                sourceKey = features.sourceKey,
                atMillis = nowMillis
            )
        )
        if (action == FeedAction.OPEN) dao.updateStates(listOf(item.id), nowMillis) { it.copy(openedCount = it.openedCount + 1) }
    }

    suspend fun markSeen(ids: Collection<String>, nowMillis: Long = System.currentTimeMillis()) {
        if (ids.isNotEmpty()) dao.updateStates(ids, nowMillis) { it.copy(seenCount = it.seenCount + 1) }
    }

    suspend fun setHidden(id: String, hidden: Boolean, nowMillis: Long = System.currentTimeMillis()) =
        dao.updateStates(listOf(id), nowMillis) { it.copy(hidden = hidden) }

    /** Laporan disimpan di HP saja: item turun peringkat dan tidak pernah dinotifikasikan. Tidak ada server penerima. */
    suspend fun report(id: String, reason: String, nowMillis: Long = System.currentTimeMillis()) =
        dao.updateStates(listOf(id), nowMillis) { it.copy(reported = true, reportReason = reason) }

    suspend fun resetLearning() {
        dao.clearEvents()
        dao.clearHistoryCounts()
    }

    suspend fun unhideAll(): Int = dao.unhideAll()

    fun observeVerifications(promoId: String): Flow<List<PromotionVerificationEntity>> = verifications.observe(promoId, 5)

    /** Berita yang disimpan harus punya baris di tabel promo supaya muncul di Tersimpan. */
    suspend fun ensureStored(item: PromoItem) {
        if (promoDao.getById(item.id) == null) promoDao.upsert(item.copy(isInFeed = false, isSaved = false).toEntity())
    }

    suspend fun cleanup(nowMillis: Long = System.currentTimeMillis()) {
        dao.deleteOldEvents(nowMillis - EVENTS_KEEP_DAYS * MallHuntConstants.MILLIS_PER_DAY)
        dao.deleteOldStates(nowMillis - STATES_KEEP_DAYS * MallHuntConstants.MILLIS_PER_DAY)
        verifications.deleteOld(nowMillis - STATES_KEEP_DAYS * MallHuntConstants.MILLIS_PER_DAY)
        dao.deleteOldNotifications(nowMillis - STATES_KEEP_DAYS * MallHuntConstants.MILLIS_PER_DAY)
    }

    companion object {
        /** Aplikasi dan pekerjaan latar tidak mengambil feed yang sama bersamaan. */
        private val syncLock = Mutex()

        const val NEWS_WINDOW_MILLIS = 3 * MallHuntConstants.MILLIS_PER_DAY
        const val EVENTS_KEEP_DAYS = 60L
        private const val STATES_KEEP_DAYS = 30L
        private const val LOOKBACK_DAYS = 45L
        private const val MAX_NEWS = 160
        private const val MAX_DEALS = 400
        private const val MAX_EVENTS = 1_000
    }
}
