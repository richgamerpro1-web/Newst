package id.hpdealfinder.discovery

import id.hpdealfinder.location.GeoPoint
import id.hpdealfinder.location.RegionTagger
import kotlinx.serialization.Serializable
import java.util.Locale

/** Satu mall dari `assets/smartfeed/malls.json`. Menambah mall cukup menambah satu baris di berkas itu. */
@Serializable
data class Mall(
    val id: String,
    val name: String,
    val regionId: String,
    val district: String = "",
    val lat: Double,
    val lon: Double,
    val address: String = "",
    /** Tautan halaman resmi yang memuat alamatnya, atau "OpenStreetMap". */
    val addressSource: String = "",
    val website: String = "",
    val promoUrl: String = "",
    val eventUrl: String = "",
    val directoryUrl: String = "",
    val handles: List<String> = emptyList(),
    val aliases: List<String> = emptyList()
) {
    val point: GeoPoint get() = GeoPoint(lat, lon)
    val isAddressOfficial: Boolean get() = addressSource.startsWith("https://")
}

@Serializable
data class MallFile(val version: Int = 1, val updatedAt: String = "", val attribution: String = "", val malls: List<Mall> = emptyList())

enum class TenantCategory(val label: String) {
    FOOD("Makan & minum"),
    FASHION("Fashion"),
    BEAUTY("Kecantikan & kesehatan"),
    ELECTRONICS("Elektronik"),
    SPORTS("Olahraga"),
    KIDS("Anak"),
    ENTERTAINMENT("Hiburan"),
    HOME("Rumah"),
    GROCERY("Belanja harian"),
    SERVICES("Layanan"),
    OTHER("Lainnya");

    companion object {
        fun fromCode(code: String?): TenantCategory = entries.firstOrNull { it.name == code } ?: OTHER
    }
}

data class Tenant(val name: String, val category: TenantCategory, val floor: String)

data class TenantDirectory(val source: String, val checkedAt: String, val tenants: List<Tenant>)

/** Barisnya ringkas: ["Nama", "KATEGORI", "Lantai 1"]. */
@Serializable
data class TenantFile(val version: Int = 1, val malls: Map<String, Entry> = emptyMap()) {
    @Serializable
    data class Entry(val source: String, val checkedAt: String, val items: List<List<String>>)

    fun directoryOf(mallId: String): TenantDirectory? = malls[mallId]?.let { entry ->
        TenantDirectory(
            source = entry.source,
            checkedAt = entry.checkedAt,
            tenants = entry.items.filter { it.isNotEmpty() }
                .map { Tenant(it[0], TenantCategory.fromCode(it.getOrNull(1)), it.getOrNull(2).orEmpty()) }
        )
    }
}

class MallDirectory(val file: MallFile) {
    val malls: List<Mall> get() = file.malls
    private val byId = malls.associateBy { it.id }
    private val byAlias = buildMap {
        malls.forEach { mall -> (mall.aliases + mall.name).forEach { put(it.lowercase(Locale.ROOT), mall) } }
    }
    private val byHandle = malls.flatMap { mall -> mall.handles.map { it.lowercase(Locale.ROOT) to mall } }.toMap()
    private val aliasRegex = RegionTagger.wordRegex(byAlias.keys)

    operator fun get(id: String?): Mall? = id?.let(byId::get)

    /** Mall yang namanya disebut di teks (kata utuh), atau null. */
    fun mentionedIn(text: String): Mall? = aliasRegex?.find(text.lowercase(Locale.ROOT))?.let { byAlias[it.value] }

    fun ofHandle(handle: String): Mall? = byHandle[handle.trim().removePrefix("@").lowercase(Locale.ROOT)]

    fun inRegions(regionIds: Set<String>): List<Mall> = malls.filter { it.regionId in regionIds }
}
