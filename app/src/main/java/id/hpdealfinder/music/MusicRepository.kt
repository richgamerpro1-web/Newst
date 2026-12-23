package id.hpdealfinder.music

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.security.MessageDigest

/** Jenis kegagalan yang ditampilkan ke pengguna. */
enum class MusicErrorKind { OFFLINE, SERVER, EMPTY }

sealed interface MusicResult<out T> {
    /** [stale] = data lama dari cache karena sumber tidak bisa dihubungi. */
    data class Ok<T>(
        val data: T,
        val provider: String,
        val fromCache: Boolean = false,
        val stale: Boolean = false,
        val fetchedAt: Long = 0L
    ) : MusicResult<T>

    data class Err(val kind: MusicErrorKind, val message: String) : MusicResult<Nothing>
}

fun <T> MusicResult<T>.dataOrNull(): T? = (this as? MusicResult.Ok<T>)?.data

@Serializable
private data class CacheEntry(val at: Long, val provider: String, val payload: String)

/**
 * Cache metadata dua lapis: memori (LRU) + file di cacheDir. Hanya metadata (teks JSON) yang disimpan,
 * tidak pernah audio. [dir] null = memori saja, hilang saat aplikasi ditutup (syarat API Audius).
 */
class MusicCache(private val dir: File?, private val maxMemory: Int = 80) {
    private val memory = object : LinkedHashMap<String, Entry>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?) = size > maxMemory
    }

    data class Entry(val at: Long, val provider: String, val payload: String)

    @Synchronized
    fun get(key: String): Entry? {
        memory[key]?.let { return it }
        val f = file(key) ?: return null
        if (!f.isFile) return null
        val e = runCatching { musicJson.decodeFromString(CacheEntry.serializer(), f.readText()) }.getOrNull() ?: return null
        return Entry(e.at, e.provider, e.payload).also { memory[key] = it }
    }

    @Synchronized
    fun put(key: String, entry: Entry) {
        memory[key] = entry
        val f = file(key) ?: return
        runCatching {
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(musicJson.encodeToString(CacheEntry.serializer(), CacheEntry(entry.at, entry.provider, entry.payload)))
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    private fun file(key: String): File? {
        val d = dir ?: return null
        val hash = MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(d, "$hash.json")
    }
}

/**
 * Sumber data musik: mencoba penyedia berurutan (fallback), menyimpan metadata ke cache, dan memakai
 * cache lama saat offline atau semua penyedia gagal.
 */
class MusicRepository(
    private val catalogs: List<MusicCatalog>,
    private val cache: MusicCache,
    private val isOnline: () -> Boolean = { true },
    private val now: () -> Long = System::currentTimeMillis,
    /** Berapa lama tangga lagu / daftar stasiun dianggap masih baru. */
    private val chartTtlMs: Long = TRENDING_TTL
) {
    val providerLabels: Map<String, String> = catalogs.associate { it.id to it.label }

    private fun catalogFor(id: String): MusicCatalog? = catalogs.firstOrNull { it.id == id.substringBefore(':') }

    /** Mengurai jawaban tidak boleh di thread tampilan: daftar radio saja hampir 600 KB, cukup untuk membuat layar tersendat. */
    private suspend fun <T> fetch(
        key: String,
        ttlMs: Long,
        serializer: KSerializer<T>,
        order: List<MusicCatalog>,
        isEmpty: (T) -> Boolean,
        force: Boolean = false,
        block: suspend (MusicCatalog) -> T
    ): MusicResult<T> = withContext(Dispatchers.Default) { load(key, ttlMs, serializer, order, isEmpty, force, block) }

    private suspend fun <T> load(
        key: String,
        ttlMs: Long,
        serializer: KSerializer<T>,
        order: List<MusicCatalog>,
        isEmpty: (T) -> Boolean,
        force: Boolean,
        block: suspend (MusicCatalog) -> T
    ): MusicResult<T> {
        val cached = withContext(Dispatchers.IO) { cache.get(key) }
        val cachedValue = cached?.let { c -> runCatching { musicJson.decodeFromString(serializer, c.payload) }.getOrNull() }
        if (!force && cached != null && cachedValue != null && now() - cached.at < ttlMs) {
            return MusicResult.Ok(cachedValue, cached.provider, fromCache = true, fetchedAt = cached.at)
        }
        if (!isOnline()) {
            return if (cached != null && cachedValue != null) {
                MusicResult.Ok(cachedValue, cached.provider, fromCache = true, stale = true, fetchedAt = cached.at)
            } else MusicResult.Err(MusicErrorKind.OFFLINE, "Tidak ada koneksi internet")
        }
        var lastError: Throwable? = null
        var sawEmpty = false
        for (catalog in order) {
            try {
                val value = block(catalog)
                if (isEmpty(value)) {
                    sawEmpty = true
                    continue
                }
                val at = now()
                withContext(Dispatchers.IO) {
                    cache.put(key, MusicCache.Entry(at, catalog.id, musicJson.encodeToString(serializer, value)))
                }
                return MusicResult.Ok(value, catalog.id, fetchedAt = at)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        }
        if (cached != null && cachedValue != null) {
            return MusicResult.Ok(cachedValue, cached.provider, fromCache = true, stale = true, fetchedAt = cached.at)
        }
        return when {
            sawEmpty && lastError == null -> MusicResult.Err(MusicErrorKind.EMPTY, "Tidak ada hasil")
            lastError is java.net.UnknownHostException || lastError is java.net.ConnectException ->
                MusicResult.Err(MusicErrorKind.OFFLINE, "Server musik tidak bisa dijangkau")
            else -> MusicResult.Err(MusicErrorKind.SERVER, lastError?.message ?: "Layanan musik sedang bermasalah")
        }
    }

    private val trackList = ListSerializer(Track.serializer())

    /** Cari lagu/artis. Halaman pertama mencoba semua penyedia; halaman berikutnya tetap di penyedia yang sama. */
    suspend fun search(query: String, offset: Int = 0, provider: String? = null, limit: Int = PAGE_SIZE): MusicResult<TrackPage> {
        val q = query.trim()
        if (q.isEmpty()) return MusicResult.Err(MusicErrorKind.EMPTY, "Ketik judul lagu atau nama artis")
        val order = if (provider != null) catalogs.filter { it.id == provider } else catalogs
        return fetch("search:${provider ?: "*"}:${q.lowercase()}:$offset:$limit", SEARCH_TTL, TrackPage.serializer(), order,
            isEmpty = { it.items.isEmpty() }) { it.search(q, offset, limit) }
    }

    suspend fun trending(limit: Int = 50, force: Boolean = false): MusicResult<List<Track>> =
        fetch("trending:$limit", chartTtlMs, trackList, catalogs, { it.isEmpty() }, force) { it.trending(limit) }

    suspend fun genres(): MusicResult<List<GenreInfo>> =
        fetch("genres", GENRE_TTL, ListSerializer(GenreInfo.serializer()), catalogs, { it.isEmpty() }) { it.genres() }

    suspend fun genreTracks(genreId: String, limit: Int = 40, force: Boolean = false): MusicResult<List<Track>> {
        val own = catalogFor(genreId)
        val order = listOfNotNull(own)
        return fetch("genre:$genreId:$limit", chartTtlMs, trackList, order, { it.isEmpty() }, force) { it.genreTracks(genreId, limit) }
    }

    suspend fun artist(id: String): MusicResult<ArtistDetail> =
        fetch("artist:$id", DETAIL_TTL, ArtistDetail.serializer(), listOfNotNull(catalogFor(id)),
            { it.topTracks.isEmpty() && it.albums.isEmpty() }) { it.artist(id) }

    suspend fun album(id: String): MusicResult<AlbumInfo> =
        fetch("album:$id", DETAIL_TTL, AlbumInfo.serializer(), listOfNotNull(catalogFor(id)), { it.tracks.isEmpty() }) { it.album(id) }

    /** Ambil ulang satu lagu langsung dari sumber (tanpa cache), mis. untuk memperbarui URL pratinjau yang kedaluwarsa. */
    suspend fun freshTrack(id: String): Track? {
        val catalog = catalogFor(id) ?: return null
        return try { withContext(Dispatchers.Default) { catalog.track(id) } } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }

    /**
     * Rekomendasi dari artis yang sering diputar/difavoritkan. Lagu yang sudah ada di [exclude] dilewati.
     * Tanpa riwayat: lagu dari tangga lagu setelah 10 teratas.
     */
    suspend fun recommendations(seedArtists: List<String>, exclude: Set<String>, limit: Int = 20): MusicResult<List<Track>> {
        val seeds = seedArtists.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(3)
        if (seeds.isEmpty()) {
            return when (val t = trending(50)) {
                is MusicResult.Ok -> t.copy(data = t.data.drop(10).filter { it.id !in exclude }.take(limit).map { it.copy(rank = null) })
                is MusicResult.Err -> t
            }
        }
        val buckets = ArrayList<List<Track>>()
        var provider = catalogs.firstOrNull()?.id ?: ""
        var anyError: MusicResult.Err? = null
        var stale = false
        for (artist in seeds) {
            when (val r = search(artist, 0, null, 15)) {
                is MusicResult.Ok -> {
                    provider = r.provider
                    stale = stale || r.stale
                    buckets += r.data.items.filter { it.id !in exclude }
                }
                is MusicResult.Err -> anyError = r
            }
        }
        val mixed = interleave(buckets).distinctBy { it.id }.take(limit)
        if (mixed.isEmpty()) return anyError ?: MusicResult.Err(MusicErrorKind.EMPTY, "Belum ada rekomendasi")
        return MusicResult.Ok(mixed, provider, stale = stale)
    }

    companion object {
        const val PAGE_SIZE = 25
        const val SEARCH_TTL = 6L * 60 * 60 * 1000
        // Tangga lagu berubah cepat & URL pratinjau Deezer punya masa berlaku: simpan sebentar saja.
        const val TRENDING_TTL = 60L * 60 * 1000
        const val GENRE_TTL = 7L * 24 * 60 * 60 * 1000
        const val DETAIL_TTL = 2L * 60 * 60 * 1000
    }
}

/** [[a1,a2],[b1]] → [a1,b1,a2]: rekomendasi tidak didominasi satu artis. */
fun <T> interleave(lists: List<List<T>>): List<T> {
    val out = ArrayList<T>()
    val max = lists.maxOfOrNull { it.size } ?: 0
    for (i in 0 until max) for (l in lists) if (i < l.size) out += l[i]
    return out
}
