package id.hpdealfinder.notify

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.MallHuntConstants
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.data.scraper.NewsFeed
import id.hpdealfinder.discovery.PromoVerifier
import id.hpdealfinder.discovery.VerificationStatus
import id.hpdealfinder.smartfeed.ContentLabels
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.smartfeed.LocationScope
import kotlinx.serialization.Serializable
import java.util.Calendar

/** Pengaturan notifikasi per jenis. Saklar utamanya tetap `notifyNewPromos` yang sudah ada. */
@Serializable
data class NotificationPrefs(
    val news: Boolean = false,
    val shopping: Boolean = true,
    val food: Boolean = true,
    val freebies: Boolean = true,
    val giveaways: Boolean = true,
    val mall: Boolean = true,
    val flashSales: Boolean = true,
    /** Hanya promo berstatus VERIFIED. */
    val verifiedOnly: Boolean = true,
    val quietHours: Boolean = true,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val maxPerDay: Int = 4
) {
    fun allows(category: FeedCategory): Boolean = when (category) {
        FeedCategory.NEWS -> news
        FeedCategory.SHOPPING, FeedCategory.PROMOTIONS, FeedCategory.VOUCHERS -> shopping
        FeedCategory.FOOD -> food
        FeedCategory.FREEBIES -> freebies
        FeedCategory.GIVEAWAYS -> giveaways
        FeedCategory.MALL -> mall
        FeedCategory.FLASH_SALES -> flashSales
        FeedCategory.FOR_YOU -> false
    }

    fun isQuiet(nowMillis: Long): Boolean {
        if (!quietHours || quietStartHour == quietEndHour) return false
        val hour = Calendar.getInstance(MallHuntConstants.WIB_TIME_ZONE).apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return if (quietStartHour < quietEndHour) hour in quietStartHour until quietEndHour
        else hour >= quietStartHour || hour < quietEndHour
    }

    /** Jarak minimum antarnotifikasi, supaya jatah sehari tidak habis dalam beberapa jam. */
    val minGapMillis: Long get() = 12 * MallHuntConstants.MILLIS_PER_HOUR / maxPerDay.coerceAtLeast(1)

    companion object {
        val DAILY_LIMITS = listOf(1, 2, 4, 8)
    }
}

/** Satu promo yang pernah dikabarkan. Promo dalam satu notifikasi punya waktu kirim yang sama. */
data class SentNotification(val key: String, val sentAtMillis: Long)

/**
 * Memutuskan promo mana yang boleh jadi notifikasi. Murni: hanya memakai data yang sudah ada di HP dan kode wilayah
 * tersimpan, jadi tidak pernah menyalakan GPS.
 */
object NotificationPolicy {
    /** Promo yang terbit lebih lama dari ini bukan kabar baru lagi. */
    const val MAX_AGE_MILLIS = 48 * MallHuntConstants.MILLIS_PER_HOUR

    fun keyOf(item: PromoItem): String = "baru:" + item.dedupSignature.ifBlank { item.id }

    /** Batas harian dan jarak minimum sudah tercapai? Dihitung per notifikasi, bukan per promo di dalamnya. */
    fun isRateLimited(prefs: NotificationPrefs, history: List<SentNotification>, nowMillis: Long): Boolean {
        val dayStart = MallHuntConstants.parseIsoDateToWibStartMillis(MallHuntConstants.currentWibDateIso(nowMillis)) ?: 0L
        val sentToday = history.filter { it.sentAtMillis >= dayStart }.distinctBy { it.sentAtMillis }.size
        val last = history.maxOfOrNull { it.sentAtMillis } ?: 0L
        return sentToday >= prefs.maxPerDay || nowMillis - last < prefs.minGapMillis
    }

    /**
     * Semua promo yang layak digabung dalam satu notifikasi, sudah diurutkan. Kosong bila sedang jam tenang,
     * jatahnya habis, atau tidak ada yang baru. [history] = yang pernah dikirim.
     */
    fun select(
        candidates: List<PromoItem>,
        labelsOf: (PromoItem) -> ContentLabels,
        prefs: NotificationPrefs,
        scope: LocationScope,
        mutedCategories: Set<FeedCategory>,
        hiddenIds: Set<String>,
        history: List<SentNotification>,
        nowMillis: Long
    ): List<PromoItem> {
        if (prefs.isQuiet(nowMillis) || isRateLimited(prefs, history, nowMillis)) return emptyList()
        val sentKeys = history.mapTo(HashSet()) { it.key }
        return candidates.asSequence()
            // Jam server bisa sedikit di depan jam HP, jadi waktu "masa depan" tidak ditolak.
            .filter { nowMillis - it.eventTimestampMillis <= MAX_AGE_MILLIS }
            .filter { it.id !in hiddenIds && !it.isSaved && keyOf(it) !in sentKeys }
            .filter { isAllowed(it, labelsOf(it), prefs, mutedCategories, nowMillis) }
            .filter { it.kategori == KategoriPromo.BERITA || isInReach(it, scope) }
            .distinctBy(::keyOf)
            .sortedWith(
                compareByDescending<PromoItem> { PromoVerifier.currentStatus(it, nowMillis) == VerificationStatus.VERIFIED }
                    .thenByDescending(scope::isLocal)
                    .thenByDescending { it.eventTimestampMillis }
            )
            .toList()
    }

    private fun isAllowed(
        item: PromoItem,
        labels: ContentLabels,
        prefs: NotificationPrefs,
        muted: Set<FeedCategory>,
        nowMillis: Long
    ): Boolean {
        if (labels.categories.isEmpty() || labels.categories.any { it in muted }) return false
        if (labels.categories.none(prefs::allows)) return false
        // Judul berita tentang promo bukan promonya sendiri, jadi hanya ikut izin notifikasi berita.
        if (item.sourceChannel == NewsFeed.CHANNEL) return prefs.news
        if (labels.primary == FeedCategory.NEWS) return true
        val status = PromoVerifier.currentStatus(item, nowMillis)
        return if (prefs.verifiedOnly) status == VerificationStatus.VERIFIED else status.isActive
    }

    /** Dengan wilayah terpilih, promo yang lokasinya tidak jelas tidak dikirim: notifikasi harus bisa dipakai. */
    private fun isInReach(item: PromoItem, scope: LocationScope): Boolean =
        !scope.isActive || (item.regionIds.isNotEmpty() && scope.includes(item))
}
