package id.hpdealfinder.discovery

import android.content.Context
import android.util.Log
import id.hpdealfinder.location.RegionCatalog
import id.hpdealfinder.location.RegionResolver
import id.hpdealfinder.location.RegionTagger
import id.hpdealfinder.smartfeed.RankingConfig
import kotlinx.serialization.json.Json
import java.io.File

/** Isi mentah satu set katalog, supaya bisa diperiksa sebelum dipakai. */
class CatalogFiles(private val read: (String) -> String?) {
    fun text(name: String): String? = read(name)
}

/**
 * Wilayah, mall, sumber resmi, tenant, dan bobot peringkat dalam satu tempat. Datanya dari berkas JSON:
 * versi terbaru yang diunduh [CatalogUpdater] bila ada dan lolos pemeriksaan, kalau tidak yang ikut di APK.
 */
class SmartCatalog private constructor(files: CatalogFiles) {
    val regions: RegionCatalog = RegionCatalog.parse(files.text(REGIONS)!!, files.text(BOUNDARIES))
    val malls: MallDirectory = MallDirectory(json.decodeFromString<MallFile>(files.text(MALLS)!!))
    val sources: SourceRegistry = SourceRegistry(json.decodeFromString<SourceFile>(files.text(SOURCES)!!))
    val ranking: RankingConfig = RankingConfig.parse(files.text(RANKING))
    val tagger: RegionTagger = RegionTagger(regions)
    val resolver: RegionResolver = RegionResolver(regions)
    val annotator: PromoAnnotator = PromoAnnotator(regions, malls, sources, tagger)

    /** Dibaca hanya saat halaman sebuah mall dibuka. */
    private val tenantFile: TenantFile by lazy {
        files.text(TENANTS)?.let { raw -> runCatching { json.decodeFromString<TenantFile>(raw) }.getOrNull() } ?: TenantFile()
    }

    fun tenantsOf(mallId: String): TenantDirectory? = tenantFile.directoryOf(mallId)

    /** Alasan katalog tidak boleh dipakai. Kosong = lolos. */
    fun problems(): List<String> = buildList {
        malls.malls.forEach { mall ->
            val unit = regions.boundaries.locate(mall.lat, mall.lon)
            if (regions[mall.regionId] == null) add("${mall.id}: wilayah ${mall.regionId} tidak dikenal")
            else if (unit != null && unit.regionId != mall.regionId) add("${mall.id}: koordinatnya di ${unit.regionId}, bukan ${mall.regionId}")
        }
        if (malls.malls.map { it.id }.toSet().size != malls.malls.size) add("id mall ganda")
        sources.file.feeds.filterNot { it.url.startsWith("https://") }.forEach { add("${it.id}: feed harus https") }
        (sources.file.accounts.mapNotNull { it.mallId } + sources.file.feeds.mapNotNull { it.mallId }).distinct()
            .filter { malls[it] == null }.forEach { add("mall $it dirujuk tetapi tidak ada") }
    }

    companion object {
        const val REGIONS = "regions.json"
        const val BOUNDARIES = "boundaries.json"
        const val MALLS = "malls.json"
        const val SOURCES = "sources.json"
        const val TENANTS = "tenants.json"
        const val RANKING = "ranking.json"

        /** Batas wilayah tidak ikut diperbarui dari jaringan: hanya berubah lewat rilis aplikasi. */
        val UPDATABLE = listOf(REGIONS, MALLS, SOURCES, TENANTS, RANKING)

        private const val TAG = "SmartCatalog"
        private const val ASSET_DIR = "smartfeed"
        private val json = Json { ignoreUnknownKeys = true }

        @Volatile private var instance: SmartCatalog? = null

        internal fun updateDir(context: Context) = File(context.filesDir, ASSET_DIR)

        internal const val ACTIVE_DIR = "aktif"
        internal const val INSTALL_MARK = "pemasangan"

        /** Berganti setiap kali APK dipasang atau diperbarui (versionCode aplikasi ini tidak selalu naik). */
        internal fun installId(context: Context): Long =
            runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)

        /** Katalog unduhan untuk APK yang terpasang sekarang, atau null. APK baru membawa katalognya sendiri. */
        internal fun activeUpdate(context: Context, installId: Long = installId(context)): File? =
            File(updateDir(context), ACTIVE_DIR).takeIf { dir ->
                runCatching { File(dir, INSTALL_MARK).readText().trim() }.getOrNull() == installId.toString()
            }

        internal fun asset(context: Context, name: String): String? =
            runCatching { context.assets.open("$ASSET_DIR/$name").bufferedReader().use { it.readText() } }.getOrNull()

        /** Pemanggilan pertama membaca berkas (puluhan milidetik), jadi panggil dari thread latar. */
        fun get(context: Context): SmartCatalog = instance ?: synchronized(this) {
            instance ?: load(context.applicationContext).also { instance = it }
        }

        private fun load(app: Context): SmartCatalog {
            val updated = activeUpdate(app)
            if (updated != null) {
                val catalog = runCatching {
                    from { name -> File(updated, name).takeIf { it.isFile }?.readText() ?: asset(app, name) }
                }.getOrNull()
                if (catalog != null && catalog.problems().isEmpty()) return catalog
                Log.w(TAG, "Katalog hasil unduhan tidak dipakai: ${catalog?.problems()?.firstOrNull() ?: "tidak terbaca"}")
            }
            return from { name -> asset(app, name) }
        }

        fun from(read: (String) -> String?): SmartCatalog = SmartCatalog(CatalogFiles(read))

        /** Dipakai setelah pembaruan katalog berhasil, supaya pembacaan berikutnya memakai yang baru. */
        internal fun invalidate() {
            instance = null
        }
    }
}
