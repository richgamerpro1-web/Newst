package id.hpdealfinder.location

import id.hpdealfinder.data.MallHuntConstants
import kotlinx.serialization.Serializable

enum class LocationMode(val label: String) {
    OFF("Semua wilayah"),
    AUTO("Otomatis"),
    LAST_KNOWN("Terakhir diketahui"),
    MANUAL("Pilih sendiri")
}

/**
 * Yang disimpan di HP tentang lokasi: hanya kode wilayah dan waktu deteksinya. Koordinat GPS tidak pernah
 * disimpan atau dikirim ke mana pun.
 */
@Serializable
data class SavedLocation(
    val mode: LocationMode = LocationMode.OFF,
    val manualRegionId: String = "",
    val detectedRegionId: String = "",
    val detectedDistrict: String? = null,
    val detectedAtMillis: Long = 0L,
    val detectedApproximate: Boolean = false
) {
    /** Wilayah yang dipakai rekomendasi dan notifikasi. Kosong = tanpa wilayah. */
    val regionId: String
        get() = when (mode) {
            LocationMode.OFF -> ""
            LocationMode.MANUAL -> manualRegionId
            LocationMode.AUTO, LocationMode.LAST_KNOWN -> detectedRegionId
        }

    val district: String? get() = detectedDistrict.takeIf { mode == LocationMode.AUTO || mode == LocationMode.LAST_KNOWN }

    fun withDetected(region: ResolvedRegion, nowMillis: Long): SavedLocation = copy(
        detectedRegionId = region.regionId,
        detectedDistrict = region.district,
        detectedApproximate = region.approximate,
        detectedAtMillis = nowMillis
    )

    companion object {
        /** Filter kota lama yang sudah dipilih pengguna tetap berlaku sebagai pilihan manual. */
        fun fromLegacyCity(city: String): SavedLocation {
            val regionId = LEGACY_CITY_REGIONS[city] ?: return SavedLocation()
            return SavedLocation(mode = LocationMode.MANUAL, manualRegionId = regionId)
        }

        private val LEGACY_CITY_REGIONS: Map<String, String> = MallHuntConstants.CITY_FILTERS
            .filterNot { it == ALL_CITIES }
            .associateWith { it.substringBefore(' ').lowercase() }

        const val ALL_CITIES = "Semua Kota"
    }
}

/** Dari mana wilayah aktif berasal. Dipakai supaya UI tidak pernah mengaku tahu posisi pengguna sekarang. */
enum class RegionOrigin { NONE, CURRENT, LAST_KNOWN, MANUAL }

data class ActiveRegion(
    val regionId: String = "",
    val name: String = "Semua wilayah",
    val district: String? = null,
    val origin: RegionOrigin = RegionOrigin.NONE,
    val detectedAtMillis: Long = 0L,
    val approximate: Boolean = false
) {
    val isSet: Boolean get() = regionId.isNotEmpty()

    /** Kalimat jujur untuk header, sheet lokasi, dan notifikasi. */
    fun describe(nowMillis: Long): String = when (origin) {
        RegionOrigin.NONE -> "Belum ada wilayah yang dipilih"
        RegionOrigin.MANUAL -> "Dipilih manual, tanpa GPS"
        RegionOrigin.CURRENT -> "Terdeteksi ${ago(nowMillis)} selama Newst terbuka"
        RegionOrigin.LAST_KNOWN -> "Terakhir diketahui ${ago(nowMillis)}, bukan posisi sekarang"
    }

    private fun ago(nowMillis: Long): String {
        val minutes = (nowMillis - detectedAtMillis).coerceAtLeast(0L) / MallHuntConstants.MILLIS_PER_MINUTE
        return when {
            minutes < 1 -> "baru saja"
            minutes < 60 -> "$minutes menit lalu"
            minutes < 48 * 60 -> "${minutes / 60} jam lalu"
            else -> "${minutes / (24 * 60)} hari lalu"
        }
    }

    companion object {
        /** [detectedThisSession]: GPS berhasil membaca wilayah sejak Newst terakhir dibuka. */
        fun of(saved: SavedLocation, catalog: RegionCatalog, detectedThisSession: Boolean): ActiveRegion {
            val region = catalog[saved.regionId] ?: return ActiveRegion()
            val origin = when {
                saved.mode == LocationMode.MANUAL -> RegionOrigin.MANUAL
                saved.mode == LocationMode.AUTO && detectedThisSession -> RegionOrigin.CURRENT
                else -> RegionOrigin.LAST_KNOWN
            }
            return ActiveRegion(
                regionId = region.id,
                name = region.name,
                district = saved.district,
                origin = origin,
                detectedAtMillis = if (origin == RegionOrigin.MANUAL) 0L else saved.detectedAtMillis,
                approximate = origin != RegionOrigin.MANUAL && saved.detectedApproximate
            )
        }
    }
}
