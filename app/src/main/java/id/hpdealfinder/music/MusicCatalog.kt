package id.hpdealfinder.music

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/** Server menjawab dengan status HTTP bukan 2xx. [retryAfterS] = permintaan server untuk menunggu (detik). */
class MusicHttpException(val code: Int, message: String, val retryAfterS: Long? = null) : IOException(message)

/** Server menjawab 200 tetapi isinya pesan galat (mis. kuota Deezer). */
class MusicApiException(message: String) : IOException(message)

/** Ambil teks dari URL. Dipisah supaya tes bisa memakai jawaban palsu tanpa jaringan. */
interface MusicHttp {
    suspend fun get(url: String): String
}

/** Nama aplikasi untuk server musik (diminta Radio Browser & LRCLIB), tanpa data pribadi. */
const val MUSIC_USER_AGENT = "MallHuntMusic/1.2 (Android)"

/** Klien OkHttp khusus katalog musik: tanpa API key, tanpa cookie, hanya GET. */
class OkHttpMusicHttp(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()
) : MusicHttp {
    override suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            // Identitas umum aplikasi, tanpa data pribadi.
            .header("User-Agent", MUSIC_USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw MusicHttpException(response.code, "HTTP ${response.code}", response.header("Retry-After")?.trim()?.toLongOrNull())
            }
            body
        }
    }
}

/**
 * Satu penyedia metadata musik. Semua id yang dikembalikan sudah berawalan [id] (mis. `dz:123`).
 * Fungsi melempar [IOException] bila jaringan/server gagal.
 */
interface MusicCatalog {
    val id: String
    val label: String
    suspend fun search(query: String, offset: Int, limit: Int): TrackPage
    suspend fun trending(limit: Int): List<Track>
    suspend fun genres(): List<GenreInfo>
    suspend fun genreTracks(genreId: String, limit: Int): List<Track>
    suspend fun artist(id: String): ArtistDetail
    suspend fun album(id: String): AlbumInfo
    suspend fun track(id: String): Track?
}

internal val musicJson = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false; coerceInputValues = true }

internal fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

// ---- pembaca JSON yang toleran (field hilang/bertipe aneh tidak membuat seluruh hasil gagal) ----
internal fun JsonElement?.obj(): JsonObject? = this as? JsonObject
internal fun JsonElement?.arr(): JsonArray? = this as? JsonArray
internal fun JsonObject?.str(key: String): String? =
    (this?.get(key) as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull?.takeIf { it.isNotBlank() }
internal fun JsonObject?.long(key: String): Long? =
    (this?.get(key) as? JsonPrimitive)?.let { it.longOrNull ?: it.contentOrNull?.toDoubleOrNull()?.toLong() }
internal fun JsonObject?.child(key: String): JsonObject? = this?.get(key).obj()
internal fun JsonObject?.list(key: String): List<JsonObject> = this?.get(key).arr()?.mapNotNull { it.obj() }.orEmpty()

/** Id tanpa awalan penyedia: "dz:123" → "123". */
internal fun rawId(id: String): String = id.substringAfter(':')

// =====================================================================================================
// Deezer — API publik tanpa key (developers.deezer.com/api). Pratinjau MP3 30 detik resmi.
// =====================================================================================================
class DeezerCatalog(private val http: MusicHttp, private val base: String = "https://api.deezer.com") : MusicCatalog {
    override val id = "dz"
    override val label = "Deezer"

    private suspend fun getObj(path: String): JsonObject {
        val root = musicJson.parseToJsonElement(http.get("$base$path")).obj()
            ?: throw MusicApiException("Jawaban Deezer tidak terbaca")
        root.child("error")?.let { err ->
            throw MusicApiException("Deezer: ${err.str("message") ?: err.str("type") ?: "galat"}")
        }
        return root
    }

    override suspend fun search(query: String, offset: Int, limit: Int): TrackPage {
        val root = getObj("/search?q=${enc(query)}&index=$offset&limit=$limit")
        return parseDeezerSearch(root, offset)
    }

    override suspend fun trending(limit: Int): List<Track> =
        parseDeezerTracks(getObj("/chart/0/tracks?limit=$limit").list("data"), withRank = true)

    override suspend fun genres(): List<GenreInfo> =
        getObj("/genre").list("data").mapNotNull { g ->
            val gid = g.long("id") ?: return@mapNotNull null
            if (gid == 0L) return@mapNotNull null // "Semua" sudah diwakili Trending
            GenreInfo("dz:$gid", g.str("name") ?: return@mapNotNull null, g.str("picture_medium"))
        }

    override suspend fun genreTracks(genreId: String, limit: Int): List<Track> =
        parseDeezerTracks(getObj("/chart/${rawId(genreId)}/tracks?limit=$limit").list("data"), withRank = true)

    override suspend fun artist(id: String): ArtistDetail {
        val raw = rawId(id)
        val a = getObj("/artist/$raw")
        val top = parseDeezerTracks(getObj("/artist/$raw/top?limit=15").list("data"))
        val albums = getObj("/artist/$raw/albums?limit=50").list("data").mapNotNull { parseDeezerAlbumSummary(it, a.str("name")) }
        return ArtistDetail(
            artist = ArtistInfo(
                id = "dz:$raw",
                name = a.str("name") ?: "Artis",
                pictureUrl = a.str("picture_xl") ?: a.str("picture_big") ?: a.str("picture_medium"),
                fans = a.long("nb_fan"),
                sourceUrl = a.str("link")
            ),
            topTracks = top,
            albums = albums
        )
    }

    override suspend fun album(id: String): AlbumInfo = parseDeezerAlbum(getObj("/album/${rawId(id)}"))

    override suspend fun track(id: String): Track? = parseDeezerTrack(getObj("/track/${rawId(id)}"))
}

internal fun parseDeezerSearch(root: JsonObject, offset: Int): TrackPage {
    val items = parseDeezerTracks(root.list("data"))
    val total = root.long("total")?.toInt()
    val hasNext = root.str("next") != null || (total != null && offset + items.size < total)
    return TrackPage(items, if (hasNext && items.isNotEmpty()) offset + items.size else null, total)
}

internal fun parseDeezerTracks(items: List<JsonObject>, withRank: Boolean = false, album: AlbumInfo? = null): List<Track> =
    items.mapIndexedNotNull { i, t ->
        parseDeezerTrack(t, album)?.let { tr ->
            if (withRank) tr.copy(rank = t.long("position")?.toInt() ?: (i + 1)) else tr
        }
    }

internal fun parseDeezerTrack(t: JsonObject, album: AlbumInfo? = null): Track? {
    val tid = t.long("id") ?: return null
    if (t.str("type") != null && t.str("type") != "track") return null
    val artist = t.child("artist")
    val alb = t.child("album")
    return Track(
        id = "dz:$tid",
        title = t.str("title") ?: t.str("title_short") ?: return null,
        artist = artist.str("name") ?: album?.artist ?: "",
        artistId = artist.long("id")?.let { "dz:$it" } ?: album?.artistId,
        album = alb.str("title") ?: album?.title ?: "",
        albumId = alb.long("id")?.let { "dz:$it" } ?: album?.id,
        artworkUrl = alb.str("cover_xl") ?: alb.str("cover_big") ?: alb.str("cover_medium") ?: album?.coverUrl,
        durationMs = (t.long("duration") ?: 0L) * 1000L,
        genre = album?.genre,
        year = parseYear(t.str("release_date")) ?: parseYear(alb.str("release_date")) ?: album?.year,
        audioUrl = t.str("preview"),
        audioKind = AudioKind.PREVIEW,
        source = "Deezer",
        sourceUrl = t.str("link")
    )
}

internal fun parseDeezerAlbumSummary(a: JsonObject, artistName: String? = null): AlbumInfo? {
    val aid = a.long("id") ?: return null
    return AlbumInfo(
        id = "dz:$aid",
        title = a.str("title") ?: return null,
        artist = a.child("artist").str("name") ?: artistName.orEmpty(),
        artistId = a.child("artist").long("id")?.let { "dz:$it" },
        coverUrl = a.str("cover_xl") ?: a.str("cover_big") ?: a.str("cover_medium"),
        year = parseYear(a.str("release_date")),
        trackCount = a.long("nb_tracks")?.toInt(),
        sourceUrl = a.str("link")
    )
}

internal fun parseDeezerAlbum(a: JsonObject): AlbumInfo {
    val base = parseDeezerAlbumSummary(a) ?: throw MusicApiException("Album tidak ditemukan")
    val genre = a.child("genres").list("data").firstNotNullOfOrNull { it.str("name") }
    val withGenre = base.copy(genre = genre)
    val tracks = parseDeezerTracks(a.child("tracks").list("data"), album = withGenre)
        .map { it.copy(genre = it.genre ?: genre, year = it.year ?: withGenre.year) }
    return withGenre.copy(tracks = tracks, trackCount = withGenre.trackCount ?: tracks.size)
}

// =====================================================================================================
// iTunes Search API + Apple Marketing Tools RSS — publik tanpa key. Pratinjau AAC ±30 detik resmi.
// =====================================================================================================
class ItunesCatalog(
    private val http: MusicHttp,
    private val country: String = "US",
    private val base: String = "https://itunes.apple.com",
    private val rssBase: String = "https://rss.applemarketingtools.com"
) : MusicCatalog {
    override val id = "it"
    override val label = "iTunes"

    private val cc get() = country.lowercase()

    private suspend fun getObj(url: String): JsonObject =
        musicJson.parseToJsonElement(http.get(url)).obj() ?: throw MusicApiException("Jawaban iTunes tidak terbaca")

    override suspend fun search(query: String, offset: Int, limit: Int): TrackPage {
        // iTunes tidak punya offset resmi: minta sampai offset+limit (maks 200) lalu potong.
        val want = (offset + limit).coerceAtMost(200)
        if (offset >= want) return TrackPage(emptyList(), null)
        val all = parseItunesTracks(getObj("$base/search?term=${enc(query)}&media=music&entity=song&limit=$want&country=$cc").list("results"))
        val page = all.drop(offset).take(limit)
        val next = if (all.size >= want && want < 200 && page.isNotEmpty()) offset + page.size else null
        return TrackPage(page, next)
    }

    override suspend fun trending(limit: Int): List<Track> {
        val feed = getObj("$rssBase/api/v2/$cc/music/most-played/${limit.coerceIn(10, 100)}/songs.json")
            .child("feed").list("results")
        val ids = feed.mapNotNull { it.str("id") }
        if (ids.isEmpty()) return emptyList()
        // RSS tidak memuat pratinjau: lengkapi lewat lookup resmi.
        val looked = parseItunesTracks(getObj("$base/lookup?id=${ids.joinToString(",")}&country=$cc").list("results"))
            .associateBy { it.id }
        return feed.mapIndexedNotNull { i, f ->
            val fid = f.str("id") ?: return@mapIndexedNotNull null
            looked["it:$fid"]?.copy(rank = i + 1) ?: Track(
                id = "it:$fid",
                title = f.str("name") ?: return@mapIndexedNotNull null,
                artist = f.str("artistName").orEmpty(),
                artistId = f.str("artistId")?.let { "it:$it" },
                artworkUrl = upscaleItunesArt(f.str("artworkUrl100")),
                genre = f.list("genres").firstNotNullOfOrNull { it.str("name") }?.takeIf { it != "Music" },
                year = parseYear(f.str("releaseDate")),
                source = "iTunes",
                sourceUrl = f.str("url"),
                rank = i + 1
            )
        }
    }

    override suspend fun genres(): List<GenreInfo> = ITUNES_GENRES

    override suspend fun genreTracks(genreId: String, limit: Int): List<Track> {
        val name = ITUNES_GENRES.firstOrNull { it.id == genreId }?.name ?: rawId(genreId)
        return search(name, 0, limit).items
    }

    override suspend fun artist(id: String): ArtistDetail {
        val raw = rawId(id)
        val songs = getObj("$base/lookup?id=$raw&entity=song&limit=20&country=$cc").list("results")
        val head = songs.firstOrNull { it.str("wrapperType") == "artist" }
        val albums = getObj("$base/lookup?id=$raw&entity=album&limit=50&country=$cc").list("results")
            .filter { it.str("wrapperType") == "collection" }
            .mapNotNull { parseItunesAlbumSummary(it) }
        val top = parseItunesTracks(songs)
        return ArtistDetail(
            artist = ArtistInfo(
                id = "it:$raw",
                name = head.str("artistName") ?: top.firstOrNull()?.artist ?: "Artis",
                // API iTunes tidak menyediakan foto artis: pakai sampul album terbaru.
                pictureUrl = albums.firstOrNull()?.coverUrl ?: top.firstOrNull()?.artworkUrl,
                genre = head.str("primaryGenreName"),
                sourceUrl = head.str("artistLinkUrl")
            ),
            topTracks = top,
            albums = albums.sortedByDescending { it.year ?: 0 }
        )
    }

    override suspend fun album(id: String): AlbumInfo {
        val results = getObj("$base/lookup?id=${rawId(id)}&entity=song&country=$cc").list("results")
        val head = results.firstOrNull { it.str("wrapperType") == "collection" }
            ?: throw MusicApiException("Album tidak ditemukan")
        val album = parseItunesAlbumSummary(head) ?: throw MusicApiException("Album tidak ditemukan")
        return album.copy(tracks = parseItunesTracks(results))
    }

    override suspend fun track(id: String): Track? =
        parseItunesTracks(getObj("$base/lookup?id=${rawId(id)}&country=$cc").list("results")).firstOrNull()

    companion object {
        /** Genre umum untuk penjelajahan saat Deezer tidak tersedia (dicari lewat kata kunci). */
        val ITUNES_GENRES = listOf("Pop", "Hip-Hop", "Rock", "R&B", "Dance", "Electronic", "Indie", "Jazz",
            "K-Pop", "Dangdut", "Classical", "Country", "Reggae", "Soul", "Metal", "Latin")
            .map { GenreInfo("it:$it", it) }
    }
}

/** artworkUrl100 → versi 600px (pola URL resmi Apple). */
internal fun upscaleItunesArt(url: String?): String? = url?.replace(Regex("/\\d+x\\d+bb\\."), "/600x600bb.")

internal fun parseItunesTracks(items: List<JsonObject>): List<Track> = items.mapNotNull { r ->
    if (r.str("wrapperType") != "track" || (r.str("kind") != null && r.str("kind") != "song")) return@mapNotNull null
    val tid = r.long("trackId") ?: return@mapNotNull null
    Track(
        id = "it:$tid",
        title = r.str("trackName") ?: return@mapNotNull null,
        artist = r.str("artistName").orEmpty(),
        artistId = r.long("artistId")?.let { "it:$it" },
        album = r.str("collectionName").orEmpty(),
        albumId = r.long("collectionId")?.let { "it:$it" },
        artworkUrl = upscaleItunesArt(r.str("artworkUrl100")),
        durationMs = r.long("trackTimeMillis") ?: 0L,
        genre = r.str("primaryGenreName"),
        year = parseYear(r.str("releaseDate")),
        audioUrl = r.str("previewUrl"),
        audioKind = AudioKind.PREVIEW,
        source = "iTunes",
        sourceUrl = r.str("trackViewUrl")
    )
}

internal fun parseItunesAlbumSummary(r: JsonObject): AlbumInfo? {
    val cid = r.long("collectionId") ?: return null
    return AlbumInfo(
        id = "it:$cid",
        title = r.str("collectionName") ?: return null,
        artist = r.str("artistName").orEmpty(),
        artistId = r.long("artistId")?.let { "it:$it" },
        coverUrl = upscaleItunesArt(r.str("artworkUrl100")),
        year = parseYear(r.str("releaseDate")),
        genre = r.str("primaryGenreName"),
        trackCount = r.long("trackCount")?.toInt(),
        sourceUrl = r.str("collectionViewUrl")
    )
}
