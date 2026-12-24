package id.hpdealfinder.location

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GeoPoint(val lat: Double, val lon: Double)

/** Satu wilayah pilihan. Isinya dari `assets/smartfeed/regions.json`, jadi bisa ditambah tanpa mengubah kode. */
@Serializable
data class Region(
    val id: String,
    val name: String,
    /** Kelompok di pemilih lokasi, lihat [RegionGroup]. */
    val group: String,
    val parent: String? = null,
    /** Nama yang sama di filter kota lama (MallHuntConstants.CITY_FILTERS). Kosong bila dulu tidak ada. */
    val city: String = "",
    val keywords: List<String> = emptyList(),
    /** Frasa yang mengandung kata kunci tetapi artinya tempat lain, mis. "Kuta Mandalika". */
    val exclude: List<String> = emptyList(),
    val lat: Double? = null,
    val lon: Double? = null
)

@Serializable
data class RegionGroup(val id: String, val name: String)

@Serializable
data class RegionFile(
    val version: Int = 1,
    val updatedAt: String = "",
    val groups: List<RegionGroup> = emptyList(),
    /** Frasa yang berarti berlaku di seluruh Indonesia. */
    val national: List<String> = emptyList(),
    /** Frasa yang berarti berlaku daring, jadi tidak terikat kota. */
    val online: List<String> = emptyList(),
    val regions: List<Region> = emptyList()
)

/** Daftar wilayah, hubungan induk-anak, dan jaraknya. Tidak menyimpan apa pun tentang pengguna. */
class RegionCatalog(val file: RegionFile, val boundaries: BoundaryIndex = BoundaryIndex(emptyList())) {
    val regions: List<Region> get() = file.regions
    private val byId = regions.associateBy { it.id }

    operator fun get(id: String?): Region? = id?.let(byId::get)

    fun nameOf(id: String?): String = when (id) {
        null, UNKNOWN -> "Lokasi tidak disebutkan"
        NATIONAL -> "Seluruh Indonesia"
        else -> byId[id]?.name ?: id
    }

    /** Dari wilayah itu sendiri naik ke induknya: seminyak, badung, bali. */
    fun chain(id: String?): List<String> = generateSequence(byId[id]) { byId[it.parent] }.map { it.id }.toList()

    fun isWithin(id: String?, ancestor: String): Boolean = ancestor in chain(id)

    /** Induk bersama paling dekat, mis. kuta + denpasar = bali. null bila tidak ada. */
    fun commonAncestor(ids: Collection<String>): String? {
        val chains = ids.map(::chain)
        if (chains.isEmpty()) return null
        return chains.first().firstOrNull { candidate -> chains.all { candidate in it } }
    }

    /** Wilayah untuk nilai filter kota lama, supaya pilihan pengguna yang sudah ada tetap berlaku. */
    fun forCity(city: String): Region? =
        regions.firstOrNull { it.city == city && it.parent == null } ?: regions.firstOrNull { it.city == city }

    fun centerOf(regionId: String?, district: String? = null): GeoPoint? {
        val region = byId[regionId] ?: return null
        boundaries.centerOf(region.id, district)?.let { return it }
        if (region.lat != null && region.lon != null) return GeoPoint(region.lat, region.lon)
        val children = regions.filter { it.parent == region.id }.mapNotNull { centerOf(it.id) }
        if (children.isEmpty()) return null
        return GeoPoint(children.sumOf { it.lat } / children.size, children.sumOf { it.lon } / children.size)
    }

    fun inGroup(groupId: String): List<Region> = regions.filter { it.group == groupId }

    companion object {
        /** Berlaku di seluruh Indonesia atau daring. */
        const val NATIONAL = "nasional"

        /** Lokasi tidak disebutkan sumber. Jangan pernah ditampilkan sebagai nama tempat. */
        const val UNKNOWN = ""

        private val json = Json { ignoreUnknownKeys = true }

        fun parse(regionsJson: String, boundariesJson: String?): RegionCatalog = RegionCatalog(
            json.decodeFromString<RegionFile>(regionsJson),
            BoundaryIndex.parse(boundariesJson)
        )

        fun distanceKm(a: GeoPoint, b: GeoPoint): Double {
            val dLat = Math.toRadians(b.lat - a.lat)
            val dLon = Math.toRadians(b.lon - a.lon)
            val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
            return 2 * 6371.0088 * asin(min(1.0, sqrt(h)))
        }

        internal fun normalize(text: String): String = text.lowercase(Locale.ROOT)
    }
}
