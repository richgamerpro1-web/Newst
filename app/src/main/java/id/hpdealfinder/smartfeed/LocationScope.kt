package id.hpdealfinder.smartfeed

import id.hpdealfinder.data.local.PromoItem
import id.hpdealfinder.discovery.Mall
import id.hpdealfinder.discovery.MallDirectory
import id.hpdealfinder.location.RegionCatalog

/** Menentukan item mana yang masuk jangkauan wilayah terpilih. Dipakai feed dan notifikasi. */
class LocationScope(
    private val regions: RegionCatalog,
    private val malls: MallDirectory,
    private val homeRegionId: String,
    district: String?,
    private val prefs: SmartFeedPrefs
) {
    private val home = regions.centerOf(homeRegionId, district)
    private val distanceCache = HashMap<String, Double?>()

    val isActive: Boolean get() = homeRegionId.isNotEmpty() && prefs.radius.km != null

    fun includes(item: PromoItem): Boolean = when {
        !isActive -> true
        item.regionIds.isEmpty() -> prefs.showUnknownLocation
        else -> item.regionIds.any { reaches(it, item.mallId) }
    }

    fun includes(mall: Mall): Boolean = !isActive || reaches(mall.regionId, mall.id)

    /** Benar-benar di sekitar wilayah terpilih, bukan promo nasional dan bukan yang lokasinya tidak disebut. */
    fun isLocal(item: PromoItem): Boolean =
        homeRegionId.isNotEmpty() && item.regionIds.any { it != RegionCatalog.NATIONAL && reaches(it, item.mallId) }

    private fun reaches(regionId: String, mallId: String?): Boolean {
        if (regionId == RegionCatalog.NATIONAL) return true
        if (regions.isWithin(regionId, homeRegionId) || regions.isWithin(homeRegionId, regionId)) return true
        if (prefs.preferredRegionIds.any { regions.isWithin(regionId, it) }) return true
        val radius = prefs.radius.km ?: return true
        if (radius == 0.0) return false
        val km = distanceCache.getOrPut(mallId ?: regionId) {
            val target = malls[mallId]?.point ?: regions.centerOf(regionId)
            if (home != null && target != null) RegionCatalog.distanceKm(home, target) else null
        }
        return km != null && km <= radius
    }
}
