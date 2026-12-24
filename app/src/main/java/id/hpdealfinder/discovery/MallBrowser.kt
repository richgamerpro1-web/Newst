package id.hpdealfinder.discovery

import id.hpdealfinder.data.KategoriPromo
import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.location.RegionCatalog
import id.hpdealfinder.smartfeed.ContentClassifier
import id.hpdealfinder.smartfeed.FeedCategory
import id.hpdealfinder.smartfeed.LocationScope
import id.hpdealfinder.smartfeed.SmartFeedPrefs
import java.util.Locale

data class MallSummary(val mall: Mall, val regionName: String, val offerCount: Int)

enum class MallSection(val label: String) {
    PROMOS("Promo"),
    FOOD("Makan"),
    FREEBIES("Gratis"),
    GIVEAWAYS("Giveaway"),
    EVENTS("Acara & kabar"),
    TENANTS("Tenant")
}

/** Isi halaman mall: mall mana yang terjangkau, dan promo apa yang masih berlaku di sana. */
object MallBrowser {

    /** Promo dan kabar yang masih berlaku, per id mall, yang terbaru dulu. */
    fun offersByMall(items: List<PromoItem>, hidden: Set<String>, nowMillis: Long): Map<String, List<PromoItem>> =
        items.filter { it.mallId != null && it.id !in hidden && (!PromoVerifier.isDeal(it) || PromoVerifier.currentStatus(it, nowMillis).isActive) }
            .sortedByDescending { it.eventTimestampMillis }
            .groupBy { it.mallId!! }

    /** Mall dalam jangkauan wilayah terpilih. Tanpa wilayah: semuanya. Yang punya promo didahulukan, lalu yang di wilayah itu. */
    fun inReach(catalog: SmartCatalog, regionId: String, district: String?, prefs: SmartFeedPrefs, offerCounts: Map<String, Int>): List<MallSummary> {
        val scope = LocationScope(catalog.regions, catalog.malls, regionId, district, prefs)
        val home = catalog.regions.centerOf(regionId, district)
        return catalog.malls.malls.filter(scope::includes)
            .sortedWith(
                compareByDescending<Mall> { (offerCounts[it.id] ?: 0) > 0 }
                    .thenByDescending { regionId.isNotEmpty() && catalog.regions.isWithin(it.regionId, regionId) }
                    // Halaman mall yang datanya dari situs resmi lebih berguna daripada yang hanya punya titik peta.
                    .thenByDescending { it.isAddressOfficial }
                    .thenBy { if (home == null) 0.0 else RegionCatalog.distanceKm(home, it.point) }
            )
            .map { summaryOf(catalog, it, offerCounts) }
    }

    /** Mall di kelompok wilayah yang sama dengan [homeRegionId] (Jakarta, Badung, ...) ditulis lebih dulu. */
    fun search(catalog: SmartCatalog, query: String, homeRegionId: String, offerCounts: Map<String, Int>): List<MallSummary> {
        val wanted = query.trim().lowercase(Locale.ROOT)
        val homeGroup = catalog.regions[homeRegionId]?.group
        return catalog.malls.malls
            .filter { mall ->
                wanted.isEmpty() || (mall.aliases + mall.name + catalog.regions.nameOf(mall.regionId) + mall.district).any { wanted in it.lowercase(Locale.ROOT) }
            }
            .sortedByDescending { homeGroup != null && catalog.regions[it.regionId]?.group == homeGroup }
            .map { summaryOf(catalog, it, offerCounts) }
    }

    private fun summaryOf(catalog: SmartCatalog, mall: Mall, offerCounts: Map<String, Int>) =
        MallSummary(mall, catalog.regions.nameOf(mall.regionId), offerCounts[mall.id] ?: 0)

    /** Satu promo bisa masuk beberapa bagian, mis. giveaway kopi = Makan dan Giveaway. */
    fun sectionsOf(item: PromoItem): Set<MallSection> {
        if (!PromoVerifier.isDeal(item)) return setOf(MallSection.EVENTS)
        val categories = ContentClassifier.classify(item).categories
        return buildSet {
            if (item.kategori == KategoriPromo.EVENT) add(MallSection.EVENTS)
            if (FeedCategory.FOOD in categories) add(MallSection.FOOD)
            if (FeedCategory.FREEBIES in categories) add(MallSection.FREEBIES)
            if (FeedCategory.GIVEAWAYS in categories) add(MallSection.GIVEAWAYS)
            if (item.kategori != KategoriPromo.EVENT || FeedCategory.PROMOTIONS in categories || FeedCategory.VOUCHERS in categories) add(MallSection.PROMOS)
        }
    }
}
