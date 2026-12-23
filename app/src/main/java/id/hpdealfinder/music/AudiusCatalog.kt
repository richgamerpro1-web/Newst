package id.hpdealfinder.music

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull

// =====================================================================================================
// Audius — musisi mengunggah lagunya sendiri untuk didengar gratis dan penuh. API baca tanpa key.
// Syarat yang dipatuhi (audius.co/legal/api-terms): isi hanya disimpan di memori selama sesi, tautan
// syarat & privasi tersedia di aplikasi, lagu berbayar/terkunci tidak ditampilkan.
// =====================================================================================================
class AudiusCatalog(private val http: MusicHttp, private val base: String = "https://api.audius.co/v1") : MusicCatalog {
    override val id = "au"
    override val label = "Audius"

    private suspend fun getObj(path: String): JsonObject {
        val sep = if ('?' in path) '&' else '?'
        return musicJson.parseToJsonElement(http.get("$base$path${sep}app_name=$APP")).obj()
            ?: throw MusicApiException("Jawaban Audius tidak terbaca")
    }

    private suspend fun tracks(path: String): List<Track> = getObj(path).list("data").mapNotNull { parseAudiusTrack(it, base) }

    override suspend fun search(query: String, offset: Int, limit: Int): TrackPage {
        val raw = getObj("/tracks/search?query=${enc(query)}&offset=$offset&limit=$limit").list("data")
        return TrackPage(raw.mapNotNull { parseAudiusTrack(it, base) }, if (raw.size >= limit) offset + raw.size else null)
    }

    override suspend fun trending(limit: Int): List<Track> = ranked(tracks("/tracks/trending?time=week&limit=$limit"))

    override suspend fun genres(): List<GenreInfo> = GENRES.map { GenreInfo("au:$it", it) }

    override suspend fun genreTracks(genreId: String, limit: Int): List<Track> =
        ranked(tracks("/tracks/trending?time=month&genre=${enc(rawId(genreId))}&limit=$limit"))

    private fun ranked(list: List<Track>): List<Track> = list.mapIndexed { i, t -> t.copy(rank = i + 1) }

    override suspend fun artist(id: String): ArtistDetail {
        val raw = enc(rawId(id))
        val user = getObj("/users/$raw").child("data")
        return ArtistDetail(
            artist = ArtistInfo(
                id = "au:${rawId(id)}",
                name = user.str("name") ?: "Artis",
                pictureUrl = user.child("profile_picture").https("1000x1000", "480x480"),
                fans = user.long("follower_count"),
                sourceUrl = user.str("handle")?.let { "https://audius.co/$it" }
            ),
            topTracks = tracks("/users/$raw/tracks?sort=plays&limit=50"),
            albums = emptyList()
        )
    }

    override suspend fun album(id: String): AlbumInfo = throw MusicApiException("Album Audius belum didukung")

    override suspend fun track(id: String): Track? = byIds(listOf(id)).firstOrNull()

    /** Ambil banyak lagu sekaligus (untuk mengisi lagi judul lagu di koleksi). */
    suspend fun byIds(ids: List<String>): List<Track> = ids.chunked(40).flatMap { part ->
        tracks("/tracks?" + part.joinToString("&") { "id=${enc(rawId(it))}" })
    }

    companion object {
        const val APP = "MallHuntMusic"
        const val TERMS_URL = "https://audius.co/legal/api-terms"
        const val PRIVACY_URL = "https://audius.co/legal/privacy-policy"
        const val LICENSE_URL = "https://audius.org/open-music-license.pdf"

        /** Genre musik di Audius (podcast, buku audio, dan komedi tidak dimasukkan). */
        val GENRES = listOf("Lo-Fi", "Pop", "Hip-Hop/Rap", "R&B/Soul", "Electronic", "House", "Rock", "Acoustic", "Jazz",
            "Ambient", "Alternative", "Soundtrack", "World", "Classical", "Reggae", "Funk")
    }
}

private val NOT_MUSIC = setOf("Podcasts", "Audiobooks", "Spoken Word", "Comedy", "Kids")

private fun JsonObject?.flag(key: String): Boolean? = (this?.get(key) as? JsonPrimitive)?.booleanOrNull
private fun JsonObject?.https(vararg keys: String): String? = keys.firstNotNullOfOrNull { k -> str(k)?.takeIf { it.startsWith("https://") } }

/** null = tidak boleh/tidak bisa diputar penuh (terkunci, dihapus, tidak tayang) atau bukan musik. */
internal fun parseAudiusTrack(t: JsonObject, base: String): Track? {
    val tid = t.str("id") ?: return null
    val open = t.flag("is_streamable") != false && t.flag("is_stream_gated") != true && t.flag("is_delete") != true &&
        t.flag("is_unlisted") != true && t.flag("is_available") != false && t.child("access").flag("stream") != false
    if (!open || t.str("genre") in NOT_MUSIC) return null
    val user = t.child("user")
    val name = user.str("name")?.trim() ?: return null
    return Track(
        id = "au:$tid",
        title = t.str("title")?.trim() ?: return null,
        artist = name,
        artistId = user.str("id")?.let { "au:$it" },
        artworkUrl = t.child("artwork").https("480x480", "1000x1000", "150x150"),
        durationMs = (t.long("duration") ?: 0L) * 1000L,
        genre = t.str("genre"),
        year = parseYear(t.str("release_date")),
        audioUrl = "$base/tracks/$tid/stream?app_name=${AudiusCatalog.APP}",
        audioKind = AudioKind.STREAM,
        source = "Audius",
        sourceUrl = t.str("permalink")?.let { "https://audius.co" + (if (it.startsWith("/")) it else "/$it") }
    )
}
