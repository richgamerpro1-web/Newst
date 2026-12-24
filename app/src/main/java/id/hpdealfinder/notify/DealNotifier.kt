package id.hpdealfinder.notify

import android.content.Context
import android.util.Log
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.ActivityDao
import id.hpdealfinder.data.local.ActivityDatabase
import id.hpdealfinder.data.local.AppDatabase
import id.hpdealfinder.data.local.NotificationHistoryEntity
import id.hpdealfinder.data.local.PromoDao
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.local.UserPrefs
import id.hpdealfinder.data.local.toDomain
import id.hpdealfinder.discovery.SmartCatalog
import id.hpdealfinder.location.ActiveRegion
import id.hpdealfinder.smartfeed.FeatureCache
import id.hpdealfinder.smartfeed.LocationScope
import id.hpdealfinder.smartfeed.SmartFeedRepository
import kotlinx.coroutines.flow.first

/**
 * Pemeriksaan promo untuk notifikasi, juga saat Newst ditutup. Wilayahnya selalu yang tersimpan (terakhir diketahui
 * atau pilihan manual): kelas ini tidak punya akses ke lokasi HP sama sekali.
 */
class DealNotifier(
    private val promoDao: PromoDao,
    private val activity: ActivityDao,
    private val catalog: suspend () -> SmartCatalog,
    private val news: suspend (sinceMillis: Long) -> List<PromoItem>,
    private val send: (items: List<PromoItem>, region: ActiveRegion) -> Boolean
) {
    constructor(context: Context, smartFeed: SmartFeedRepository) : this(
        promoDao = AppDatabase.getInstance(context).promoDao(),
        activity = ActivityDatabase.getInstance(context).dao(),
        catalog = { SmartCatalog.get(context) },
        news = { since -> smartFeed.observeNews(since).first() },
        send = { items, region -> PromoNotifier.notifyNewPromos(context, items, region) }
    )

    /** @return jumlah promo yang dikabarkan (0 = tidak ada yang pantas dikirim). */
    suspend fun run(prefs: UserPrefs, nowMillis: Long = System.currentTimeMillis()): Int {
        if (!prefs.notifyNewPromos || prefs.notifications.isQuiet(nowMillis)) return 0
        val current = catalog()
        val since = nowMillis - NotificationPolicy.MAX_AGE_MILLIS
        val candidates = promoDao.getRecent(since, MAX_CANDIDATES).map { it.toDomain() } +
            if (prefs.notifications.news) news(since) else emptyList()
        if (candidates.isEmpty()) return 0

        val history = activity.notificationsSince(nowMillis - HISTORY_MILLIS)
        val hidden = candidates.map { it.id }.chunked(400).flatMap { activity.statesOf(it) }
            .filter { it.hidden || it.reported }.mapTo(HashSet()) { it.itemId }
        val features = FeatureCache(current.sources, current.malls)
        val picked = NotificationPolicy.select(
            candidates = candidates,
            labelsOf = { features.of(it).labels },
            prefs = prefs.notifications,
            scope = LocationScope(current.regions, current.malls, prefs.location.regionId, prefs.location.district, prefs.smartFeed),
            mutedCategories = prefs.smartFeed.mutedCategories,
            hiddenIds = hidden,
            history = history.map { SentNotification(it.key, it.sentAtMillis) },
            nowMillis = nowMillis
        )
        if (picked.isEmpty()) return 0
        // Aplikasi tertutup, jadi wilayahnya paling banyak "terakhir diketahui", tidak pernah "posisi sekarang".
        val region = ActiveRegion.of(prefs.location, current.regions, detectedThisSession = false)
        if (!send(picked, region)) return 0
        activity.insertNotifications(
            picked.map { NotificationHistoryEntity(NotificationPolicy.keyOf(it), it.id, TYPE_NEW, nowMillis) }
        )
        Log.i(TAG, "${picked.size} promo dikabarkan untuk wilayah ${region.regionId.ifEmpty { "semua" }}")
        return picked.size
    }

    companion object {
        const val TYPE_NEW = "BARU"
        private const val TAG = "DealNotifier"
        private const val MAX_CANDIDATES = 300
        private const val HISTORY_MILLIS = 30 * MallHuntConstants.MILLIS_PER_DAY
    }
}
