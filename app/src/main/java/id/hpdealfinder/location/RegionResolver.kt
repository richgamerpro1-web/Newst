package id.hpdealfinder.location

import kotlin.math.cos
import kotlin.math.sin

/**
 * Hasil mengubah satu titik GPS menjadi wilayah administratif. Titiknya sendiri tidak pernah disimpan.
 * [approximate] = titik di luar peta batas wilayah, jadi hanya "sekitar kota X".
 */
data class ResolvedRegion(val regionId: String, val district: String? = null, val approximate: Boolean = false)

class RegionResolver(private val catalog: RegionCatalog) {

    /**
     * [accuracyMeters] dari sistem (izin lokasi "perkiraan" biasanya 1-3 km). Bila lingkaran akurasinya menyentuh
     * lebih dari satu wilayah, hasilnya naik ke induk bersama, mis. di perbatasan Kuta-Denpasar hanya "Semua Bali".
     */
    fun resolve(lat: Double, lon: Double, accuracyMeters: Float? = null): ResolvedRegion? {
        val bounds = catalog.boundaries
        val center = bounds.locate(lat, lon) ?: bounds.nearest(lat, lon, SHORE_METERS)
        if (center == null) return nearestCity(lat, lon)

        val radius = (accuracyMeters ?: 0f).toDouble().coerceIn(0.0, MAX_ACCURACY_METERS)
        if (radius < TRUSTED_ACCURACY_METERS) return ResolvedRegion(center.regionId, center.district)

        val around = (0 until SAMPLES).mapNotNull { i ->
            val angle = 2 * Math.PI * i / SAMPLES
            val dLat = radius * sin(angle) / METERS_PER_DEGREE
            val dLon = radius * cos(angle) / (METERS_PER_DEGREE * cos(Math.toRadians(lat)))
            bounds.locate(lat + dLat, lon + dLon)
        } + center
        val regions = around.map { it.regionId }.distinct()
        if (regions.size == 1) {
            // Wilayahnya pasti, tetapi kecamatannya belum tentu.
            return ResolvedRegion(center.regionId, center.district.takeIf { d -> around.all { it.district == d } })
        }
        val shared = catalog.commonAncestor(regions)
        return if (shared != null) ResolvedRegion(shared) else ResolvedRegion(center.regionId, approximate = true)
    }

    private fun nearestCity(lat: Double, lon: Double): ResolvedRegion? {
        val here = GeoPoint(lat, lon)
        return catalog.regions
            .filter { it.lat != null && it.lon != null && it.parent == null }
            .map { it to RegionCatalog.distanceKm(here, GeoPoint(it.lat!!, it.lon!!)) }
            .filter { it.second <= CITY_RADIUS_KM }
            .minByOrNull { it.second }
            ?.let { ResolvedRegion(it.first.id, approximate = true) }
    }

    private companion object {
        /** Pasir pantai dan dermaga sering di luar garis poligon. */
        const val SHORE_METERS = 400.0
        const val TRUSTED_ACCURACY_METERS = 150.0
        const val MAX_ACCURACY_METERS = 5_000.0
        const val CITY_RADIUS_KM = 25.0
        const val SAMPLES = 12
        const val METERS_PER_DEGREE = 111_195.0
    }
}
