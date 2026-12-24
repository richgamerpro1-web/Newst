package id.hpdealfinder.location

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt

@Serializable
private data class BoundaryFile(val units: List<RawUnit> = emptyList()) {
    @Serializable
    data class RawUnit(val region: String, val district: String, val rings: List<String>)
}

/**
 * Satu kecamatan/kelurahan. Titik disimpan sebagai bilangan bulat 1e-5 derajat (kira-kira 1 meter) supaya hemat memori.
 * Lubang di dalam poligon ikut sebagai cincin tambahan (aturan ganjil-genap).
 */
class BoundaryUnit internal constructor(val regionId: String, val district: String, private val rings: List<IntArray>) {
    private val minLat = rings.minOf { r -> (r.indices step 2).minOf { r[it] } }
    private val maxLat = rings.maxOf { r -> (r.indices step 2).maxOf { r[it] } }
    private val minLon = rings.minOf { r -> (1 until r.size step 2).minOf { r[it] } }
    private val maxLon = rings.maxOf { r -> (1 until r.size step 2).maxOf { r[it] } }

    internal fun contains(lat: Int, lon: Int): Boolean {
        if (lat < minLat || lat > maxLat || lon < minLon || lon > maxLon) return false
        var inside = false
        for (ring in rings) {
            var j = ring.size - 2
            for (i in ring.indices step 2) {
                val latI = ring[i]
                val latJ = ring[j]
                if ((latI > lat) != (latJ > lat)) {
                    val cross = (ring[j + 1] - ring[i + 1]).toDouble() * (lat - latI) / (latJ - latI) + ring[i + 1]
                    if (lon < cross) inside = !inside
                }
                j = i
            }
        }
        return inside
    }

    /** Jarak ke tepi terdekat dalam meter, atau null bila pasti lebih jauh dari [limit]. */
    internal fun distanceMeters(lat: Int, lon: Int, limit: Double): Double? {
        val kx = METERS_PER_UNIT * cos(Math.toRadians(lat / SCALE))
        val margin = (limit / kx).toInt() + 1
        if (lat < minLat - margin || lat > maxLat + margin || lon < minLon - margin || lon > maxLon + margin) return null
        var best = Double.MAX_VALUE
        for (ring in rings) {
            var j = ring.size - 2
            for (i in ring.indices step 2) {
                val ax = (ring[j + 1] - lon) * kx
                val ay = (ring[j] - lat) * METERS_PER_UNIT
                val bx = (ring[i + 1] - lon) * kx
                val by = (ring[i] - lat) * METERS_PER_UNIT
                val dx = bx - ax
                val dy = by - ay
                val len2 = dx * dx + dy * dy
                val t = if (len2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
                best = minOf(best, hypot(ax + t * dx, ay + t * dy))
                j = i
            }
        }
        return best.takeIf { it <= limit }
    }

    /** Titik berat cincin terbesar. Hanya dipakai untuk memperkirakan jarak antarwilayah. */
    internal val centroid: Pair<GeoPoint, Double> by lazy {
        rings.map { ring ->
            var area = 0.0
            var x = 0.0
            var y = 0.0
            var j = ring.size - 2
            for (i in ring.indices step 2) {
                val cross = ring[j + 1].toDouble() * ring[i] - ring[i + 1].toDouble() * ring[j]
                area += cross
                x += (ring[j + 1] + ring[i + 1]) * cross
                y += (ring[j] + ring[i]) * cross
                j = i
            }
            if (area == 0.0) GeoPoint(ring[0] / SCALE, ring[1] / SCALE) to 0.0
            else GeoPoint(y / (3 * area) / SCALE, x / (3 * area) / SCALE) to kotlin.math.abs(area)
        }.maxBy { it.second }
    }

    internal companion object {
        const val SCALE = 100_000.0
        const val METERS_PER_UNIT = 1.11195
    }
}

/** Batas wilayah resmi (BPS lewat OCHA). Menjawab "titik ini di kecamatan mana" sepenuhnya di HP, tanpa internet. */
class BoundaryIndex(private val units: List<BoundaryUnit>) {
    val isEmpty: Boolean get() = units.isEmpty()
    val allUnits: List<BoundaryUnit> get() = units

    fun locate(lat: Double, lon: Double): BoundaryUnit? {
        val (y, x) = scaled(lat, lon)
        return units.firstOrNull { it.contains(y, x) }
    }

    /** Unit terdekat untuk titik di luar semua poligon, mis. di dermaga atau bibir pantai. */
    fun nearest(lat: Double, lon: Double, maxMeters: Double): BoundaryUnit? {
        val (y, x) = scaled(lat, lon)
        return units.mapNotNull { unit -> unit.distanceMeters(y, x, maxMeters)?.let { unit to it } }
            .minByOrNull { it.second }?.first
    }

    fun centerOf(regionId: String, district: String?): GeoPoint? {
        val own = units.filter { it.regionId == regionId }
        if (own.isEmpty()) return null
        own.firstOrNull { it.district == district }?.let { return it.centroid.first }
        val total = own.sumOf { it.centroid.second }
        if (total == 0.0) return own.first().centroid.first
        return GeoPoint(
            own.sumOf { it.centroid.first.lat * it.centroid.second } / total,
            own.sumOf { it.centroid.first.lon * it.centroid.second } / total
        )
    }

    private fun scaled(lat: Double, lon: Double) =
        (lat * BoundaryUnit.SCALE).roundToInt() to (lon * BoundaryUnit.SCALE).roundToInt()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(raw: String?): BoundaryIndex {
            if (raw.isNullOrBlank()) return BoundaryIndex(emptyList())
            return BoundaryIndex(
                json.decodeFromString<BoundaryFile>(raw).units.map { unit ->
                    BoundaryUnit(unit.region, unit.district, unit.rings.map(::decodePolyline))
                }
            )
        }

        /** Format "encoded polyline" (presisi 5): selisih lat, lon berurutan. */
        internal fun decodePolyline(encoded: String): IntArray {
            val out = ArrayList<Int>(encoded.length / 2)
            var index = 0
            var lat = 0
            var lon = 0
            fun next(): Int {
                var shift = 0
                var result = 0
                while (true) {
                    val chunk = encoded[index++].code - 63
                    result = result or ((chunk and 31) shl shift)
                    shift += 5
                    if (chunk < 32) break
                }
                return if (result and 1 != 0) (result shr 1).inv() else result shr 1
            }
            while (index < encoded.length) {
                lat += next()
                lon += next()
                out.add(lat)
                out.add(lon)
            }
            return out.toIntArray()
        }
    }
}
